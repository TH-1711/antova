"""Starting twice, starting again, and coming back days later. Nothing is written or paid for twice."""

from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from threading import Barrier, Event
from uuid import uuid4

import pytest

from app.errors import ModelError
from app.service import worker
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, ALL, Desk, bid, outcome

ALREADY_RUNNING = (409, "ALREADY_RUNNING")


def test_double_click_on_start_makes_one_run(open_office) -> None:
    release = Event()
    model = FakeLlm(before=lambda *_: release.wait(5) and None)
    office, wanted, together = open_office(model), bid(*ALL), Barrier(6)

    def click(_: int):
        together.wait(5)
        return office.post(wanted)

    try:
        with ThreadPoolExecutor(6) as pool:
            answers = list(pool.map(click, range(6)))
    finally:
        release.set()
    assert sorted(outcome(answer) for answer in answers) == [ACCEPTED, *[ALREADY_RUNNING] * 5]
    winner = next(answer for answer in answers if answer.status_code == 202)
    desk = Desk(office, wanted, winner.json()["id"])
    desk.wait()
    assert sorted(model.calls_for(desk.tender)) == ["review"] * 8 + ["write"] * 8


def test_start_that_overlaps_is_refused_as_a_whole(open_office) -> None:
    """Legal is already writing. The second request for legal and people may not start people half-way."""
    release = Event()
    model = FakeLlm(before=lambda *_: release.wait(5) and None)
    office = open_office(model)
    desk = office.begin("legal")
    try:
        assert outcome(office.post(desk.wanted | {"agents": ["people", "legal"]})) == ALREADY_RUNNING
        assert outcome(office.post(desk.wanted | {"agents": ["people"]})) == ACCEPTED
    finally:
        release.set()
    assert desk.wait("legal")["status"] == "WAITING_USER"


def test_same_agent_named_twice_works_once(open_office) -> None:
    model = FakeLlm()
    desk = open_office(model).start("finance", "finance")
    assert [task["agent"] for task in desk.view()["tasks"]] == ["finance"]
    assert model.calls_for(desk.tender) == ["write", "review"] * 2


def test_restart_costs_nothing_when_nothing_is_open(open_office) -> None:
    """Two sections wait for the user and two are approved. Three restarts in a row change nothing."""
    desk = open_office(FakeLlm()).start(*ALL)
    for agent in ("legal", "people"):
        desk.reply("APPROVE", 1, agent=agent)
    desk.wait()
    before = desk.view()
    for _ in range(3):
        desk.office.service.close()
        model = FakeLlm()
        desk = desk.at(open_office(model))
        desk.office.service.continue_unfinished()
        desk.wait()
        assert desk.view() == before
        assert model.calls_for(desk.tender) == []


def test_new_run_can_start_after_a_failure(open_office) -> None:
    failures = [ModelError("busy")]

    def before(*_) -> None:
        if failures:
            raise failures.pop()

    office = open_office(FakeLlm(before=before))
    desk = office.start()
    assert desk.task()["status"] == "FAILED"
    again = Desk(office, desk.wanted, office.post(desk.wanted).json()["id"])
    assert again.wait()["status"] == "WAITING_USER"
    assert desk.task()["status"] == "FAILED"


def test_refused_start_can_be_corrected_and_sent_again(open_office) -> None:
    """The price was typed into the wishes. Nothing is sent, nothing stays behind."""
    model = FakeLlm()
    office, wanted = open_office(model), bid(*ALL)
    assert outcome(office.post(wanted | {"notes": ["Giá dự thầu là 1.850.000.000 đồng"]})) == (422, "INPUT_REJECTED")
    assert model.calls_for(wanted["tender"]["code"]) == []
    assert outcome(office.post(wanted)) == ACCEPTED


def test_twelve_sections_at_once_all_finish_with_their_own_data(open_office) -> None:
    """Three companies start at the same moment, more work than the service does in parallel."""
    model = FakeLlm()
    office = open_office(model)

    def start(_: int) -> Desk:
        secret = f"secret{uuid4().hex}"
        facts = [{"kind": kind, "name": secret} for kind in ("DOCUMENT", "FINANCE", "PRODUCT", "PERSONNEL")]
        return office.begin(*ALL, facts=facts)

    with ThreadPoolExecutor(3) as pool:
        desks = list(pool.map(start, range(3)))
    for desk in desks:
        desk.wait()
        own = desk.wanted["facts"][0]["name"]
        others = {other.wanted["facts"][0]["name"] for other in desks} - {own}
        for agent in ALL:
            task = desk.task(agent)
            assert (task["status"], own in task["draft"]) == ("WAITING_USER", True)
        sent = "".join(data.model_dump_json() for _, data in model.data_for(desk.tender))
        assert not any(name in sent for name in others)


def test_one_lost_section_does_not_hide_the_other_three(postgres, open_postgres_office) -> None:
    """The saved work of one agent is gone, for example after restoring an older backup."""
    desk = open_postgres_office(FakeLlm()).start(*ALL)
    postgres[1].delete_thread(f"{desk.run_id}:people")
    response = desk.read()
    assert response.status_code == 200
    drafts = {task["agent"]: task["draft"] for task in response.json()["tasks"]}
    assert all(drafts[agent] for agent in ("finance", "technical", "legal"))


def test_document_that_expired_while_the_draft_waited_is_noticed(open_office, monkeypatch: pytest.MonkeyPatch) -> None:
    """The certificate was valid when the agent wrote. The user returns the draft three weeks later."""
    later = datetime.now(worker.VIETNAM) + timedelta(days=21)
    paper = {"kind": "DOCUMENT", "name": "ISO certificate", "expiresOn": str((later - timedelta(days=7)).date())}
    model = FakeLlm()
    desk = open_office(model).start("legal", facts=[paper])

    class LaterClock(datetime):
        @classmethod
        def now(cls, tz=None):
            return later

    monkeypatch.setattr(worker, "datetime", LaterClock)
    assert outcome(desk.reply("RETURN", 1, "Shorter", agent="legal")) == ACCEPTED
    desk.wait("legal")
    drafts = [data for kind, data in model.data_for(desk.tender) if kind == "write"]
    assert drafts[0].tool_results["list_expired"] == []
    assert drafts[-1].tool_results["list_expired"] == ["ISO certificate"]
