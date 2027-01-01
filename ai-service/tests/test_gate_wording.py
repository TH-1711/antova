"""Cổng chống bịa trước các cách viết hay gặp trong HSMT: mỗi luật có câu phải chặn và câu đúng phải qua."""

import pytest

from app.etl.evidence import Evidence
from app.requirements.criteria import CheckedCriterion, Criterion
from app.requirements.gate import check
from app.shared import Page


def gate(text: str, op: str, value: float, unit: str, quote: str | None = None) -> CheckedCriterion:
    criterion = Criterion(
        name="x", group="ky_thuat", metric="other", op=op, value=value, unit=unit, applies_to=["doc_lap"],
        documents=[], left_blank=False, page=1, quote=quote or text,
    )
    return check(criterion, Evidence([Page(page=1, text=text)]))


def blocked(result: CheckedCriterion, reason: str) -> None:
    assert result.check == "can_nguoi_xem"
    assert reason in (result.problem or "")


@pytest.mark.parametrize(("phrase", "wrong_op", "right_op"), [
    ("không được thấp hơn", "<=", ">="), ("không được ít hơn", "<=", ">="), ("không được nhỏ hơn", "<=", ">="),
    ("không thấp hơn", "<=", ">="), ("từ", "<=", ">="), ("lớn hơn hoặc bằng", "<=", ">="),
    ("không được vượt quá", ">=", "<="), ("không được quá", ">=", "<="), ("không lớn hơn", ">=", "<="),
    ("không cao hơn", ">=", "<="), ("nhỏ hơn hoặc bằng", ">=", "<="),
])
def test_direction_is_read_from_the_words_before_the_number(phrase: str, wrong_op: str, right_op: str) -> None:
    text = f"Thời gian bảo hành {phrase} 12 tháng."
    blocked(gate(text, wrong_op, 12, "thang"), "ngược")
    assert gate(text, right_op, 12, "thang").check == "ok"


@pytest.mark.parametrize(("text", "op", "value", "unit"), [
    ("Đã hoàn thành 02 hợp đồng tương tự trong vòng 03 năm.", ">=", 2, "hop_dong"),
    ("Tối thiểu 03 (ba) hợp đồng tương tự trong vòng 05 năm.", ">=", 3, "hop_dong"),
    ("Tối thiểu 03 hợp đồng tương tự trong vòng 05 năm.", "<=", 5, "nam"),
    ("Có kinh nghiệm 05 năm trở lên.", ">=", 5, "nam"),
    ("Giao hàng trong 60 ngày kể từ 02 ngày sau khi ký.", "<=", 60, "ngay"),
])
def test_a_marker_belongs_only_to_the_number_beside_it(text: str, op: str, value: float, unit: str) -> None:
    assert gate(text, op, value, unit).check == "ok"


@pytest.mark.parametrize(("text", "op", "value", "unit"), [
    ("Tối thiểu 03 hợp đồng tương tự trong vòng 05 năm.", "<=", 3, "hop_dong"),
    ("Có kinh nghiệm 05 năm trở lên.", "<=", 5, "nam"),
])
def test_a_second_marker_does_not_hide_a_reversed_one(text: str, op: str, value: float, unit: str) -> None:
    blocked(gate(text, op, value, unit), "ngược")


@pytest.mark.parametrize(("text", "value", "unit", "wrong"), [
    ("Thời gian phản hồi: <= 4 giờ.", 4, "gio", "ngay"),
    ("Thời gian thực hiện tối đa 60 ngày.", 60, "ngay", "thang"),
    ("Nhân sự tối đa 05 người.", 5, "nguoi", "hop_dong"),
])
def test_unit_must_be_the_one_after_the_number(text: str, value: float, unit: str, wrong: str) -> None:
    blocked(gate(text, "<=", value, wrong), "Đơn vị")
    assert gate(text, "<=", value, unit).check == "ok"


@pytest.mark.parametrize(("text", "value", "unit"), [
    ("Doanh thu tối thiểu là 1.900.000.000 (7)VND.", 1_900_000_000, "VND"),
    ("Doanh thu tối thiểu là 1,9 tỷ đồng.", 1_900_000_000, "VND"),
    ("Doanh thu tối thiểu bằng 30 % giá gói thầu.", 30, "phan_tram"),
    ("Có tối thiểu 02 đồng thời là kỹ sư.", 2, "nguoi"),
])
def test_unit_check_accepts_the_usual_spellings(text: str, value: float, unit: str) -> None:
    assert gate(text, ">=", value, unit).check == "ok"


def test_a_year_is_not_a_threshold() -> None:
    text = "Doanh thu năm 2025 tối thiểu 5 tỷ đồng."
    blocked(gate(text, ">=", 2025, "VND"), "không có trong câu trích")
    assert gate(text, ">=", 5_000_000_000, "VND").check == "ok"


def test_zero_needs_a_sentence_that_rules_something_out() -> None:
    blocked(gate("Tối thiểu 3 năm kinh nghiệm, không tính liên danh.", ">=", 0, "nam"), "không có trong câu trích")
    assert gate("Không có hợp đồng không hoàn thành trong 3 năm.", "==", 0, "hop_dong").check == "ok"


@pytest.mark.parametrize(("text", "op", "value"), [
    ("Phần mềm có số lượng key < 201.", ">=", 201),
    ("Phần mềm có số lượng key < 201.", "<=", 201),
    ("Số lượng key > 5.", ">=", 5),
    ("- Không chào hoặc chào vượt quá thời gian 60 ngày.", "<=", 60),
])
def test_a_failing_condition_goes_to_a_person(text: str, op: str, value: float) -> None:
    blocked(gate(text, op, value, "khac"), "điều kiện bị loại")


def quoted(text: str, quote: str) -> str | None:
    return Evidence([Page(page=1, text=text)]).problem(1, quote)


@pytest.mark.parametrize("lead", [
    "không bắt buộc phải", "không nhất thiết phải", "không yêu cầu", "không cần thiết phải", "được miễn",
])
def test_quote_may_not_drop_what_waives_it(lead: str) -> None:
    text = f"Nhà thầu {lead} nộp bảo đảm dự thầu."
    assert "ngay trước" in (quoted(text, "nộp bảo đảm dự thầu") or "")
    assert quoted(text, f"{lead} nộp bảo đảm dự thầu") is None


@pytest.mark.parametrize("tail", [
    " là không bắt buộc", ": Không áp dụng", " là không yêu cầu", " thì không cần thiết",
])
def test_quote_may_not_drop_a_waiver_right_after_it(tail: str) -> None:
    text = f"Nộp bảo đảm dự thầu{tail}."
    assert "ngay sau" in (quoted(text, "Nộp bảo đảm dự thầu") or "")
    assert quoted(text, text.rstrip(".")) is None


@pytest.mark.parametrize("text", [
    "Nộp bảo đảm dự thầu\nKhông áp dụng đối với nhà thầu phụ.",
    "Nộp bảo đảm dự thầu | Không yêu cầu",
    "Nộp bảo đảm dự thầu. Không bắt buộc công chứng.",
])
def test_the_next_line_or_cell_is_not_a_waiver(text: str) -> None:
    assert quoted(text, "Nộp bảo đảm dự thầu") is None
