"""Checks made by code before a model reads the input, and before a person reads the draft."""

import re
import unicodedata
from collections.abc import Iterable

from app.core.words import words
from app.etl.grounding import as_pages, ungrounded
from app.model.problem import Problem, ProblemCode
from app.service.bid_price import find_bid_prices
from app.service.injection import find_instruction_pages
from app.service.numbers import without_source
from app.shared import BidContext, Capability, Citation, Page, SourcedRequirement

# About 100 requirements with their quotes. More than that does not fit in one answer of 45 seconds.
MAX_INPUT_CHARS = 60_000
MAX_DETAIL = 200
_GAP = re.compile(rf"\[\s*{words('WORDS_GAP')}\s*:?\s*([^\]]*)\]", re.IGNORECASE)


def check_input(context: BidContext, notes: list[str]) -> list[Problem]:
    size = len(context.model_dump_json(by_alias=True)) + sum(map(len, notes))
    too_long = [_blocker(ProblemCode.INPUT_TOO_LONG, detail=str(size))] if size > MAX_INPUT_CHARS else []
    # The tender documents are public. Only what the company wrote can hold its price.
    public = [_requirement_text(r) for r in context.requirements]
    private = [*notes, *map(_capability_text, context.capabilities)]
    return [*too_long, *_bid_prices(private, public), *_instructions(context.requirements)]


def check_draft(context: BidContext, content: str, citations: list[Citation]) -> list[Problem]:
    content = unicodedata.normalize("NFC", content)
    if not content.strip():
        return [_blocker(ProblemCode.EMPTY_DRAFT)]
    known = [_requirement_text(r) for r in context.requirements]
    known += [text for text in map(_capability_text, context.capabilities) if not find_bid_prices(text)]
    return [
        *_bid_prices([content], known),
        *_false_quotes(context, citations),
        *_forgotten(context, citations),
        *_unknown_numbers(context, content, known),
        *_gaps(content),
    ]


def _bid_prices(texts: Iterable[str], public: list[str]) -> list[Problem]:
    """The detail never holds the price: problems are shown to the model that rewrites the draft."""
    leads = dict.fromkeys(price.lead for text in texts for price in find_bid_prices(text, public))
    return [_blocker(ProblemCode.BID_PRICE_FOUND, detail=lead) for lead in leads]


def _instructions(requirements: list[SourcedRequirement]) -> list[Problem]:
    pages = find_instruction_pages(requirement_pages(requirements))
    return [_blocker(ProblemCode.INSTRUCTION_IN_DOCUMENT, page) for page in pages]


def requirement_pages(requirements: Iterable[SourcedRequirement]) -> list[Page]:
    """What the tender documents say, the only text that is public and may hold orders from outside."""
    return [Page(page=r.page, text=_requirement_text(r)) for r in requirements]


def _false_quotes(context: BidContext, citations: list[Citation]) -> list[Problem]:
    wrong = ungrounded(citations, as_pages(context.requirements))
    places = dict.fromkeys((citation.page, citation.quote) for citation in wrong)
    return [_blocker(ProblemCode.QUOTE_NOT_FOUND, page, quote) for page, quote in places]


def _forgotten(context: BidContext, citations: list[Citation]) -> list[Problem]:
    """A requirement counts as covered when at least one quote comes from it, even a part of it."""
    problems = []
    for requirement in context.requirements:
        same_page = [c for c in citations if c.page == requirement.page]
        if len(ungrounded(same_page, as_pages([requirement]))) == len(same_page):
            problems.append(_blocker(ProblemCode.REQUIREMENT_FORGOTTEN, requirement.page, requirement.name))
    return problems


def _unknown_numbers(context: BidContext, content: str, known: list[str]) -> list[Problem]:
    for price in find_bid_prices(content, known):
        content = content[:price.start] + " " * (price.end - price.start) + content[price.end:]
    tender = " ; ".join(context.tender.model_dump().values())
    return [_blocker(ProblemCode.NUMBER_WITHOUT_SOURCE, detail=n) for n in without_source(content, [tender, *known])]


def _gaps(content: str) -> list[Problem]:
    """Only a suggestion: writing again brings no new data, a person has to add it."""
    gaps = dict.fromkeys(text.strip() for text in _GAP.findall(content))
    return [Problem(code=ProblemCode.MISSING_FACT, level="SUGGESTION", detail=gap[:MAX_DETAIL]) for gap in gaps]


def _requirement_text(requirement: SourcedRequirement) -> str:
    return f"{requirement.name}\n{requirement.condition}\n{requirement.quote}"


def _capability_text(capability: Capability) -> str:
    """The amount follows the name, so a capability named after the bid price is caught too."""
    amount = "" if capability.amount is None else str(capability.amount)
    return f"{capability.name}: {amount}\n{capability.detail}\n{capability.expires_on or ''}"


def _blocker(code: ProblemCode, page: int | None = None, detail: str = "") -> Problem:
    return Problem(code=code, level="BLOCKER", page=page, detail=detail[:MAX_DETAIL])
