"""Scores one dossier from files: tender documents and company files in, Đạt / Không đạt / Chưa rõ out.

Run in ai-service:
.venv/bin/python -m app.pipeline.dossier --tender IB2600642489 --hsmt <files> --company <files> --out <folder>
"""

import argparse
import json
import logging
import sys
import time
from collections.abc import Sequence
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from app.errors import AiError, MissingDocument
from app.etl.evidence import Evidence
from app.etl.reader import read_document
from app.etl.sections import split_plain, split_sections
from app.etl.tidy import tidy_pages
from app.llm.client import Llm, LlmCall
from app.model.score import CheckStatus, Condition, Consequence, DossierScore, FilePage, Reason
from app.pipeline.cache import CachedLlm
from app.pipeline.hsmt import LLMS, choose_llm
from app.requirements.criteria import CheckedCriterion, Metric, Requirement, Severity
from app.requirements.extraction import extract_section
from app.requirements.merge import merge
from app.service.company_reading import hide_bid_prices, other_tender_files, read_company
from app.service.scoring import score
from app.shared import Page

LOG = logging.getLogger(__name__)
SECTION_CHARS = 5_000
WORKERS = 6
READ_SECONDS = 300
CONSEQUENCES: dict[Severity, Consequence] = {
    "gay_loai": Consequence.REJECTED,
    "duoc_bo_sung": Consequence.ADD_LATER,
    "truoc_ky_hop_dong": Consequence.ADD_LATER,
    "can_lam_ro": Consequence.READ_AGAIN,
}
# Written as a plain amount in the data sheet, but E-CDNT 17.1 and 18.3 only refuse less than that amount.
AT_LEAST: set[Metric] = {"bid_validity", "bid_security_value", "bid_security_validity"}
LABELS = {CheckStatus.PASSED: "Đạt", CheckStatus.FAILED: "Không đạt", CheckStatus.UNCLEAR: "Chưa rõ"}


def read_file(path: Path) -> list[FilePage]:
    """A text file uses a form feed between pages, the same as the sample data."""
    if path.suffix.lower() != ".pdf":
        texts = path.read_text(encoding="utf-8").split("\f")
        return [FilePage(file=path.name, page=number, text=text) for number, text in enumerate(texts, 1)]
    document = read_document(path.read_bytes(), time.monotonic() + READ_SECONDS, lambda count: None)
    for page in document.unread_pages:
        LOG.warning("%s, trang %s: %s", path.name, page.page, page.detail)
    return [FilePage(file=path.name, **page.model_dump()) for page in document.pages]


def read_tender_file(path: Path) -> list[FilePage]:
    """Without the tender documents there is nothing to score against. A company file without pages is only skipped."""
    pages = read_file(path)
    if not pages:
        raise MissingDocument(f"Không đọc được trang nào của {path.name}.")
    return pages


def read_conditions(files: Sequence[list[FilePage]], llm: Llm) -> list[Condition]:
    """Each file is read apart, because page numbers start again in every file."""
    jobs = []
    for pages in files:
        tidy = tidy_pages(list(pages))
        jobs += [(pages, section, Evidence(tidy)) for section in _sections(pages[0].file, tidy)]
    with ThreadPoolExecutor(WORKERS) as pool:
        found = list(pool.map(lambda job: extract_section(llm, job[1].label, job[1].pages, job[2]), jobs))
    conditions: list[Condition] = []
    for pages in files:
        items = [item for job, part in zip(jobs, found, strict=True) if job[0] is pages for item in part]
        conditions += _conditions(pages, items, len(conditions))
    return conditions


def score_files(tender: str, conditions: list[Condition], company: list[FilePage], public: list[str],
                llm: Llm) -> DossierScore:
    ignored = other_tender_files(company, tender)
    pages = hide_bid_prices([page for page in company if page.file not in ignored], public)
    return score(conditions, read_company(conditions, pages, llm), ignored)


def _sections(name: str, pages: list[Page]):
    try:
        return split_sections(pages, SECTION_CHARS)
    except MissingDocument:
        return split_plain(name, pages, SECTION_CHARS)


def _conditions(pages: list[FilePage], items: list[CheckedCriterion], start: int) -> list[Condition]:
    scans = {page.page for page in pages if page.scanned}
    requirements = merge(items, Evidence(tidy_pages(list(pages))))
    return [_condition(f"Y{start + index:03}", pages[0].file, requirement, scans)
            for index, requirement in enumerate(requirements, 1)]


def _condition(code: str, file: str, item: Requirement, scans: set[int]) -> Condition:
    source = item.sources[0]
    problem = None
    if item.check == "khong_co_trong_hsmt":
        problem = Reason.BLANK_IN_TENDER
    elif item.check == "can_nguoi_xem" or source.page in scans:
        problem = Reason.REQUIREMENT_DOUBTFUL
    op = ">=" if item.op == "==" and item.metric in AT_LEAST else item.op
    return Condition(
        id=code, name=item.name, op=op, value=item.value, unit=item.unit, documents=item.documents, file=file,
        page=source.page, quote=source.quote, consequence=CONSEQUENCES[item.severity], problem=problem,
    )


def render(result: DossierScore) -> str:
    order = [CheckStatus.FAILED, CheckStatus.UNCLEAR, CheckStatus.PASSED]
    rows = sorted(result.results, key=lambda row: order.index(row.status))
    lines = [f"Kết luận: {result.conclusion}", ""]
    lines += [f"Bỏ qua, vì thuộc gói khác: {name}" for name in result.ignored_files]
    for row in rows:
        mark = " (cần người xác nhận)" if row.confirm else ""
        lines.append(f"[{LABELS[row.status]}] {row.name}, trang {row.page}: {row.reason}{mark}")
    return "\n".join(lines)


def open_llm(kind: str, folder: Path, calls: list[LlmCall]) -> Llm:
    model, make_llm = choose_llm(kind)
    return CachedLlm(make_llm(calls.append), model, folder / "cache")


def main() -> int:
    parser = argparse.ArgumentParser(description="Chấm một bộ hồ sơ dự thầu.")
    parser.add_argument("--tender", required=True, help="Mã gói thầu, ví dụ IB2600642489.")
    parser.add_argument("--hsmt", type=Path, nargs="+", required=True)
    parser.add_argument("--company", type=Path, nargs="+", required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--llm", choices=LLMS, default="api")
    args = parser.parse_args()
    logging.basicConfig(level=logging.WARNING, format="%(message)s")
    calls: list[LlmCall] = []
    started = time.monotonic()
    try:
        llm = open_llm(args.llm, args.out, calls)
        tender_files = [read_tender_file(path) for path in args.hsmt]
        conditions = read_conditions(tender_files, llm)
        company = [page for path in args.company for page in read_file(path)]
        public = [page.text for pages in tender_files for page in pages]
        result = score_files(args.tender, conditions, company, public, llm)
    except (AiError, RuntimeError, OSError) as error:
        print(error, file=sys.stderr)
        return 1
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "score.json").write_text(json.dumps({
        "conditions": [condition.model_dump(mode="json") for condition in conditions],
        "score": result.model_dump(mode="json"),
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(render(result))
    print(f"\n{len(conditions)} yêu cầu, {len(calls)} lượt gọi, {sum(call.input_tokens for call in calls)} token vào, "
          f"{sum(call.output_tokens for call in calls)} token ra, {time.monotonic() - started:.0f} giây")
    return 0


if __name__ == "__main__":
    sys.exit(main())
