"""Cổng chống bịa, gộp trùng và bản tóm tắt."""

from typing import Any

import pytest

from app.etl.evidence import Evidence
from app.requirements.criteria import CheckedCriterion, Criterion
from app.requirements.extraction import RetryInput, extract_section
from app.requirements.gate import check, numbers
from app.requirements.merge import merge
from app.requirements.render import render
from app.shared import Page

PAGES = [
    Page(page=38, text="Doanh thu có giá trị tối thiểu là 1.900.000.000 VND."),
    Page(page=40, text="Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT].\n"
                       "Hiệu lực của E-HSDT là: ≥ 60 ngày [trích xuất theo E-TBMT].\nNộp giấy phép bán hàng."),
    Page(page=50, text="Doanh thu bình quân | tối thiểu là 1.900.000.000 (7)VND | Mẫu số 08"),
    Page(page=64, text="Có thư hỗ trợ của nhà sản xuất.\nThời gian phản hồi : <= 4 giờ"),
    Page(page=65, text="Thời gian phản hồi : <= 4 giờ"),
]
EVIDENCE = Evidence(PAGES)


def criterion(**changes: Any) -> Criterion:
    base = {
        "name": "Doanh thu bình quân", "group": "tai_chinh", "metric": "avg_revenue", "op": ">=",
        "value": 1_900_000_000, "unit": "VND", "applies_to": ["doc_lap"], "documents": [], "left_blank": False,
        "page": 38, "quote": "có giá trị tối thiểu là 1.900.000.000 VND",
    }
    return Criterion(**base | changes)


BLANK = {"name": "Giá trị bảo đảm dự thầu", "group": "bao_dam_du_thau", "metric": "bid_security_value", "page": 40,
         "quote": "Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]", "op": None, "value": None, "unit": None,
         "left_blank": True}
VALIDITY = {"metric": "bid_validity", "value": 60, "unit": "ngay", "page": 40,
            "quote": "Hiệu lực của E-HSDT là: ≥ 60 ngày [trích xuất theo E-TBMT]"}
RESPONSE = {"name": "Thời gian phản hồi", "group": "ky_thuat", "metric": "response_time", "op": "<=", "value": 4,
            "unit": "gio", "page": 64, "quote": "Thời gian phản hồi : <= 4 giờ"}


@pytest.mark.parametrize(("text", "expected"), [
    ("tối thiểu 1.900.000.000 vnd", 1.9e9), ("1,9 tỷ đồng", 1.9e9), ("50 triệu", 5e7), ("12,5 máy", 12.5),
    ("03 nhân viên", 3), ("một lần", 1),
])
def test_vietnamese_numbers(text: str, expected: float) -> None:
    assert expected in numbers(text)


@pytest.mark.parametrize(("changes", "status", "reason"), [
    ({}, "ok", ""),
    (VALIDITY, "ok", ""),
    (BLANK, "khong_co_trong_hsmt", ""),
    (BLANK | {"value": 30_000_000, "op": ">=", "unit": "VND"}, "khong_co_trong_hsmt", ""),
    ({"value": 2_000_000_000}, "can_nguoi_xem", "không có trong câu trích"),
    ({"op": "<="}, "can_nguoi_xem", "ngược"),
    ({"op": None}, "can_nguoi_xem", "phép so"),
    ({"page": 40}, "can_nguoi_xem", "trang 38"),
    ({"left_blank": True}, "can_nguoi_xem", "chỗ trống"),
])
def test_gate(changes: dict, status: str, reason: str) -> None:
    result = check(criterion(**changes), EVIDENCE)
    assert result.check == status
    assert reason in (result.problem or "")
    if status == "khong_co_trong_hsmt":
        assert result.criterion.value is None


GUARD_PAGE = Page(page=7, text="Nhà thầu không được chuyển nhượng hợp đồng cho bên khác.\n"
                               "Nhà thầu không phải nộp bảo đảm thực hiện hợp đồng.\n"
                               "Hàng hóa chưa được phép lưu hành tại Việt Nam.\n"
                               "Doanh thu tối thiểu là 1.900.000.000 VND.\n"
                               "(Ví dụ: bảo hành 36 tháng kể từ ngày nghiệm thu)")


# Mỗi chốt của cổng có ít nhất một câu cố ý sai: có thật, không cắt mất nghĩa, không phải ví dụ, khớp ngưỡng.
@pytest.mark.parametrize(("quote", "changes", "reason"), [
    ("Doanh thu tối thiểu là 5.000.000.000 VND", {}, "Không thấy câu trích"),
    ("chuyển nhượng hợp đồng cho bên khác", {}, '"không được"'),
    ("được chuyển nhượng hợp đồng cho bên khác", {}, '"không"'),
    ("nộp bảo đảm thực hiện hợp đồng", {}, '"không phải"'),
    ("lưu hành tại Việt Nam", {}, '"chưa được phép"'),
    ("bảo hành 36 tháng kể từ ngày nghiệm thu", {}, "ví dụ"),
    ("Doanh thu tối thiểu là 1.900.000.000 VND", {"value": 2_000_000_000}, "không có trong câu trích"),
    ("Doanh thu tối thiểu là 1.900.000.000 VND", {"op": "<="}, "ngược"),
])
def test_every_gate_rejects_a_deliberately_wrong_answer(quote: str, changes: dict, reason: str) -> None:
    result = check(criterion(page=7, quote=quote, **changes), Evidence([GUARD_PAGE]))
    assert result.check == "can_nguoi_xem"
    assert reason in result.problem


@pytest.mark.parametrize("quote", [
    "không được chuyển nhượng hợp đồng cho bên khác", "không phải nộp bảo đảm thực hiện hợp đồng",
])
def test_quote_that_keeps_the_negation_passes(quote: str) -> None:
    assert Evidence([GUARD_PAGE]).problem(7, quote) is None


class ScriptedLlm:
    """Trả lần lượt các câu trả lời dặn trước và nhớ dữ liệu đã nhận."""

    def __init__(self, *replies: dict) -> None:
        self.replies = list(replies)
        self.seen: list[Any] = []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        self.seen.append(data)
        return output.model_validate(self.replies.pop(0))


def test_only_rejected_criteria_are_asked_again_once() -> None:
    good, wrong_page, invented = criterion(), criterion(page=50), criterion(quote="tối thiểu là 5.000.000.000 VND")
    llm = ScriptedLlm(
        {"criteria": [c.model_dump() for c in (good, wrong_page, invented)]},
        {"fixes": [{"index": 1, "criterion": good.model_dump()}]},
    )
    results = extract_section(llm, "Chương II", PAGES, EVIDENCE)
    assert [result.check for result in results] == ["ok", "ok", "can_nguoi_xem"]
    assert isinstance(llm.seen[1], RetryInput)
    assert [item.index for item in llm.seen[1].rejected] == [1, 2]
    assert "trang 38" in (results[1].first_problem or "")


def merged(*items: Criterion) -> list:
    return merge([check(item, EVIDENCE) for item in items], EVIDENCE)


def test_same_requirement_is_merged_with_every_source() -> None:
    other = criterion(name="Doanh thu", page=50, quote="tối thiểu là 1.900.000.000 (7)VND", applies_to=["lien_danh_tong"])
    [requirement] = merged(criterion(), other)
    assert [source.page for source in requirement.sources] == [38, 50]
    assert requirement.applies_to == ["doc_lap", "lien_danh_tong"]
    assert requirement.also_named == ["Doanh thu"]


def test_plain_number_joins_the_place_that_states_a_minimum() -> None:
    [requirement] = merged(criterion(op="=="), criterion(page=50, quote="tối thiểu là 1.900.000.000 (7)VND"))
    assert (requirement.op, requirement.check) == (">=", "ok")
    assert [source.page for source in requirement.sources] == [38, 50]


@pytest.mark.parametrize(("other", "status"), [
    ({"value": 50, "unit": "phan_tram"}, "ok"),
    ({"value": 2_000_000_000}, "can_nguoi_xem"),
])
def test_only_comparable_thresholds_can_conflict(other: dict, status: str) -> None:
    items = [CheckedCriterion(criterion=item, check="ok") for item in (criterion(), criterion(**other))]
    assert {item.check for item in merge(items, EVIDENCE)} == {status}


def test_repeated_sentence_lists_every_page() -> None:
    [requirement] = merged(criterion(**RESPONSE))
    assert [source.page for source in requirement.sources] == [64, 65]


def test_conflicting_passages_go_to_a_person() -> None:
    plain = {"group": "giay_to", "op": None, "value": None, "unit": None}
    permit = criterion(**plain, name="Giấy phép", metric="vendor_authorization", page=40, quote="Nộp giấy phép bán hàng")
    letter = criterion(**plain, name="Thư hỗ trợ", metric="manufacturer_support_letter", page=64,
                       quote="Có thư hỗ trợ của nhà sản xuất")
    requirements = merged(permit, letter)
    assert {item.check for item in requirements} == {"can_nguoi_xem"}
    assert {item.severity for item in requirements} == {"can_lam_ro"}


def test_summary_keeps_blocked_and_blank_lines_visible() -> None:
    requirements = merged(criterion(), criterion(**BLANK), criterion(name="Bịa", quote="tối thiểu 7 tỷ | đồng"))
    text = render("a.pdf", requirements, ["Chương V"])
    sections = {part.split("\n")[0]: part for part in text.split("## ")[1:]}
    assert "tối thiểu 1.900.000.000 đồng | Gây loại | 38 |" in sections["1. Điều kiện gây loại (1)"]
    assert "tra E-TBMT |" in sections["5. Không có trong HSMT, tra E-TBMT (1)"]
    assert "Bịa" in sections["6. Cần người xem (1)"]
    assert "tối thiểu 7 tỷ \\| đồng" in text
    assert "- Chương V" in text


def test_severity_without_a_rule_is_marked() -> None:
    text = render("a.pdf", merged(criterion(**RESPONSE)), [])
    assert "tối đa 4 giờ | Gây loại, cần xác nhận | 64, 65 |" in text


def test_example_is_still_found_after_letters_that_grow_in_lower_case() -> None:
    text = "ﬁﬁﬁ Bảo hành tối thiểu 12 tháng (Ví dụ: bảo hành 36 tháng kể từ ngày nghiệm thu)."
    problem = Evidence([Page(page=1, text=text)]).problem(1, "bảo hành 36 tháng kể từ ngày nghiệm thu")
    assert problem and "ví dụ" in problem
