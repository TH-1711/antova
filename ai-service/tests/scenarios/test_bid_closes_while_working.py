"""The time runs out while an agent is writing, with and without a power cut."""

import signal
from threading import Event
from typing import Any

import pytest

from tests.agents.helpers import closing
from tests.scenarios.crash_lab import find_desk, run_child
from tests.scenarios.models import FakeLlm, HeldCall
from tests.scenarios.office import ACCEPTED, ALL, SECTIONS, Desk, bid, outcome, until, until_closed, without_facts

BID_CLOSED = (409, "BID_CLOSED")
FAILED = ("FAILED", "BID_CLOSED")
LOOP = ["write", "review"]
FINANCE = SECTIONS["finance"]


def ended(task: dict[str, Any]) -> tuple[str, str | None]:
    return task["status"], task["error"]


def close_during_call(open_office, model: FakeLlm, held: HeldCall) -> Desk:
    closes = closing(seconds=1)
    desk = open_office(model).begin(closingAt=closes)
    assert held.reached.wait(5)
    until_closed(closes)
    held.release.set()
    return desk


def test_bid_that_closes_stops_only_its_own_agent(open_office) -> None:
    held = HeldCall(FINANCE)
    model = FakeLlm(before=held)
    desk = close_during_call(open_office, model, held)
    task = desk.wait()
    assert ended(task) == FAILED
    assert "đã đóng" in task["errorText"]
    assert model.calls_for(desk.tender) == ["write"]
    other = desk.office.start()
    assert ended(other.task()) == ("WAITING_USER", None)
    assert outcome(other.reply("APPROVE")) == ACCEPTED


@pytest.mark.parametrize("call", [1, 2, 3])
def test_extended_bid_goes_on_without_paying_twice(open_office, call: int) -> None:
    """The bid closes during the n-th call. That call may finish, and its result is not thrown away."""
    held = HeldCall(FINANCE, call)
    model = FakeLlm(before=held)
    desk = close_during_call(open_office, model, held)
    stopped = desk.wait()
    assert ended(stopped) == FAILED
    assert outcome(desk.reply("RETRY")) == BID_CLOSED
    assert (desk.task(), len(model.calls_for(desk.tender))) == (stopped, call)

    assert outcome(desk.reply("RETRY", closingAt=closing())) == ACCEPTED
    task = desk.wait()
    assert (ended(task), task["version"]) == (("WAITING_USER", None), 1)
    assert model.calls_for(desk.tender) == LOOP * 2


def test_bid_that_closes_during_the_last_call_keeps_the_draft(open_office) -> None:
    """Nothing is left to pay for. The draft can be read, and nobody can approve it."""
    held = HeldCall(FINANCE, number=4)
    model = FakeLlm(before=held)
    desk = close_during_call(open_office, model, held)
    before = desk.wait()
    assert before["draft"]
    assert outcome(desk.reply("APPROVE")) == BID_CLOSED
    assert (desk.task(), model.calls_for(desk.tender)) == (before, LOOP * 2)


def test_agent_that_was_waiting_in_line_costs_nothing(open_office) -> None:
    """Two other teams keep every worker busy until this bid has closed."""
    release = Event()
    model = FakeLlm(before=lambda *_: release.wait(10))
    office = open_office(model)
    others = [office.begin(*ALL) for _ in range(2)]
    until(lambda: len(model.log) == 8, "the workers are not busy")
    closes = closing(seconds=1)
    desk = office.begin(closingAt=closes)
    until_closed(closes)
    release.set()
    assert ended(desk.wait()) == FAILED
    assert model.calls_for(desk.tender) == []
    for other in others:
        assert ended(other.wait()) == ("WAITING_USER", None)


def test_answer_given_in_time_is_kept_for_the_extension(open_office) -> None:
    held = HeldCall(FINANCE, number=2)
    desk, closes = open_office(FakeLlm(before=held)).start(facts=without_facts()), closing(seconds=1)
    assert outcome(desk.reply("ANSWER", text="Audited reports are ready", closingAt=closes)) == ACCEPTED
    assert held.reached.wait(5)
    until_closed(closes)
    held.release.set()
    assert ended(desk.wait()) == FAILED
    assert outcome(desk.reply("RETRY", desk.task()["version"], closingAt=closing())) == ACCEPTED
    task = desk.wait()
    assert (task["status"], task["version"], task["questions"]) == ("WAITING_USER", 2, [])
    facts = task["draft"].split("Revised.")[0]
    assert facts.count("Audited reports are ready") == 1


def killed_in(scene: str, database: str, open_postgres_office) -> tuple[FakeLlm, Desk, list[str]]:
    """What a restarted service makes of a process that was killed in this scene."""
    wanted, model = bid(), FakeLlm()
    child = run_child("closing_child", url=database, scene=scene, wanted=wanted)
    assert child.returncode == -signal.SIGKILL, child.stderr
    office = open_postgres_office(model)
    office.service.continue_unfinished()
    desk = find_desk(database, office, wanted)
    desk.wait()
    return model, desk, child.stdout.splitlines()


def test_unfinished_draft_fails_after_the_restart_without_a_call(database: str, open_postgres_office) -> None:
    model, desk, _ = killed_in("review", database, open_postgres_office)
    assert ended(desk.task()) == FAILED
    assert model.calls_for(desk.tender) == []
    assert outcome(desk.reply("RETRY", closingAt=closing())) == ACCEPTED
    assert ended(desk.wait()) == ("WAITING_USER", None)
    assert model.calls_for(desk.tender) == ["review", *LOOP], "the first draft is not paid for again"


def test_approval_given_in_time_counts_after_the_restart(database: str, open_postgres_office) -> None:
    model, desk, said = killed_in("approve", database, open_postgres_office)
    assert said == ["approved 202 None"]
    assert ended(desk.task()) == ("DONE", None)
    assert model.calls_for(desk.tender) == []
    assert outcome(desk.reply("RETURN", text="Shorter")) == BID_CLOSED, "the bid really was closed"


def test_extension_survives_a_power_cut(database: str, open_postgres_office) -> None:
    model, desk, said = killed_in("extend", database, open_postgres_office)
    assert said == ["closed 409 BID_CLOSED", "extended 202 None"]
    assert (ended(desk.task()), desk.task()["version"]) == (("WAITING_USER", None), 2)
    assert model.calls_for(desk.tender) == LOOP, "the reviewer is happy with a rewrite at once"
