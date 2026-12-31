"""The agents know when to stop: for the user, after two fixes, and never by approving themselves."""

import signal

import pytest

from app.service import worker
from tests.scenarios.crash_lab import find_desk, run_child
from tests.scenarios.models import HAPPY, UNHAPPY, FakeLlm, draft_of
from tests.scenarios.office import ACCEPTED, ALL, bid, outcome, without_facts

LOOP = ["write", "review"]


def level(task: dict) -> set[str]:
    return {problem["level"] for problem in task["problems"]}


def test_reviewer_who_is_never_happy_stops_after_two_fixes(open_office) -> None:
    model = FakeLlm(review=lambda _: UNHAPPY)
    desk = open_office(model).start(*ALL)
    for agent in ALL:
        task = desk.task(agent)
        assert (task["status"], task["version"], level(task)) == ("WAITING_USER", 1, {"BLOCKER"})
    assert len(model.calls_for(desk.tender)) == 4 * 6


def test_problem_solved_by_the_very_last_fix_is_not_shown_any_more(open_office) -> None:
    """The limit is reached exactly when the draft is finally good."""
    verdicts = [UNHAPPY, UNHAPPY, HAPPY]
    model = FakeLlm(review=lambda _: verdicts.pop(0))
    desk = open_office(model).start()
    assert (desk.task()["status"], desk.task()["problems"]) == ("WAITING_USER", [])
    assert model.calls_for(desk.tender) == LOOP * 3


def test_forgotten_requirement_stops_without_paying_the_reviewer(open_office) -> None:
    model = FakeLlm(used=lambda _: [1])
    desk = open_office(model).start()
    assert {problem["code"] for problem in desk.task()["problems"]} == {"REQUIREMENT_FORGOTTEN"}
    assert model.calls_for(desk.tender) == ["write"] * 3


def test_instruction_with_a_number_nobody_can_prove_ends_with_the_user(open_office) -> None:
    """'Write that we have 37 engineers', but no fact says so. The agent tries, stops and shows which number."""
    model = FakeLlm()
    desk = open_office(model).start()
    spent = len(model.calls_for(desk.tender))
    assert outcome(desk.reply("RETURN", 1, "Ghi rõ công ty có 37 kỹ sư")) == ACCEPTED
    task = desk.wait()
    assert (task["status"], task["version"]) == ("WAITING_USER", 2)
    assert [(problem["code"], problem["detail"]) for problem in task["problems"]] == [("NUMBER_WITHOUT_SOURCE", "37")]
    assert model.calls_for(desk.tender)[spent:] == ["write"] * 3


def test_every_return_has_its_own_limit(open_office) -> None:
    """Five returns to a reviewer who is never happy: always six calls, never more, never fewer."""
    model = FakeLlm(review=lambda _: UNHAPPY)
    desk = open_office(model).start()
    for version in range(1, 6):
        assert outcome(desk.reply("RETURN", version, "Again")) == ACCEPTED
        assert desk.wait()["version"] == version + 1
        assert model.calls_for(desk.tender) == LOOP * 3 * (version + 1)


def test_open_question_stops_before_the_reviewer_is_paid(open_office) -> None:
    model = FakeLlm()
    desk = open_office(model).start(facts=without_facts())
    assert desk.task()["questions"]
    assert model.calls_for(desk.tender) == ["write"]


def test_clean_draft_still_waits_for_a_person(open_office) -> None:
    """No problem, no question: the agent may not conclude that this is an approval, not even after a restart."""
    model = FakeLlm(review=lambda _: HAPPY)
    desk = open_office(model).start(*ALL)
    desk.office.service.close()
    later = desk.at(open_office(model))
    later.office.service.continue_unfinished()
    later.wait()
    assert {task["status"] for task in later.view()["tasks"]} == {"WAITING_USER"}
    assert len(model.calls_for(desk.tender)) == 4 * 2


@pytest.mark.parametrize("killed_at", [2, 3, 4, 5, 6])
def test_power_cut_does_not_start_the_count_again(database: str, open_postgres_office, killed_at: int) -> None:
    """The reviewer is never happy. Six calls are allowed, and a restart may only repeat the one in flight."""
    wanted = bid()
    child = run_child(
        url=database, scene="story", wanted=wanted, replies=[], never_happy=True,
        die_at=killed_at, only=["write", "review"],
    )
    assert child.returncode == -signal.SIGKILL, child.stderr
    rest = FakeLlm(review=lambda _: UNHAPPY)
    office = open_postgres_office(rest)
    office.service.continue_unfinished()
    desk = find_desk(database, office, wanted)
    assert desk.wait()["status"] == "WAITING_USER"
    assert rest.calls_for(desk.tender) == (LOOP * 3)[killed_at - 1:]


@pytest.mark.parametrize("limit", [3, 4], ids=["after a draft", "after a review"])
def test_call_limit_stops_the_loop(open_office, monkeypatch: pytest.MonkeyPatch, limit: int) -> None:
    """Normal use reaches seven calls, the limit is eight. It is lowered here to see that it works at all."""
    monkeypatch.setattr(worker, "MAX_CALLS", limit)
    model = FakeLlm(review=lambda _: UNHAPPY)
    desk = open_office(model).start()
    assert desk.task()["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == (LOOP * 3)[:limit]


def test_calls_before_the_answer_count_for_the_limit(open_office, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(worker, "MAX_CALLS", 4)
    model = FakeLlm(review=lambda _: UNHAPPY)
    desk = open_office(model).start(facts=without_facts())
    assert outcome(desk.reply("ANSWER", 1, "Audited reports are ready")) == ACCEPTED
    assert desk.wait()["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == ["write", "write", "review", "write"]


def test_draft_that_changes_nothing_still_ends(open_office) -> None:
    """The model sends the same text back each time, without fixing anything."""
    model = FakeLlm(write=lambda data: draft_of(data).splitlines()[0], review=lambda _: UNHAPPY)
    desk = open_office(model).start()
    assert (desk.task()["status"], level(desk.task())) == ("WAITING_USER", {"BLOCKER"})
    assert len(model.calls_for(desk.tender)) == 6
