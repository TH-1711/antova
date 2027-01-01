"""Trích HSMT qua cổng chống bịa. HSMT dài thì cắt theo Chương, Mục rồi hỏi song song, để xong trước khi backend bỏ cuộc.
"""

import logging
import time
from concurrent.futures import FIRST_EXCEPTION, ThreadPoolExecutor, wait
from typing import get_args

from app.errors import ModelError, ModelTimeout
from app.etl.evidence import Evidence
from app.etl.sections import Section, split_plain, split_sections
from app.etl.tidy import tidy_pages
from app.llm.client import Llm
from app.requirements import criteria
from app.requirements.criteria import SEVERITIES, UNITS, CheckedCriterion, number_text
from app.requirements.extraction import extract_section
from app.requirements.merge import ONCE_PER_TENDER, merge
from app.requirements.scan import for_review, split_scanned
from app.requirements.schemas import ExtractedRequirement, ExtractionResult, Unproven
from app.shared import Page

LOG = logging.getLogger(__name__)
# Tới mức này thì đọc một lượt, không cần tìm Chương. Dài hơn thì một lượt vừa chậm vừa dễ sót.
MAX_SINGLE_CALL = 12_000
# Phần càng dài thì càng ít lượt gọi nhưng mỗi lượt càng lâu. Mức này nhỏ hơn mức của lệnh chạy riêng.
SECTION_CHARS = 5_000
WORKERS = 20
# Backend chờ tối đa 60 giây.
DEADLINE_SECONDS = 55
RETRY_UNTIL_SECONDS = 35


def extract_document(pages: list[Page], llm: Llm, partial: bool = False) -> ExtractionResult:
    """partial: pages are the changed clauses of an amendment. They have no chapters and may hold no requirement."""
    tidy = tidy_pages(pages)
    sections = split_plain("HSMT", tidy, SECTION_CHARS) if partial else _sections(tidy)
    numbers = {page.page for section in sections for page in section.pages}
    evidence = Evidence([page for page in tidy if page.page in numbers])
    items = _read_all(sections, evidence, llm)
    # Merged apart, so a sign misread on a scan never changes a requirement from a text page.
    from_text, from_scan = split_scanned(items, pages, lambda item: item.criterion.page)
    if not items and not partial:
        raise ModelError("AI không tìm thấy yêu cầu nào trong HSMT đã nạp. Kiểm tra lại nội dung.")
    result = _to_result(merge(from_text, evidence), evidence)
    result.needs_review += for_review(merge(from_scan, evidence))
    if not partial:
        result.not_found = _not_found(items)
    return result


def _sections(pages: list[Page]) -> list[Section]:
    if sum(len(page.text) for page in pages) <= MAX_SINGLE_CALL:
        return split_plain("HSMT", pages, MAX_SINGLE_CALL)
    return split_sections(pages, SECTION_CHARS)


def _not_found(items: list[CheckedCriterion]) -> list[criteria.Metric]:
    """The checklist: kinds a tender states once that no part gave, in the order of the list of kinds.

    A kind that was read but could not be proven is in needs_review, not here: it was found.
    """
    found = {item.criterion.metric for item in items}
    return [metric for metric in get_args(criteria.Metric) if metric in ONCE_PER_TENDER and metric not in found]


def _read_all(sections: list[Section], evidence: Evidence, llm: Llm) -> list[CheckedCriterion]:
    """Một phần lỗi thì cả lần trích là lỗi. Trả danh sách thiếu mà không báo thì nhà thầu sẽ bỏ sót yêu cầu."""
    started = time.monotonic()

    def read(section: Section) -> list[CheckedCriterion]:
        return extract_section(llm, section.label, section.pages, evidence,
                               may_retry=lambda: time.monotonic() - started < RETRY_UNTIL_SECONDS)

    pool = ThreadPoolExecutor(WORKERS)
    try:
        futures = [pool.submit(read, section) for section in sections]
        done, unfinished = wait(futures, timeout=DEADLINE_SECONDS, return_when=FIRST_EXCEPTION)
        for future in done:
            # Có phần lỗi thì dừng ngay ở đây, các phần chưa gọi được hủy.
            future.result()
        if unfinished:
            raise ModelTimeout("AI chưa đọc xong HSMT trong thời gian cho phép. Vui lòng trích lại.")
        items = [item for future in futures for item in future.result()]
    finally:
        pool.shutdown(wait=False, cancel_futures=True)
    LOG.info("Đọc %s phần, %s tiêu chí, %.1f giây", len(sections), len(items), time.monotonic() - started)
    return items


def _to_result(found: list[criteria.Requirement], evidence: Evidence) -> ExtractionResult:
    requirements, unproven = [], []
    for item in found:
        source = item.sources[0]
        reason = evidence.problem(source.page, source.quote)
        if reason:
            unproven.append(Unproven(name=item.name, page=source.page, quote=source.quote, reason=reason))
        else:
            requirements.append(_to_requirement(item))
    return ExtractionResult(mode="API", requirements=requirements, needs_review=unproven)


def _to_requirement(item: criteria.Requirement) -> ExtractedRequirement:
    doubtful = item.check == "can_nguoi_xem"
    return ExtractedRequirement(
        **item.model_dump(include={"name", "group", "metric", "applies_to", "documents", "sources"}),
        # Ngưỡng chưa chắc đúng thì không đưa cho bộ chấm.
        **({} if doubtful else item.model_dump(include={"op", "value", "unit"})),
        condition=_condition(item)[:1000],
        page=item.sources[0].page,
        quote=item.sources[0].quote,
        severity=SEVERITIES["can_lam_ro" if doubtful else item.severity],
        # Hai chỗ mâu thuẫn nhau vẫn qua cổng, vì câu trích của chúng đều có thật.
        guard_passed=item.problem is None,
        guard_reason=item.problem,
    )


def _condition(item: criteria.Requirement) -> str:
    """Giữ dạng ">= 900.000.000 VND" mà giao diện đang đọc."""
    if item.check == "can_nguoi_xem":
        return f"Cần đọc lại trang gốc. {' '.join(item.notes)}"
    if item.check == "khong_co_trong_hsmt":
        return "Không có trong HSMT, tra E-TBMT"
    if item.value is None:
        return "Phải đáp ứng"
    if item.value == 0 and item.op == "==":
        return "Không có"
    unit = "VND" if item.unit == "VND" else UNITS[item.unit or "khac"]
    sign = "" if item.op == "==" else f"{item.op} "
    return f"{sign}{number_text(item.value)} {unit}".strip()
