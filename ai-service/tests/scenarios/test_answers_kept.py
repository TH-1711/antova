"""What the user answered stays with the section: through a failure, a return, and the reviewer."""

from collections.abc import Callable
from typing import Any

from app.errors import ModelTimeout
from tests.scenarios.models import HAPPY, REVISED, FakeLlm, draft_of
from tests.scenarios.office import ACCEPTED, outcome, without_facts

QUESTION = "How many of the 25 engineers have a certificate?"
ANSWER = "Seven, see the list"
ASKED = {"capabilityKind": "FINANCE", "question": QUESTION, "page": None}


def asks_once(write: Callable[[Any], str] = draft_of) -> FakeLlm:
    questions = [ASKED]
    return FakeLlm(write=write, questions=lambda _: [questions.pop()] if questions else [], review=lambda _: HAPPY)


def fail_at(model: FakeLlm, number: int) -> None:
    """The n-th call from now on is too slow."""
    target = len(model.log) + number

    def before(*_: object) -> None:
        if len(model.log) == target:
            raise ModelTimeout("slow")

    model.before = before


def test_answer_survives_a_failure_and_a_retry(open_office) -> None:
    model = asks_once()
    desk = open_office(model).start(facts=without_facts())
    fail_at(model, 1)
    assert outcome(desk.reply("ANSWER", 1, ANSWER)) == ACCEPTED
    failed = desk.wait()
    assert (failed["status"], failed["version"], failed["questions"]) == ("FAILED", 2, [])
    assert outcome(desk.reply("RETRY", 2)) == ACCEPTED
    task = desk.wait()
    assert (task["status"], task["version"], task["questions"]) == ("WAITING_USER", 2, [])
    assert task["draft"].count(ANSWER) == 1


def test_question_can_come_after_a_retry(open_office) -> None:
    """The very first call failed, so the agent never had the chance to ask."""
    model = asks_once()
    fail_at(model, 1)
    desk = open_office(model).start(facts=without_facts())
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
    task = desk.wait()
    assert (task["status"], [item["question"] for item in task["questions"]]) == ("WAITING_USER", [QUESTION])
    assert outcome(desk.reply("ANSWER", 1, ANSWER)) == ACCEPTED
    assert ANSWER in desk.wait()["draft"]


def test_question_and_answer_are_still_known_two_versions_later(open_office) -> None:
    model = asks_once()
    desk = open_office(model).start(facts=without_facts())
    desk.reply("ANSWER", 1, ANSWER)
    desk.wait()
    for version in (2, 3):
        assert outcome(desk.reply("RETURN", version, "Shorter")) == ACCEPTED
        assert ANSWER in desk.wait()["draft"]
    last = [data for kind, data in model.data_for(desk.tender) if kind == "write"][-1]
    sent = last.model_dump_json(by_alias=True)
    assert (sent.count(QUESTION), ANSWER in sent) == (1, True)


def test_number_that_only_the_question_contains_is_no_proof(open_office) -> None:
    """The agent made up '25 engineers' in its question. The user's 'seven' does not confirm it."""

    def write(data: Any) -> str:
        return f"{draft_of(data)}\nThe company has 25 engineers." if data.answers else draft_of(data)

    desk = open_office(asks_once(write)).start(facts=without_facts())
    desk.reply("ANSWER", 1, ANSWER)
    problems = desk.wait()["problems"]
    assert [(problem["code"], problem["detail"]) for problem in problems] == [("NUMBER_WITHOUT_SOURCE", "25")]


def test_reviewer_also_learns_which_question_was_answered(open_office) -> None:
    """The writer turns 'yes' into a sentence. A reviewer who sees only 'yes' takes that sentence for an invention."""
    model = asks_once()
    desk = open_office(model).start(facts=without_facts())
    desk.reply("ANSWER", 1, "Yes")
    desk.wait()
    reviewed = [data for kind, data in model.data_for(desk.tender) if kind == "review"]
    assert QUESTION in reviewed[-1].model_dump_json(by_alias=True)


def test_nothing_unfinished_is_shown_while_the_agent_works(open_office) -> None:
    """Problems and questions of the old draft would make the user act on something that is being replaced."""
    seen: list[dict[str, Any]] = []
    model = FakeLlm()
    desk = open_office(model).start()
    model.before = lambda *_: seen.append(desk.task())
    desk.reply("RETURN", 1, "Shorter")
    assert REVISED in desk.wait()["draft"]
    assert len(seen) == 2
    for task in seen:
        assert (task["status"], task["version"], task["draft"]) == ("RUNNING", 2, None)
        assert task["problems"] == task["questions"] == task["citations"] == []
