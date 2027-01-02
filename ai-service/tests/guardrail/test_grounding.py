"""Quotes are checked the same way for short documents, TovaBot and long documents."""

import pytest

from app.etl.evidence import Evidence
from app.etl.grounding import ungrounded
from app.shared import Citation, Page

PAGE = Page(page=1, text="Thiếu giấy này không phải là lý do loại bỏ.\nBảo hành 112 tháng. Giá trị 1.900.000.000 VND.")


@pytest.mark.parametrize("quote", ["phải là lý do loại bỏ", "12 tháng", "900.000.000 VND", "Giá trị 1.900"])
def test_quote_that_was_cut_is_rejected(quote: str) -> None:
    assert ungrounded([Citation(page=1, quote=quote)], [PAGE])
    assert Evidence([PAGE]).pages_with(quote) == []


@pytest.mark.parametrize("quote", ["không phải là lý do loại bỏ", "112  tháng", "giá trị\n1.900.000.000 vnd", "tháng"])
def test_whole_words_are_still_accepted(quote: str) -> None:
    assert ungrounded([Citation(page=1, quote=quote)], [PAGE]) == []


def test_one_good_place_is_enough() -> None:
    page = Page(page=1, text="Bảo hành 112 tháng. Bảo trì 12 tháng.")
    assert ungrounded([Citation(page=1, quote="12 tháng")], [page]) == []


SECURITY = Page(page=4, text=(
    "E-CDNT 18.2 Nội dung bảo đảm dự thầu\nGiá trị bảo đảm dự thầu: 115.000.000 VND\n"
    "Thời gian có hiệu lực của bảo đảm dự thầu: ≥ 120 ngày.\n" + "Điều khoản khác của gói thầu. " * 10
    + "\nThời gian thực hiện hợp đồng: 365 ngày.\nNgày ..... tháng ..... năm 2027"
))


@pytest.mark.parametrize("quote", [
    "E-CDNT 18.2 ... Thời gian có hiệu lực của bảo đảm dự thầu: ≥ 120 ngày.",
    "E-CDNT 18.2 […] Thời gian có hiệu lực của bảo đảm dự thầu: ≥ 120 ngày.",
    "... Thời gian có hiệu lực của bảo đảm dự thầu: ≥ 120 ngày ...",
    "Ngày ..... tháng ..... năm 2027",
])
def test_quote_shortened_with_an_ellipsis_is_found(quote: str) -> None:
    assert Evidence([SECURITY]).problem(4, quote) is None
    assert Evidence([SECURITY]).pages_with(quote) == [4]


@pytest.mark.parametrize("quote", [
    # Đoạn sau không có trong trang.
    "E-CDNT 18.2 ... Thời gian có hiệu lực của bảo đảm dự thầu: ≥ 150 ngày.",
    # Sai thứ tự.
    "Thời gian có hiệu lực của bảo đảm dự thầu ... E-CDNT 18.2 Nội dung",
    # Hai đoạn ở xa nhau: tên của yêu cầu này, con số của yêu cầu khác.
    "Giá trị bảo đảm dự thầu ... hợp đồng: 365 ngày.",
    # Một đoạn quá ngắn để làm căn cứ.
    "Thời gian có hiệu lực của bảo đảm dự thầu ... ngày.",
    # Đoạn sau cắt giữa con số.
    "E-CDNT 18.2 ... 20 ngày. Điều khoản",
])
def test_quote_stitched_from_parts_that_do_not_belong_together_is_rejected(quote: str) -> None:
    assert Evidence([SECURITY]).problem(4, quote) is not None
    assert Evidence([SECURITY]).pages_with(quote) == []


def test_ellipsis_may_not_hide_a_negation() -> None:
    page = Page(page=1, text="Theo quy định của gói thầu, nhà thầu không phải nộp bảo đảm dự thầu.")
    assert "ngay trước" in (Evidence([page]).problem(1, "Theo quy định của gói thầu ... nộp bảo đảm dự thầu") or "")
