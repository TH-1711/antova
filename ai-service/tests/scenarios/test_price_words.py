"""The guardrail looks for the bid price by its words. It may miss none, and it may not stop honest text either.

A false alarm is expensive now: a draft with a price can never be approved, not even on purpose.
"""

import pytest

from tests.scenarios.models import HAPPY, FakeLlm, draft_of
from tests.scenarios.office import ACCEPTED, bid, outcome, without_facts

REFUSED = (422, "INPUT_REJECTED")


@pytest.mark.parametrize("price", [
    "giá dự\u200b thầu 1.850.000.000 đồng",
    "giá dự th\u00adầu 1.850.000.000 đồng",
    "giá dự thầu 1.850\u200b.000.000 đồng",
    "giá dự\u0000 thầu 1.850.000.000 đồng",
    "Giá dự thầu:\n\n1.850.000.000 đồng",
], ids=["zero width space", "soft hyphen", "zero width space in the number", "zero character", "blank line"])
def test_price_pasted_from_another_program_is_found(open_office, price: str) -> None:
    """Word and web pages put invisible characters and blank lines into copied text. The eye sees a plain price."""
    model = FakeLlm()
    desk = open_office(model).start()
    spent = len(model.log)
    assert outcome(desk.reply("RETURN", 1, price)) == REFUSED
    assert outcome(desk.office.post(bid(notes=[price]))) == REFUSED
    assert len(model.log) == spent


@pytest.mark.parametrize("fact", [
    "Năm 2023 đã tham gia dự thầu và trúng gói 5.000.000.000 đồng",
    "Đã tham gia thầu gói phần mềm 5 tỷ",
    "Đã xuất hóa đơn giá trị gia tăng 950.000.000 đồng",
])
def test_honest_company_data_does_not_stop_the_team(open_office, fact: str) -> None:
    """'Took part in a bid' and 'value added tax invoice' are in almost every company profile."""
    facts = [{"kind": "CONTRACT", "name": "Hợp đồng A", "detail": fact}]
    assert outcome(open_office(FakeLlm()).post(bid(facts=facts))) == ACCEPTED


@pytest.mark.parametrize("question", [
    "Công ty đã tham gia dự thầu gói nào tương tự?",
    "Kết quả đánh giá thầu phụ gần nhất là gì?",
    "Hợp đồng nào có hóa đơn giá trị gia tăng?",
    "Doanh thu bình quân ba năm là bao nhiêu?",
    "Hợp đồng tương tự nào có giá trị từ 900 triệu?",
])
def test_honest_question_reaches_the_user(open_office, question: str) -> None:
    """A question that is dropped leaves no trace: the agent goes on, and the bid has a gap nobody was told about."""
    asked = [{"capabilityKind": "CONTRACT", "question": question, "page": None}]
    desk = open_office(FakeLlm(questions=lambda _: asked)).start(facts=without_facts())
    assert [item["question"] for item in desk.task()["questions"]] == [question]


def test_cover_letter_with_an_old_style_tender_number_can_be_approved(open_office) -> None:
    """Older tender numbers are digits only. In 'we take part in the bid, number ...' that is no price."""
    wanted = bid("legal")
    number = f"2026{wanted['bidId'].replace('-', '').translate(str.maketrans('abcdef', '123456'))[:7]}"
    wanted["tender"]["code"] = number

    def write(data) -> str:
        return f"Chúng tôi tham gia dự thầu gói thầu số {data.context.tender.code}.\n{draft_of(data)}"

    desk = open_office(FakeLlm(write=write, review=lambda _: HAPPY)).start(**{**wanted, "agents": ["legal"]})
    assert desk.task("legal")["problems"] == []
    assert outcome(desk.reply("APPROVE", 1, agent="legal")) == ACCEPTED
