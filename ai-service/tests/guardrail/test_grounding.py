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
