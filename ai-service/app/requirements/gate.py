"""Cổng chống bịa: câu trích phải có thật, ngưỡng, phép so và đơn vị phải khớp câu trích."""

import re
from typing import NamedTuple

from app.etl.evidence import Evidence, normalize
from app.requirements.criteria import CheckedCriterion, Criterion, Op, Unit

# Chỗ HSMT để trống cho hệ thống đấu thầu tự điền.
_BLANK = re.compile(r"_{2,}|\[[^\]]*(?:hệ thống|trích xuất|e-tbmt)")
_NUMBER = re.compile(r"(?<![\w.,])(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d+))?(?:\s*(nghìn|ngàn|triệu|tỷ|tỉ)\b)?")
_SCALE = {"nghìn": 1e3, "ngàn": 1e3, "triệu": 1e6, "tỷ": 1e9, "tỉ": 1e9}
# Không có "năm", vì trong HSMT chữ này hầu như luôn chỉ thời gian.
_WORDS = {"một": 1, "hai": 2, "ba": 3, "bốn": 4, "sáu": 6, "bảy": 7, "tám": 8, "chín": 9, "mười": 10}
_WORD = re.compile(rf"\b({'|'.join(_WORDS)})\b")
_YEAR = re.compile(r"(?:19|20)\d\d")

# Từ chỉ chiều đứng trước con số. Chỉ tính từ gần con số nhất trong cùng ý.
_AT_LEAST = re.compile(
    r"tối thiểu|ít nhất|không (?:được )?(?:(?:ít|thấp|nhỏ) hơn|dưới)|lớn hơn hoặc bằng|(?<!kể )\btừ(?=\s*$)|≥|>="
)
_AT_MOST = re.compile(
    r"tối đa|không (?:được )?(?:vượt|quá|(?:lớn|cao|nhiều) hơn)|trong vòng|nhỏ hơn hoặc bằng|≤|<="
)
_AFTER: dict[str, Op] = {"trở lên": ">=", "trở xuống": "<="}
_CLAUSE_END = re.compile(r"[.;,|](?=\s|$)")

# "số lượng < 201" hay "Không chào hoặc chào vượt quá ..." nói cái bị loại, nên chiều so sánh là ngược lại.
_STRICT = re.compile(r"[<>](?!=)\s*$")
_NOT = re.compile(r"^\W*không ")
_NONE_OF = re.compile(r"\bkhông (?:được )?(?:đang )?(?:có|để|vi phạm|nợ|bị)\b")

_UNIT_AFTER = re.compile(
    r"(?:\s*\([^)]*\))*\s*(hợp đồng|giờ|tiếng|ngày|tháng|năm|người|nhân sự|%|vnđ|vnd|đồng(?! thời))(?!\w)"
)
_UNITS: dict[str, Unit] = {
    "hợp đồng": "hop_dong", "giờ": "gio", "tiếng": "gio", "ngày": "ngay", "tháng": "thang", "năm": "nam",
    "người": "nguoi", "nhân sự": "nguoi", "%": "phan_tram", "vnđ": "VND", "vnd": "VND", "đồng": "VND",
}


class _Found(NamedTuple):
    value: float
    start: int
    end: int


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
    return _figure_problem(criterion, quote)


def _figure_problem(criterion: Criterion, quote: str) -> str | None:
    """Đối chiếu ngưỡng với những chỗ con số đó xuất hiện trong câu trích."""
    found = _find(quote)
    places = [index for index, one in enumerate(found) if one.value == criterion.value]
    if not places:
        return None if _means_none(criterion, quote) else f"Ngưỡng {criterion.value:g} không có trong câu trích."
    return (
        _failing_problem(criterion, quote, found, places)
        or _direction_problem(criterion, quote, found, places)
        or _unit_problem(criterion, quote, found, places)
    )


def _failing_problem(criterion: Criterion, quote: str, found: list[_Found], places: list[int]) -> str | None:
    strict = any(_STRICT.search(_before(quote, found, index)) for index in places)
    refused = _NOT.match(quote) and criterion.value != 0 and not _starts_with_marker(quote)
    if strict or refused:
        return "Câu trích có thể là điều kiện bị loại, cần người xem chiều so sánh."
    return None


def _starts_with_marker(quote: str) -> bool:
    """"Không được thấp hơn ..." mở đầu bằng chữ không nhưng vẫn là yêu cầu."""
    rest = quote[quote.index("không"):]
    return bool(_AT_LEAST.match(rest) or _AT_MOST.match(rest))


def _direction_problem(criterion: Criterion, quote: str, found: list[_Found], places: list[int]) -> str | None:
    stated = {_direction(quote, found, index) for index in places} - {None}
    if stated and criterion.op != "==" and criterion.op not in stated:
        return f"Phép so {criterion.op} ngược với câu trích."
    return None


def _direction(quote: str, found: list[_Found], index: int) -> Op | None:
    after = _after(quote, found, index)
    for words, op in _AFTER.items():
        if words in after:
            return op
    before = _before(quote, found, index)
    markers = [(m.end(), op) for pattern, op in ((_AT_LEAST, ">="), (_AT_MOST, "<=")) for m in pattern.finditer(before)]
    return max(markers)[1] if markers else None


def _unit_problem(criterion: Criterion, quote: str, found: list[_Found], places: list[int]) -> str | None:
    if criterion.unit in (None, "khac"):
        return None
    written = [_UNIT_AFTER.match(quote, found[index].end) for index in places]
    units = {_UNITS[match[1]] for match in written if match}
    if units and criterion.unit not in units:
        return f"Đơn vị {criterion.unit} khác đơn vị ghi sau con số trong câu trích."
    return None


def _before(quote: str, found: list[_Found], index: int) -> str:
    """Đoạn đứng trước con số, không lấn sang con số hay ý đứng trước."""
    start = found[index - 1].end if index else 0
    return _CLAUSE_END.split(quote[start:found[index].start])[-1]


def _after(quote: str, found: list[_Found], index: int) -> str:
    end = found[index + 1].start if index + 1 < len(found) else len(quote)
    return _CLAUSE_END.split(quote[found[index].end:end])[0]


def _means_none(criterion: Criterion, quote: str) -> bool:
    """"Không có hợp đồng ..." là ngưỡng 0 dù câu trích không ghi số 0."""
    return criterion.value == 0 and bool(_NONE_OF.search(quote))


def _find(text: str) -> list[_Found]:
    """Các con số theo thứ tự xuất hiện. Số của "năm 2025" là mốc thời gian, không phải ngưỡng."""
    found = [_Found(float(_WORDS[m[1]]), m.start(), m.end()) for m in _WORD.finditer(text)]
    for match in _NUMBER.finditer(text):
        whole, fraction, scale = match.groups()
        if _YEAR.fullmatch(whole) and text[:match.start()].endswith("năm "):
            continue
        value = round(float(f"{whole.replace('.', '')}.{fraction or 0}") * _SCALE.get(scale, 1), 6)
        found.append(_Found(value, match.start(), match.end()))
    return sorted(found, key=lambda one: one.start)


def numbers(text: str) -> set[float]:
    """Mọi con số trong câu, viết kiểu Việt Nam: 1.900.000.000, 12,5, 1,9 tỷ."""
    return {one.value for one in _find(text)}
