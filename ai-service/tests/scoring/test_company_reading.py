"""What reaches the model, and which files are left out."""

import pytest

from app.service import company_reading
from app.service.company_reading import hide_bid_prices, other_tender_files, read_company
from tests.conftest import FakeLlm
from tests.scoring.helpers import GUARANTEE, days, page, words_only


def test_the_model_is_not_told_the_threshold() -> None:
    llm = FakeLlm({"readings": []})
    read_company([days(), words_only()], [page(GUARANTEE)], llm)
    measured, worded = llm.data[0]["questions"]
    assert measured == {"conditionId": "R02", "name": "Hiệu lực bảo đảm dự thầu", "unit": "ngay",
                        "requirement": None, "documents": []}
    assert worded["requirement"] == "Tiến độ cung cấp hàng hóa nộp kèm bản scan"


def test_bid_price_is_hidden_but_the_guarantee_stays() -> None:
    letter = page("Giá dự thầu: 7.450.000.000 VND.\nGiá trị bảo lãnh: 115.000.000 VND.")
    [hidden] = hide_bid_prices([letter], [])
    assert "7.450.000.000" not in hidden.text
    assert "115.000.000" in hidden.text


def test_files_of_another_tender_are_named() -> None:
    pages = [page("Bảo lãnh cho gói IB2600634363", "a.txt"), page("Cho gói ib2600642489", "b.txt"),
             page("Giấy đăng ký doanh nghiệp", "c.txt"), page("Phương án", "ky_thuat_IB2600634363.txt"), page("IB2600634363 và IB2600642489", "d.txt")]
    assert other_tender_files(pages, "IB2600642489") == ["a.txt", "ky_thuat_IB2600634363.txt"]


def test_long_files_are_sent_in_parts_and_empty_pages_are_not(monkeypatch) -> None:
    monkeypatch.setattr(company_reading, "CHARS_PER_CALL", 150)
    llm = FakeLlm({"readings": []})
    read_company([days()], [page(GUARANTEE), page(" ", number=2), page(GUARANTEE, number=3)], llm)
    assert [[p["page"] for p in call["pages"]] for call in llm.data] == [[1], [3]]


def test_no_files_means_no_call() -> None:
    llm = FakeLlm({"readings": []})
    assert read_company([days()], [], llm) == {}
    assert llm.data == []


@pytest.mark.parametrize(("content", "hidden"), [
    ("Giá dự thầu 1 900 000 000 đồng (giá dự thầu)", "Giá dự thầu [đã che] (giá dự thầu)"),
    ("Chúng tôi giảm giá 5% giá gói thầu cho chủ đầu tư", "Chúng tôi giảm giá [đã che] cho chủ đầu tư"),
])
def test_an_amount_found_by_two_patterns_is_hidden_once(content: str, hidden: str) -> None:
    assert hide_bid_prices([page(content)], [])[0].text == hidden
