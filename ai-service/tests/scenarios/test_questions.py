"""The agent lacks data and asks. The user answers well, badly, or with something that must not be sent."""

import pytest

from tests.scenarios.models import HAPPY, UNHAPPY, FakeLlm, draft_of
from tests.scenarios.office import ACCEPTED, outcome, without_facts

REVENUE = {"capabilityKind": "FINANCE", "question": "What was the revenue of the last three years?", "page": 20}
CONTRACT = {"capabilityKind": "CONTRACT", "question": "Which similar contract is finished?", "page": 22}
PRICE_REPLIES = [
    "Giá dự thầu của chúng tôi là 1.850.000.000 đồng",
    "Bên mình định bỏ thầu 1.850.000.000 đồng",
    "Công ty chào thầu 1,85 tỷ",
]


def asks(*questions: dict, **more) -> FakeLlm:
    return FakeLlm(questions=lambda _: list(questions), **{"review": lambda _: HAPPY} | more)


def start(open_office, model: FakeLlm):
    return open_office(model).start(facts=without_facts())


def test_writer_learns_which_question_was_answered(open_office) -> None:
    """The user answers '7'. Without the question nobody can tell whether that is years, people or contracts."""
    model = asks(REVENUE)
    desk = start(open_office, model)
    assert outcome(desk.reply("ANSWER", 1, "7")) == ACCEPTED
    desk.wait()
    _, last = model.data_for(desk.tender)[1]
    assert REVENUE["question"] in last.model_dump_json(by_alias=True)


def test_one_reply_answers_questions_of_both_kinds(open_office) -> None:
    """Asked for revenue and for a contract, the user gives both. The agent may not be told that one is still missing."""
    model = asks(REVENUE, CONTRACT)
    desk = start(open_office, model)
    assert len(desk.task()["questions"]) == 2
    desk.reply("ANSWER", 1, "Revenue is in the audited report. Contract A is finished.")
    desk.wait()
    _, last = model.data_for(desk.tender)[1]
    assert last.tool_results["list_missing_kinds"] == []


@pytest.mark.parametrize("useless", ["Không biết", "?", "ok"])
def test_useless_answer_ends_in_a_draft_and_not_in_another_question(open_office, useless: str) -> None:
    model = asks(REVENUE)
    desk = start(open_office, model)
    desk.reply("ANSWER", 1, useless)
    task = desk.wait()
    assert (task["status"], task["questions"], task["version"]) == ("WAITING_USER", [], 2)
    assert model.calls_for(desk.tender) == ["write", "write", "review"]
    assert outcome(desk.reply("APPROVE", 2)) == ACCEPTED


def test_number_from_the_answer_may_be_used_in_the_draft(open_office) -> None:
    desk = start(open_office, asks(REVENUE))
    desk.reply("ANSWER", 1, "Doanh thu bình quân 3.250.000.000 VND")
    task = desk.wait()
    assert "3.250.000.000" in task["draft"]
    assert task["problems"] == []


def test_section_with_open_questions_cannot_be_approved(open_office) -> None:
    desk = start(open_office, asks(REVENUE))
    for accept in ({}, {"acceptProblems": True}):
        assert outcome(desk.reply("APPROVE", 1, **accept)) == (409, "QUESTIONS_OPEN")
    assert desk.task()["questions"] == [REVENUE]


def test_second_answer_to_the_same_question_is_refused(open_office) -> None:
    model = asks(REVENUE)
    desk = start(open_office, model)
    assert outcome(desk.reply("ANSWER", 1, "First answer")) == ACCEPTED
    desk.wait()
    assert outcome(desk.reply("ANSWER", 1, "Second answer")) == (409, "DRAFT_CHANGED")
    assert outcome(desk.reply("ANSWER", 2, "Second answer")) == (409, "NO_QUESTIONS")
    assert desk.task()["draft"].count("answer") == 1


@pytest.mark.parametrize("price", PRICE_REPLIES)
@pytest.mark.parametrize("action", ["ANSWER", "RETURN"])
def test_bid_price_in_a_reply_never_reaches_the_model(open_office, price: str, action: str) -> None:
    """The price is the company's biggest secret. The user may type it by mistake, and must be able to correct that."""
    model = asks(REVENUE)
    desk = start(open_office, model)
    before = desk.task()
    assert outcome(desk.reply(action, 1, price)) == (422, "INPUT_REJECTED")
    assert desk.task() == before
    assert outcome(desk.reply(action, 1, "Audited reports are ready")) == ACCEPTED
    desk.wait()
    assert not any("1.85" in data.model_dump_json() or "1,85" in data.model_dump_json() for _, data in model.log)


@pytest.mark.parametrize("question", [
    "Giá dự thầu của công ty là bao nhiêu?",
    "Công ty dự kiến chào thầu bao nhiêu tiền?",
    "Công ty chào giá bao nhiêu cho gói này?",
    "Công ty sẽ giảm giá bao nhiêu phần trăm?",
])
def test_agent_never_asks_for_the_bid_price(open_office, question: str) -> None:
    """The user would answer with a bare amount, which no check can recognize as the price."""
    desk = start(open_office, asks({"capabilityKind": "FINANCE", "question": question, "page": None}))
    assert desk.task()["questions"] == []


def test_question_can_still_be_answered_when_the_bid_is_as_big_as_allowed(open_office) -> None:
    """A bid that was accepted at the start may not end in a question that takes no answer at all."""
    office = open_office(asks(REVENUE, write=lambda _: "A short draft"))
    fact = {"kind": "FINANCE", "name": "Report", "detail": ""}
    low, high, desk = 40_000, 60_000, None
    while high - low > 1:
        middle = (low + high) // 2
        changes = {"facts": [*without_facts(), fact | {"detail": "a " * (middle // 2) + "a" * (middle % 2)}]}
        try:
            low, desk = middle, office.start(**changes)
        except AssertionError as refused:
            assert "INPUT_TOO_LONG" in str(refused)
            high = middle
    assert desk.task()["questions"]
    assert outcome(desk.reply("ANSWER", 1, "Không có")) == ACCEPTED


def test_answer_does_not_reset_the_limit(open_office) -> None:
    """The reviewer is never happy: one asking draft, then three drafts and three reviews, then the user decides."""
    model = asks(REVENUE, review=lambda _: UNHAPPY)
    desk = start(open_office, model)
    desk.reply("ANSWER", 1, "Audited reports are ready")
    task = desk.wait()
    assert task["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == ["write"] + ["write", "review"] * 3


def test_returning_instead_of_answering_is_possible(open_office) -> None:
    """The user has no answer and wants the draft as it is, only shorter."""
    first = [REVENUE]
    model = FakeLlm(write=draft_of, questions=lambda _: [first.pop()] if first else [], review=lambda _: HAPPY)
    desk = start(open_office, model)
    assert outcome(desk.reply("RETURN", 1, "Leave the gap open")) == ACCEPTED
    task = desk.wait()
    assert (task["questions"], task["version"]) == ([], 2)
    assert "Leave the gap open" in task["draft"]
