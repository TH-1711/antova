"""Cổng chống bịa: câu trích phải có thật, ngưỡng và phép so phải khớp câu trích."""

import re

from app.etl.evidence import Evidence, normalize
from app.requirements.criteria import CheckedCriterion, Criterion

# Chỗ HSMT để trống cho hệ thống đấu thầu tự điền.
_BLANK = re.compile(r"_{2,}|\[[^\]]*(?:hệ thống|trích xuất|e-tbmt)")
_NUMBER = re.compile(r"(?<![\w.,])(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d+))?(?:\s*(nghìn|ngàn|triệu|tỷ|tỉ)\b)?")
_SCALE = {"nghìn": 1e3, "ngàn": 1e3, "triệu": 1e6, "tỷ": 1e9, "tỉ": 1e9}
# Không có "năm", vì trong HSMT chữ này hầu như luôn chỉ thời gian.
_WORDS = {"một": 1, "hai": 2, "ba": 3, "bốn": 4, "sáu": 6, "bảy": 7, "tám": 8, "chín": 9, "mười": 10}
_AT_LEAST = re.compile(r"tối thiểu|ít nhất|không (?:ít|thấp|nhỏ|dưới) |trở lên|≥|>=")
_AT_MOST = re.compile(r"tối đa|không (?:quá|vượt)|trong vòng|≤|<=")


def check(criterion: Criterion, evidence: Evidence) -> CheckedCriterion:
    problem = evidence.problem(criterion.page, criterion.quote)
    quote = normalize(criterion.quote)
    blank = bool(_BLANK.search(quote))
    if not problem and blank and (criterion.value is None or criterion.value not in numbers(quote)):
        # Mô hình có đưa ra số thì số đó cũng không có trong câu trích, nên bỏ.
        empty = criterion.model_copy(update={"op": None, "value": None, "unit": None, "left_blank": True})
        return CheckedCriterion(criterion=empty, check="khong_co_trong_hsmt")
    problem = problem or _threshold_problem(criterion, quote, blank)
    return CheckedCriterion(criterion=criterion, check="can_nguoi_xem" if problem else "ok", problem=problem)


def _threshold_problem(criterion: Criterion, quote: str, blank: bool) -> str | None:
    if criterion.left_blank and not blank:
        return "Mô hình báo HSMT để trống, nhưng câu trích không có chỗ trống."
    if criterion.value is None:
        return None
    if criterion.op is None:
        return "Có ngưỡng nhưng thiếu phép so."
    if criterion.value not in numbers(quote) and not _means_none(criterion, quote):
        return f"Ngưỡng {criterion.value:g} không có trong câu trích."
    at_least, at_most = bool(_AT_LEAST.search(quote)), bool(_AT_MOST.search(quote))
    if at_least != at_most and criterion.op == ("<=" if at_least else ">="):
        return f"Phép so {criterion.op} ngược với câu trích."
    return None


def _means_none(criterion: Criterion, quote: str) -> bool:
    """"Không có hợp đồng ..." là ngưỡng 0 dù câu trích không ghi số 0."""
    return criterion.value == 0 and "không" in quote


def numbers(text: str) -> set[float]:
    """Mọi con số trong câu, viết kiểu Việt Nam: 1.900.000.000, 12,5, 1,9 tỷ."""
    found = {float(value) for word, value in _WORDS.items() if re.search(rf"\b{word}\b", text)}
    for whole, fraction, scale in _NUMBER.findall(text):
        found.add(round(float(f"{whole.replace('.', '')}.{fraction or 0}") * _SCALE.get(scale, 1), 6))
    return found
