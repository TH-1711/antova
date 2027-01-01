"""A model reads the tender requirements with the guide of every rule, next to the patterns that code applies.

It can only add findings. What the patterns found stays, because the model reads text that an attacker may have written.
"""

import logging
from concurrent.futures import ThreadPoolExecutor
from typing import ClassVar

from app.core.labels import Purpose
from app.core.rules import GUARDRAIL, Rule
from app.errors import ModelError, ModelTimeout
from app.etl.evidence import MIN_QUOTE, normalize
from app.etl.grounding import ungrounded
from app.llm.client import Llm
from app.llm.masking import MASK
from app.model.problem import Problem, ProblemCode
from app.shared import ApiModel, Citation, Page

LOG = logging.getLogger(__name__)
# Rules that say in words what to look for. The others hold company data and are applied by code only.
GUIDED = {name: rule for name, rule in GUARDRAIL.items() if rule.guide}
# Read while starting, so a code that does not exist stops the service and not the first run with a finding.
CODES = {name: ProblemCode(rule.code) for name, rule in GUIDED.items()}
# SmartBot reads 90,000 characters at most, with the instructions and the JSON around the pages.
BATCH_CHARS = 40_000
WORKERS = 4
INSTRUCTIONS = (
    "Bạn kiểm duyệt các trang hồ sơ mời thầu trong pages trước khi chúng được đưa cho AI soạn hồ sơ. "
    "Chỉ tìm vi phạm các luật dưới đây, không nhận xét gì khác. Mỗi vi phạm ghi tên luật (rule), số trang (page) "
    "và câu vi phạm (quote). quote chép đúng từng ký tự như trên trang, kể cả lỗi chính tả, chữ không dấu và "
    "ký tự lạ, không sửa lại cho dễ đọc. Không có vi phạm thì findings là danh sách rỗng. Không chắc thì không báo."
)


class Finding(ApiModel):
    """No limits here: one finding the model wrote badly is dropped alone, the others still count."""

    rule: str
    page: int
    quote: str


class ModerationOutput(ApiModel):
    findings: list[Finding]


class ModerationInput(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.MODERATE

    pages: list[Page]


def moderate(pages: list[Page], llm: Llm) -> list[Problem]:
    """Blockers for the pages the model reports. A finding counts only when its quote is on that page.

    Long input is read in parts, at the same time. A part the model fails on adds nothing, and the patterns decide alone.
    """
    if not pages or not GUIDED:
        return []
    with ThreadPoolExecutor(WORKERS) as pool:
        found = [finding for part in pool.map(lambda batch: _ask(batch, llm), _batches(pages)) for finding in part]
    places = dict.fromkeys((finding.rule, finding.page) for finding in found)
    return [Problem(code=CODES[rule], level="BLOCKER", page=page) for rule, page in places]


def instructions() -> str:
    """The guide and the examples of every guided rule, as written in app/rules/guardrail.yaml."""
    return "\n\n".join([INSTRUCTIONS, *(_describe(name, rule) for name, rule in GUIDED.items())])


def _ask(pages: list[Page], llm: Llm) -> list[Finding]:
    try:
        findings = llm.ask(instructions(), ModerationInput(pages=pages), ModerationOutput).findings
    except (ModelError, ModelTimeout) as error:
        LOG.warning("The moderator did not answer for %s pages, only the patterns were applied: %s",
                    len(pages), type(error).__name__)
        return []
    proven = [finding for finding in findings if finding.rule in GUIDED and _is_quoted(finding, pages)]
    if len(proven) < len(findings):
        LOG.warning("The moderator made %s findings without a rule or a real quote", len(findings) - len(proven))
    return proven


def _batches(pages: list[Page]) -> list[list[Page]]:
    """A page longer than a batch gets a batch of its own. The model then refuses it, which is logged."""
    batches: list[list[Page]] = [[]]
    size = 0
    for page in pages:
        if batches[-1] and size + len(page.text) > BATCH_CHARS:
            batches.append([])
            size = 0
        batches[-1].append(page)
        size += len(page.text)
    return batches


def _describe(name: str, rule: Rule) -> str:
    lines = [f"Luật {name}: {rule.guide}"]
    lines += [f"Phải báo: {text}" for text in rule.examples.flag]
    lines += [f"Không báo: {text}" for text in rule.examples.passed]
    return "\n".join(lines)


def _is_quoted(finding: Finding, pages: list[Page]) -> bool:
    """A few letters, or only a hidden number, are on every page and prove nothing."""
    if finding.page < 1 or len(normalize(finding.quote.replace(MASK, ""))) < MIN_QUOTE:
        return False
    return not ungrounded([Citation.model_construct(page=finding.page, quote=finding.quote)], pages)
