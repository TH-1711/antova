"""Đọc một HSMT dạng PDF, xuất JSON tiêu chí và bản tóm tắt Markdown.

Chạy trong ai-service: .venv/bin/python -m app.pipeline.hsmt <file.pdf>
"""

import argparse
import json
import logging
import sys
from collections.abc import Callable
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Any

import httpx

from app.config import load_settings, load_smartbot_keys, read_env
from app.errors import AiError
from app.etl import docling_reader, reader
from app.etl.evidence import Evidence
from app.etl.sections import Section, split_sections
from app.llm.client import ClaudeLlm, Llm, LlmCall
from app.llm.smartbot import SmartBotLlm
from app.pipeline.cache import CachedLlm
from app.requirements.criteria import CheckedCriterion, Requirement
from app.requirements.extraction import extract_section
from app.requirements.merge import merge
from app.requirements.render import render
from app.shared import Page

LOG = logging.getLogger(__name__)
# Chạy ngoài luồng của backend nên chờ được lâu hơn mức 45 giây của endpoint.
TIMEOUT = httpx.Timeout(300, connect=10)
WORKERS = 3
# SmartBot gọi lại tối đa ba lần trong mức này. Một phần của HSMT thường mất 3 tới 14 giây.
SMARTBOT_SECONDS = 120
LLMS = ("api", "smartbot")

READERS: dict[str, Callable[[Path], list[Page]]] = {
    "pdfplumber": reader.read_pages,
    "docling": docling_reader.read_pages,
}
LlmFactory = Callable[[Callable[[LlmCall], None]], Llm]


@dataclass
class SectionRun:
    """Kết quả đọc một phần. calls rỗng nghĩa là lấy lại câu trả lời đã lưu."""

    section: Section
    calls: list[LlmCall] = field(default_factory=list)
    items: list[CheckedCriterion] = field(default_factory=list)
    error: str | None = None


def run(name: str, pages: list[Page], out: Path, model: str, make_llm: LlmFactory) -> bool:
    """Trả True khi đọc đủ mọi phần. Phần lỗi được ghi tên trong kết quả, chạy lại chỉ gọi phần đó."""
    sections = split_sections(pages)
    numbers = {page.page for section in sections for page in section.pages}
    evidence = Evidence([page for page in pages if page.page in numbers])

    def read(section: Section) -> SectionRun:
        result = SectionRun(section)
        llm = CachedLlm(make_llm(result.calls.append), model, out / "cache")
        try:
            result.items = extract_section(llm, section.label, section.pages, evidence)
        except AiError as error:
            result.error = error.message
        LOG.info("%s: %s tiêu chí, %s lượt gọi%s", section.label, len(result.items), len(result.calls),
                 f", LỖI: {result.error}" if result.error else "")
        return result

    with ThreadPoolExecutor(WORKERS) as pool:
        runs = list(pool.map(read, sections))
    requirements = merge([item for part in runs for item in part.items], evidence)
    _write(name, out, runs, requirements)
    return not any(part.error for part in runs)


def _write(name: str, out: Path, runs: list[SectionRun], requirements: list[Requirement]) -> None:
    unread = [part.section.label for part in runs if part.error]
    result: dict[str, Any] = {
        "document": name,
        "complete": not unread,
        "requirements": [item.model_dump() for item in requirements],
        "blocked_first": _blocked_first(runs),
        "sections": [
            {"label": part.section.label, "error": part.error, "calls": [asdict(call) for call in part.calls]}
            for part in runs
        ],
        "usage": _usage([call for part in runs for call in part.calls]),
    }
    out.mkdir(parents=True, exist_ok=True)
    (out / "requirements.json").write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    # usage ở trên chỉ tính lần chạy này. File này cộng dồn qua các lần chạy lại.
    with (out / "calls.jsonl").open("a", encoding="utf-8") as log:
        log.writelines(json.dumps({"section": part.section.label, **asdict(call)}, ensure_ascii=False) + "\n"
                       for part in runs for call in part.calls)
    (out / "summary.md").write_text(render(name, requirements, unread), encoding="utf-8")


def _blocked_first(runs: list[SectionRun]) -> list[dict[str, Any]]:
    """Câu bị chặn ở lần trả lời đầu, kể cả câu đã sửa được ở lần sau."""
    return [
        {"name": item.criterion.name, "page": item.criterion.page, "problem": item.first_problem,
         "fixed": item.problem is None}
        for part in runs for item in part.items if item.first_problem
    ]


def _usage(calls: list[LlmCall]) -> dict[str, float]:
    return {
        "calls": len(calls),
        "input_tokens": sum(call.input_tokens for call in calls),
        "output_tokens": sum(call.output_tokens for call in calls),
        "model_seconds": round(sum(call.seconds for call in calls), 1),
    }


def choose_llm(kind: str) -> tuple[str, LlmFactory]:
    """Lệnh này luôn gọi mô hình thật, bất kể chế độ của dịch vụ."""
    env = read_env()
    if kind == "smartbot":
        keys = load_smartbot_keys(env)
        return SmartBotLlm.name, lambda on_call: SmartBotLlm(keys, SMARTBOT_SECONDS, on_call=on_call)
    settings = load_settings({**env, "ANTOVA_AI_MODE": "api"})
    return settings.model, lambda on_call: ClaudeLlm(settings, timeout=TIMEOUT, on_call=on_call)


def main() -> int:
    parser = argparse.ArgumentParser(description="Trích yêu cầu từ HSMT dạng PDF.")
    parser.add_argument("pdf", type=Path)
    parser.add_argument("--out", type=Path, help="Mặc định là thư mục output cạnh file PDF.")
    parser.add_argument("--reader", choices=READERS, default="pdfplumber")
    parser.add_argument("--llm", choices=LLMS, default="api",
                        help="api cần ANTOVA_LLM_API_KEY. smartbot cần bốn biến ANTOVA_VNPT_SMARTBOT_*.")
    args = parser.parse_args()
    out = args.out or args.pdf.parent / "output"
    logging.basicConfig(level=logging.WARNING, format="%(message)s")
    LOG.setLevel(logging.INFO)
    try:
        model, make_llm = choose_llm(args.llm)
        complete = run(args.pdf.name, READERS[args.reader](args.pdf), out, model, make_llm)
    except (AiError, RuntimeError, OSError) as error:
        print(error, file=sys.stderr)
        return 1
    print(f"Đã ghi {out / 'summary.md'} và {out / 'requirements.json'}")
    return 0 if complete else 1


if __name__ == "__main__":
    sys.exit(main())
