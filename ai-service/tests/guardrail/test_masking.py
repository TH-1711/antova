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
    ("ĐT (028) 3823 4567", f"ĐT {MASK}"),
    ("ĐT 0236 3822 123, +84 24 3823 4567", f"ĐT {MASK}, {MASK}"),
    ("ĐT 02363.822.123", f"ĐT {MASK}"),
    ("CCCD 001 099 012 345", f"CCCD {MASK}"),
    ("CMND của ông A số 123456789", f"CMND của ông A số {MASK}"),
    ("Hộ chiếu số B1234567", f"Hộ chiếu số {MASK}"),
    ("Sinh ngày 12/03/1985 tại Huế", f"Sinh ngày {MASK} tại Huế"),
    ("ông A (sinh năm 1985)", f"ông A (sinh năm {MASK})"),
    ("Sinh ngày 12 tháng 3 năm 1985", f"Sinh ngày {MASK}"),
    ('{"name":"Ngày sinh","detail":"12/03/1985"}', f'{{"name":"Ngày sinh","detail":"{MASK}"}}'),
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
    "Chi phí phát sinh năm 2026, học sinh năm 2026, vệ sinh ngày 12/03/2027",
    "Ngày 02.12.2026 100 triệu",
    "CCCD còn hạn tới 12/03/2027, hộ chiếu còn hạn 6 tháng",
    "Bản sao CCCD, giá trị 900000000 đồng",
    "Máy in model B1234567",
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


@pytest.mark.parametrize("quote", [f"ĐT {MASK}, hộ chiếu {MASK}", f"sinh ngày {MASK}."])
def test_a_quote_with_a_hidden_phone_passport_or_birthday_is_found(quote: str) -> None:
    page = Page(page=2, text="Liên hệ ĐT (028) 3823 4567, hộ chiếu B1234567, sinh ngày 12/03/1985.")
    assert ungrounded([Citation(page=2, quote=quote)], [page]) == []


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
