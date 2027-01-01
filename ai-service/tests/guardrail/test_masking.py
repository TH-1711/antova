"""Tax codes and bank accounts are hidden only next to a clear label, and quotes can still be checked."""

import time

import pytest

from app.etl.evidence import Evidence
from app.etl.grounding import ungrounded
from app.llm.masking import MASK, mask
from app.shared import Citation, Page


@pytest.mark.parametrize(("text", "hidden"), [
    ("MST: 1801234567", f"MST: {MASK}"),
    ("Mã số thuế của nhà thầu: 0312345678-001.", f"Mã số thuế của nhà thầu: {MASK}."),
    ("ma so thue 1801234567", f"ma so thue {MASK}"),
    ("STK 19012345678 tại ngân hàng A", f"STK {MASK} tại ngân hàng A"),
    ("Số tài khoản (VND): 0071 0012 34567, 98765432101", f"Số tài khoản (VND): {MASK}, {MASK}"),
    ("Số tài khoản\n123.456.789.012", f"Số tài khoản\n{MASK}"),
    ('{"name":"Số tài khoản","detail":"19012345678"}', f'{{"name":"Số tài khoản","detail":"{MASK}"}}'),
    (r"Liên hệ:\n0912345678", rf"Liên hệ:\n{MASK}"),
])
def test_labeled_numbers_are_hidden(text: str, hidden: str) -> None:
    assert mask(text) == hidden


@pytest.mark.parametrize("text", [
    "Mã gói thầu IB2600642489, mã số thuế xem trang 51",
    "Số tài khoản nhận tiền bảo đảm 27000000",
    "Số tài khoản để nộp 27.000.000",
    "STK nộp 27000000 đồng",
    "Doanh thu 1900000000, hợp đồng 1801234567",
    '{"name":"Số tài khoản","amount":1900000000}',
    "Nguyễn Văn A, trang 12345678",
])
def test_other_numbers_are_kept(text: str) -> None:
    assert mask(text) == text


PAGE = Page(page=2, text="Mã số thuế: 1801234567, STK 19012345678 tại ngân hàng A, giá trị 1.900.000.000 VND")


@pytest.mark.parametrize("quote", [
    "1801234567, STK 19012345678",  # raw, without the label of the first number
    "19012345678 tại ngân hàng A",
    f"{MASK} tại ngân hàng A",  # what the model sees, without the label
    f"Mã số thuế: {MASK}, STK {MASK}",
    "tại ngân hàng A",
])
def test_part_of_a_page_with_hidden_numbers_is_found(quote: str) -> None:
    assert ungrounded([Citation(page=2, quote=quote)], [PAGE]) == []
    assert Evidence([PAGE]).problem(2, quote) is None


@pytest.mark.parametrize("quote", ["1801234568, STK", f"giá trị {MASK} VND", "9012345678 tại ngân hàng A"])
def test_mask_does_not_help_a_false_quote(quote: str) -> None:
    assert ungrounded([Citation(page=2, quote=quote)], [PAGE])


def test_a_long_line_without_spaces_is_masked_quickly() -> None:
    started = time.monotonic()
    assert mask("a" * 100_000 + " thau@abc.com.vn") == "a" * 100_000 + " [đã che]"
    assert time.monotonic() - started < 2


@pytest.mark.parametrize("text", [
    "LH 0912 345 678-nam@abc.vn", "LH 0912 345 678.nam@abc.vn", "+84 912 345 678-nam@abc.vn",
    "123e4567-e89b-12d3-a456-426614174000-nam@abc.vn",
])
def test_an_email_right_after_another_hidden_or_kept_number_is_hidden(text: str) -> None:
    assert "nam@abc.vn" not in mask(text)
