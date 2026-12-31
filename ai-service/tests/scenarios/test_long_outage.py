"""The database is away for longer than the service waits for a connection, while people and agents are at work."""

import time
from collections.abc import Callable, Iterator
from dataclasses import dataclass
from threading import Event
from typing import Any

import pytest
from langgraph.checkpoint.postgres import PostgresSaver

from app.core import db
from app.errors import ModelTimeout
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.scenarios.cable import Cable
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, Desk, Office, bid, outcome

OUTAGE_SECONDS = 4
RECOVERY_SECONDS = 25


@dataclass
class Remote:
    """A service behind a cable, with a model that waits until the cable is out."""

    cable: Cable
    office: Office
    model: FakeLlm
    writing: Event
    release: Event


@pytest.fixture
def remote(database: str, monkeypatch: pytest.MonkeyPatch) -> Iterator[Remote]:
    monkeypatch.setattr(db, "CONNECT_SECONDS", 1)  # else the outage would have to last longer than ten seconds
    cable, writing, release = Cable(database), Event(), Event()

    def before(_: str, data: Any) -> None:
        if data.context.tender.name in ("held", "slow"):
            writing.set()
            release.wait(20)
        if data.context.tender.name == "slow":
            raise ModelTimeout("slow")

    model = FakeLlm(before=before)
    with db.open_pool(cable.url, 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        service = RunService("MOCK", {"fast": model, "smart": model}, PostgresRuns(pool), saver)
        yield Remote(cable, Office(service), model, writing, release)
        release.set()
        service.close()


@pytest.fixture
def begin_named(remote: Remote) -> Callable[[str], Desk]:
    def start(name: str) -> Desk:
        wanted = bid()
        wanted["tender"]["name"] = name
        created = remote.office.post(wanted)
        assert outcome(created) == ACCEPTED
        return Desk(remote.office, wanted, created.json()["id"])

    return start


def test_everybody_can_go_on_after_a_long_outage(remote: Remote, begin_named, open_postgres_office) -> None:
    """One draft was being written, one agent was just failing, one draft waited for its reader."""
    waiting = begin_named("waiting")
    old = waiting.wait()
    held, slow = begin_named("held"), begin_named("slow")
    assert remote.writing.wait(5)
    remote.cable.pull()
    remote.release.set()
    down = time.monotonic()
    refused = waiting.reply("RETURN", 1, "Shorter")
    assert refused.status_code >= 500
    time.sleep(max(0.0, OUTAGE_SECONDS - (time.monotonic() - down)))
    remote.cable.plug()

    # Read through another service, so that reading does not repair anything by accident.
    reader = open_postgres_office(FakeLlm())
    assert slow.at(reader).wait(seconds=RECOVERY_SECONDS)["status"] == "FAILED"
    held.at(reader).wait(seconds=RECOVERY_SECONDS)
    for desk in (slow.at(reader), held.at(reader)):
        if desk.task()["status"] == "FAILED":
            assert outcome(desk.reply("RETRY", 1)) == ACCEPTED
        written = desk.wait()
        assert (written["status"], written["version"], written["problems"]) == ("WAITING_USER", 1, [])
    assert waiting.at(reader).wait() == old
    assert outcome(waiting.at(reader).reply("RETURN", 1, "Shorter")) == ACCEPTED


def test_service_can_be_stopped_during_an_outage(remote: Remote, begin_named, open_postgres_office) -> None:
    """Somebody restarts the service because 'nothing works'. It may not refuse to stop, and the work goes on later."""
    held = begin_named("held")
    assert remote.writing.wait(5)
    remote.cable.pull()
    remote.release.set()
    started = time.monotonic()
    remote.office.service.close()
    assert time.monotonic() - started < 10
    office = open_postgres_office(FakeLlm())
    office.service.continue_unfinished()
    task = held.at(office).wait()
    assert (task["status"], task["version"]) == ("WAITING_USER", 1)
