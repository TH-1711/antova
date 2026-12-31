"""Two colleagues, stale screens, and replies that do not fit."""

from concurrent.futures import ThreadPoolExecutor
from threading import Barrier, Event

import pytest

from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, ALL, SECTIONS, Desk, bid, outcome, until

WRONG_STATE = (409, "WRONG_STATE")


@pytest.mark.parametrize("round_", range(5))
def test_two_colleagues_approve_and_return_at_the_same_moment(open_office, round_: int) -> None:
    """Exactly one wins, the other is told, and the result is what the winner asked for."""
    desk, together = open_office(FakeLlm()).start(), Barrier(2)

    def send(action: str) -> tuple:
        together.wait(5)
        return outcome(desk.reply(action, 1, "Shorter"))

    with ThreadPoolExecutor(2) as pool:
        approved, returned = pool.map(send, ["APPROVE", "RETURN"])
    task = desk.wait()
    assert [approved, returned].count(ACCEPTED) == 1
    assert (task["status"], task["version"]) == (("DONE", 1) if approved == ACCEPTED else ("WAITING_USER", 2))
    assert ("Shorter" in task["draft"]) == (returned == ACCEPTED)


def test_old_screen_cannot_approve_the_new_draft(open_office) -> None:
    desk = open_office(FakeLlm()).start()
    assert outcome(desk.reply("RETURN", 1, "Shorter")) == ACCEPTED
    desk.wait()
    assert outcome(desk.reply("APPROVE", 1)) == (409, "DRAFT_CHANGED")
    assert desk.task()["status"] == "WAITING_USER"


def test_one_version_number_stands_for_one_text(open_office) -> None:
    """Colleague B opened the page while the agent was still fixing its draft, and approves 'version 1' an hour later.

    If the text under version 1 has changed since, B approves something B never read.
    """
    reviewing, release = Event(), Event()

    def hold_first_review(kind: str, _) -> None:
        if kind == "review" and not reviewing.is_set():
            reviewing.set()
            release.wait(5)

    desk = open_office(FakeLlm(before=hold_first_review)).begin()
    try:
        assert reviewing.wait(5)
        early = desk.task()
    finally:
        release.set()
    final = desk.wait()
    assert final["draft"]
    seen_by_b = early["draft"]
    assert seen_by_b in (None, final["draft"]) or early["version"] != final["version"]


def test_page_opened_during_a_colleagues_return_is_not_a_mix(storage, open_office, monkeypatch) -> None:
    """The page loads in the very moment a colleague returns the draft: new version number, old text, ready to approve."""
    release = Event()
    model = FakeLlm()
    desk = open_office(model).start()
    old = desk.task()
    model.before = lambda *_: release.wait(5) and None
    find_tasks, replies = storage[0].find_tasks, [("RETURN", 1, "Shorter")]

    def find_then_return(*args):
        rows = find_tasks(*args)
        if replies:
            assert outcome(desk.reply(*replies.pop())) == ACCEPTED
        return rows

    monkeypatch.setattr(storage[0], "find_tasks", find_then_return)
    try:
        seen = desk.task()
    finally:
        release.set()
    assert (seen["status"], seen["version"], seen["draft"]) != ("WAITING_USER", 2, old["draft"])


def test_returning_one_section_leaves_the_others_alone(open_office) -> None:
    model = FakeLlm()
    desk = open_office(model).start(*ALL)
    before = {agent: desk.task(agent) for agent in ALL}
    spent = {agent: len(model.calls_for(desk.tender, SECTIONS[agent])) for agent in ALL}
    assert outcome(desk.reply("RETURN", 1, "Shorter", agent="legal")) == ACCEPTED
    assert desk.wait("legal")["version"] == 2
    for agent in ("finance", "technical", "people"):
        assert desk.task(agent) == before[agent]
        assert len(model.calls_for(desk.tender, SECTIONS[agent])) == spent[agent]


def test_finished_section_can_be_approved_while_another_is_written(open_office) -> None:
    release = Event()
    model = FakeLlm(before=lambda _, data: data.kind == SECTIONS["people"] and release.wait(5))
    desk = open_office(model).begin("legal", "people")
    try:
        until(lambda: desk.task("legal")["status"] == "WAITING_USER", "legal is not ready")
        assert outcome(desk.reply("APPROVE", 1, agent="legal")) == ACCEPTED
        until(lambda: desk.task("legal")["status"] == "DONE", "legal is not approved")
        assert desk.task("people")["status"] == "RUNNING"
    finally:
        release.set()
    assert desk.wait("people")["status"] == "WAITING_USER"


@pytest.mark.parametrize("action", ["APPROVE", "RETURN", "ANSWER"])
def test_approved_section_is_closed(open_office, action: str) -> None:
    model = FakeLlm()
    desk = open_office(model).start()
    desk.reply("APPROVE", 1)
    done, spent = desk.wait(), len(model.log)
    assert outcome(desk.reply(action, 1, "One more thing")) == WRONG_STATE
    assert (desk.task(), len(model.log)) == (done, spent)


def test_second_return_follows_the_newest_note(open_office) -> None:
    desk = open_office(FakeLlm()).start()
    desk.reply("RETURN", 1, "Put contract A first")
    desk.wait()
    desk.reply("RETURN", 2, "Mention the audit")
    task = desk.wait()
    assert task["version"] == 3
    assert "Mention the audit" in task["draft"]


@pytest.mark.parametrize("sent", [
    {"action": "DELETE"}, {"version": 0}, {"version": -1}, {"version": "one"}, {"action": "RETURN", "text": "  \n "},
    {"action": "RETURN", "text": "a" * 2001}, {"version": 10**30},
])
def test_nonsense_is_refused_and_changes_nothing(open_office, sent: dict) -> None:
    desk = open_office(FakeLlm()).start()
    before = desk.task()
    response = desk.reply(**{"action": "APPROVE", "version": 1} | sent)
    assert response.status_code in (409, 422)
    assert desk.task() == before


def test_unknown_run_and_agent_are_not_found(open_office) -> None:
    office = open_office(FakeLlm())
    desk = office.start()
    assert outcome(desk.reply("APPROVE", 1, agent="nobody")) == (404, "AGENT_NOT_FOUND")
    assert outcome(desk.reply("APPROVE", 1, agent="people")) == (404, "AGENT_NOT_FOUND")
    stranger = Desk(office, bid(), desk.run_id)
    assert outcome(stranger.read()) == outcome(stranger.reply("APPROVE", 1)) == (404, "RUN_NOT_FOUND")
    assert Desk(office, desk.wanted, "not-an-id").read().status_code == 422
    assert desk.task()["status"] == "WAITING_USER"


def test_text_copied_from_a_broken_pdf_is_never_a_server_error(open_office) -> None:
    """Text copied out of a PDF often carries an invisible zero character, which Postgres cannot store."""
    desk = open_office(FakeLlm()).start()
    sent = desk.reply("RETURN", 1, "Use\u0000 contract A")
    assert sent.status_code in (202, 422)
    task = desk.wait()
    assert task["status"] == "WAITING_USER"
    assert sent.status_code == 422 or "Use contract A" in task["draft"]
    assert outcome(desk.reply("APPROVE", task["version"])) == ACCEPTED
