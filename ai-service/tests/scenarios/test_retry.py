"""An agent failed, for example because the model was too slow. The user presses 'try again'."""

from concurrent.futures import ThreadPoolExecutor
from threading import Barrier, Event

import pytest

from app.errors import ModelTimeout
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, ALL, SECTIONS, Desk, outcome

WRONG_STATE = (409, "WRONG_STATE")
LOOP = ["write", "review"]


def fails_at(*numbers: int, section: str = "CAPABILITY") -> FakeLlm:
    """The n-th model call for the section is too slow."""
    seen: list[str] = []

    def before(kind: str, data) -> None:
        if data.kind == section:
            seen.append(kind)
            if len(seen) in numbers:
                raise ModelTimeout("slow")

    return FakeLlm(before=before)


@pytest.mark.parametrize("failed_call", [1, 2, 3, 4])
def test_retry_goes_on_from_the_failed_step(open_office, failed_call: int) -> None:
    """Finished steps were paid for, so they are not done again."""
    model = fails_at(failed_call)
    desk = open_office(model).start()
    failed = desk.task()
    assert (failed["status"], failed["error"]) == ("FAILED", "MODEL_TIMEOUT")
    assert outcome(desk.reply("RETRY", failed["version"])) == ACCEPTED
    task = desk.wait()
    assert (task["status"], task["version"], task["error"], task["problems"]) == ("WAITING_USER", 1, None, [])
    calls = model.calls_for(desk.tender)
    assert calls[:failed_call - 1] + calls[failed_call:] == LOOP * 2


def test_retry_after_a_returned_draft_uses_the_version_on_the_screen(open_office) -> None:
    """The rewrite failed. The screen shows version 2, and the note must not be lost."""
    desk = open_office(fails_at(5)).start()
    desk.reply("RETURN", 1, "Put contract A first")
    failed = desk.wait()
    assert (failed["status"], failed["version"]) == ("FAILED", 2)
    assert outcome(desk.reply("RETRY", failed["version"])) == ACCEPTED
    task = desk.wait()
    assert (task["status"], task["version"]) == ("WAITING_USER", 2)
    assert "Put contract A first" in task["draft"]


def test_retry_leaves_the_other_agents_alone(open_office) -> None:
    model = fails_at(1, section=SECTIONS["people"])
    desk = open_office(model).start(*ALL)
    before = {agent: desk.task(agent) for agent in ALL if agent != "people"}
    spent = {agent: len(model.calls_for(desk.tender, SECTIONS[agent])) for agent in before}
    assert outcome(desk.reply("RETRY", 1, agent="people")) == ACCEPTED
    assert desk.wait("people")["status"] == "WAITING_USER"
    assert {agent: desk.task(agent) for agent in before} == before
    assert {agent: len(model.calls_for(desk.tender, SECTIONS[agent])) for agent in before} == spent


def test_double_click_on_retry_runs_once(open_office) -> None:
    model = fails_at(2)
    desk, together = open_office(model).start(), Barrier(6)

    def click(_: int) -> tuple:
        together.wait(5)
        return outcome(desk.reply("RETRY", 1))

    with ThreadPoolExecutor(6) as pool:
        results = list(pool.map(click, range(6)))
    assert desk.wait()["status"] == "WAITING_USER"
    assert sorted(results) == [ACCEPTED, *[WRONG_STATE] * 5]
    assert model.calls_for(desk.tender) == [*LOOP, "review", *LOOP]


@pytest.mark.parametrize("approved", [False, True], ids=["waiting", "done"])
def test_retry_is_only_for_failed_tasks(open_office, approved: bool) -> None:
    model = FakeLlm()
    desk = open_office(model).start()
    if approved:
        desk.reply("APPROVE", 1)
    before, spent = desk.wait(), len(model.log)
    assert outcome(desk.reply("RETRY", 1)) == WRONG_STATE
    assert (desk.wait(), len(model.log)) == (before, spent)


@pytest.mark.parametrize("action", ["APPROVE", "RETURN", "ANSWER"])
def test_failed_task_takes_no_other_reply(open_office, action: str) -> None:
    desk = open_office(fails_at(2)).start()
    before = desk.task()
    assert outcome(desk.reply(action, 1, "Some words")) == WRONG_STATE
    assert desk.task() == before


def test_retry_does_not_open_a_new_budget(open_office) -> None:
    """The reviewer is never happy and one call fails. Six useful calls are allowed, with or without the failure."""
    model = fails_at(4)
    model.never_happy()
    desk = open_office(model).start()
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
    assert desk.wait()["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == [*LOOP, *LOOP, "review", *LOOP]


def test_run_marked_by_a_mode_change_can_go_on_in_its_own_mode(open_office) -> None:
    """Somebody started the service in the wrong mode for five minutes. That may not cost the bidder the draft."""
    writing, release = Event(), Event()

    def hold(*_) -> None:
        writing.set()
        release.wait(5)

    desk = open_office(FakeLlm(before=hold)).begin()
    assert writing.wait(5)
    desk.office.service._stopping.set()
    release.set()
    desk.office.service.close()
    wrong = desk.at(open_office(FakeLlm(), "API"))
    wrong.office.service.continue_unfinished()
    assert (wrong.wait()["status"], wrong.task()["error"]) == ("FAILED", "MODE_CHANGED")
    right = desk.at(open_office(FakeLlm()))
    assert outcome(right.reply("RETRY", 1)) == ACCEPTED
    assert right.wait()["status"] == "WAITING_USER"


def test_old_screen_cannot_retry(open_office) -> None:
    """The rewrite failed as version 2, but this colleague still looks at version 1."""
    desk = open_office(fails_at(5)).start()
    desk.reply("RETURN", 1, "Shorter")
    before = desk.wait()
    assert outcome(desk.reply("RETRY", 1)) == (409, "DRAFT_CHANGED")
    assert desk.task() == before


def test_retry_may_fail_again_and_be_tried_again(open_office) -> None:
    desk = open_office(fails_at(2, 3)).start()
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
    assert desk.wait()["status"] == "FAILED"
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
    assert desk.wait()["status"] == "WAITING_USER"


def test_failed_task_waits_for_the_user_after_a_restart(open_office) -> None:
    """A restart does not try again by itself, because that costs money nobody agreed to."""
    desk = open_office(fails_at(2)).start()
    desk.office.service.close()
    model = FakeLlm()
    later = desk.at(open_office(model))
    later.office.service.continue_unfinished()
    assert later.wait()["status"] == "FAILED"
    assert model.calls_for(desk.tender) == []
    assert outcome(later.reply("RETRY", 1)) == ACCEPTED
    assert later.wait()["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == ["review", *LOOP]


def test_retry_in_another_ai_mode_is_refused(open_office) -> None:
    """Sample text and real text may not end up in one draft."""
    desk = open_office(fails_at(2)).start()
    assert outcome(desk.at(open_office(FakeLlm(), "API")).reply("RETRY", 1)) == (409, "MODE_CHANGED")
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED


def test_retry_waits_for_a_newer_run_of_the_same_section(open_office) -> None:
    """The user gave up on the failed run and started a new one. Two agents may not write one section at once."""
    release, attempts = Event(), []

    def before(*_) -> None:
        attempts.append(1)
        if len(attempts) == 1:
            raise ModelTimeout("slow")
        release.wait(5)

    office = open_office(FakeLlm(before=before))
    desk = office.start()
    newer = Desk(office, desk.wanted, office.post(desk.wanted).json()["id"])
    try:
        assert outcome(desk.reply("RETRY", 1)) == (409, "ALREADY_RUNNING")
        assert desk.task()["status"] == "FAILED"
    finally:
        release.set()
    newer.wait()
    assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
