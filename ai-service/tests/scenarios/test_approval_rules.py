"""What may not be approved: a bid price never, other blocking problems only when the user says so on purpose."""

import pytest

from tests.scenarios.models import HAPPY, FakeLlm, draft_of
from tests.scenarios.office import ACCEPTED, outcome

PRICE_LINE = "Giá dự thầu của chúng tôi là 1.850.000.000 đồng."
INVENTED_LINE = "Công ty có 37 kỹ sư."
PRICE_REFUSED = (409, "BID_PRICE_IN_DRAFT")
PROBLEMS_REFUSED = (409, "PROBLEMS_NOT_ACCEPTED")


def adds(line: str, always: bool = False) -> FakeLlm:
    """Writes the line into every draft, until the user has returned one."""

    def write(data) -> str:
        returned = data.brief.previous and data.brief.previous.note
        return draft_of(data) if returned and not always else f"{draft_of(data)}\n{line}"

    return FakeLlm(write=write, review=lambda _: HAPPY)


def named(response) -> set[str]:
    """The problems the refusal tells the user about."""
    return {problem["code"] for problem in response.json()["detail"]["problems"]}


def codes(task: dict, level: str = "BLOCKER") -> set[str]:
    return {problem["code"] for problem in task["problems"] if problem["level"] == level}


@pytest.mark.parametrize("agent", ["legal", "finance"])
@pytest.mark.parametrize("accept", [{}, {"acceptProblems": True}], ids=["plain", "accepting problems"])
def test_draft_with_a_bid_price_is_never_approved(open_office, agent: str, accept: dict) -> None:
    """The price in a section would show it to everybody who opens the bid folder."""
    desk = open_office(adds(PRICE_LINE)).start(agent)
    before = desk.task(agent)
    assert "BID_PRICE_FOUND" in codes(before)
    refusal = desk.reply("APPROVE", 1, agent=agent, **accept)
    assert (outcome(refusal), named(refusal)) == (PRICE_REFUSED, {"BID_PRICE_FOUND"})
    assert "1.850" not in refusal.text
    assert desk.task(agent) == before


def test_price_wins_over_accepted_problems(open_office) -> None:
    """Two problems at once: accepting the invented number must not carry the price along."""
    desk = open_office(adds(f"{PRICE_LINE}\n{INVENTED_LINE}")).start()
    assert codes(desk.task()) == {"BID_PRICE_FOUND", "NUMBER_WITHOUT_SOURCE"}
    assert outcome(desk.reply("APPROVE", 1, acceptProblems=True)) == PRICE_REFUSED


def test_approval_works_again_once_the_price_is_gone(open_office) -> None:
    desk = open_office(adds(PRICE_LINE)).start()
    assert outcome(desk.reply("APPROVE", 1)) == PRICE_REFUSED
    assert outcome(desk.reply("RETURN", 1, "Take the price out")) == ACCEPTED
    clean = desk.wait()
    assert (clean["version"], clean["problems"]) == (2, [])
    assert outcome(desk.reply("APPROVE", 2)) == ACCEPTED
    assert desk.wait()["status"] == "DONE"


def test_price_that_stays_after_a_return_is_still_refused(open_office) -> None:
    desk = open_office(adds(PRICE_LINE, always=True)).start()
    desk.reply("RETURN", 1, "Take the price out")
    assert "BID_PRICE_FOUND" in codes(desk.wait())
    assert outcome(desk.reply("APPROVE", 2, acceptProblems=True)) == PRICE_REFUSED


def test_price_is_still_refused_after_a_restart(open_office) -> None:
    desk = open_office(adds(PRICE_LINE)).start()
    desk.office.service.close()
    assert outcome(desk.at(open_office(FakeLlm())).reply("APPROVE", 1, acceptProblems=True)) == PRICE_REFUSED


def test_blocking_problem_needs_an_explicit_yes(open_office) -> None:
    """Without it, one quick click puts an invented number into the bid."""
    model = adds(INVENTED_LINE)
    desk = open_office(model).start()
    before, spent = desk.task(), len(model.calls_for(desk.tender))
    assert outcome(desk.reply("APPROVE", 1)) == PROBLEMS_REFUSED
    assert outcome(desk.reply("APPROVE", 1, acceptProblems=False)) == PROBLEMS_REFUSED
    assert desk.task() == before
    assert outcome(desk.reply("APPROVE", 1, acceptProblems=True)) == ACCEPTED
    assert desk.wait()["status"] == "DONE"
    assert len(model.calls_for(desk.tender)) == spent


def test_reviewer_blocker_also_needs_an_explicit_yes(open_office) -> None:
    blocker = {"issues": [{"level": "BLOCKER", "text": "Contract A is not finished", "page": 22}]}
    desk = open_office(FakeLlm(review=lambda _: blocker)).start()
    assert codes(desk.task()) == {"REVIEWER_NOTE"}
    refusal = desk.reply("APPROVE", 1)
    assert (outcome(refusal), named(refusal)) == (PROBLEMS_REFUSED, {"REVIEWER_NOTE"})
    assert outcome(desk.reply("APPROVE", 1, acceptProblems=True)) == ACCEPTED


def test_yes_for_one_draft_does_not_count_for_the_next(open_office) -> None:
    """The user accepted problems while returning the draft. The new draft has problems of its own."""
    desk = open_office(adds(INVENTED_LINE, always=True)).start()
    assert outcome(desk.reply("RETURN", 1, "Shorter", acceptProblems=True)) == ACCEPTED
    assert codes(desk.wait()) == {"NUMBER_WITHOUT_SOURCE"}
    assert outcome(desk.reply("APPROVE", 1, acceptProblems=True)) == (409, "DRAFT_CHANGED")
    assert outcome(desk.reply("APPROVE", 2)) == PROBLEMS_REFUSED


def test_suggestions_do_not_stand_in_the_way(open_office) -> None:
    """A missing document is shown, but the user may approve and add it on paper."""
    hint = {"issues": [{"level": "SUGGESTION", "text": "Name the customer", "page": None}]}

    def write(data) -> str:
        return f"{draft_of(data)}\n[Cần bổ sung: báo cáo kiểm toán]"

    desk = open_office(FakeLlm(write=write, review=lambda _: hint)).start()
    assert codes(desk.task()) == set()
    assert codes(desk.task(), "SUGGESTION") == {"MISSING_FACT", "REVIEWER_NOTE"}
    assert outcome(desk.reply("APPROVE", 1)) == ACCEPTED
