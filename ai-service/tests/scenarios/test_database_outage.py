"""The database restarts for a moment while the service keeps running. Connections are really cut."""

from collections.abc import Callable, Iterator
from contextlib import ExitStack
from uuid import uuid4

import psycopg
import pytest
from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.scenarios.conftest import OpenOffice
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, Desk, Office, bid, outcome

# The pool waits longer and longer between attempts, so a healthy recovery takes a few seconds.
RECOVERY_SECONDS = 12
BUSY_AFTERNOON = 3  # connections that were in use at the same time, and are idle now

Fragile = tuple[Callable[[FakeLlm], Office], Callable[[], None]]


@pytest.fixture
def fragile(database: str) -> Iterator[Fragile]:
    """Opens a service whose connections carry a name, and cuts exactly those."""
    name = f"hunt-{uuid4().hex[:12]}"

    def cut() -> None:
        with psycopg.connect(database, autocommit=True) as admin:
            admin.execute("select pg_terminate_backend(pid) from pg_stat_activity where application_name = %s", [name])

    with open_pool(f"{database}?application_name={name}", 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        runs = PostgresRuns(pool)
        with ExitStack() as together:
            for _ in range(BUSY_AFTERNOON):
                together.enter_context(pool.connection())
        services: list[RunService] = []

        def open_one(model: FakeLlm) -> Office:
            services.append(RunService("MOCK", {"fast": model, "smart": model}, runs, saver))
            return Office(services[-1])

        yield open_one, cut
        for service in services:
            service.close()


@pytest.mark.parametrize("step", ["write", "review"])
def test_agent_does_not_hang_after_a_short_outage(fragile: Fragile, open_postgres_office: OpenOffice, step: str) -> None:
    """The draft may be redone or the task may fail. What may not happen is 'still writing' until someone restarts."""
    open_fragile, cut = fragile
    cuts = [cut]

    def outage(kind: str, _: object) -> None:
        if kind == step and cuts:
            cuts.pop()()

    wanted = bid()
    created = open_fragile(FakeLlm(before=outage)).post(wanted)
    # Read through another service, so that reading does not repair the broken connections by accident.
    desk = Desk(open_postgres_office(FakeLlm()), wanted, created.json()["id"])
    task = desk.wait(seconds=RECOVERY_SECONDS)
    if task["status"] == "FAILED":
        assert outcome(desk.reply("RETRY", task["version"])) == ACCEPTED
        task = desk.wait()
    assert (task["status"], task["version"], task["problems"]) == ("WAITING_USER", 1, [])


def test_reply_during_an_outage_can_be_sent_again(fragile: Fragile, open_postgres_office: OpenOffice) -> None:
    """The user gets an error for the reply, then presses the button again."""
    open_fragile, cut = fragile
    desk = open_fragile(FakeLlm()).start()
    cut()
    first = desk.reply("RETURN", 1, "Shorter")
    reader = desk.at(open_postgres_office(FakeLlm()))
    if first.status_code != 202:
        task = reader.wait(seconds=RECOVERY_SECONDS)
        assert (task["status"], task["version"]) == ("WAITING_USER", 1)
        assert outcome(reader.reply("RETURN", 1, "Shorter")) == ACCEPTED
    assert reader.wait(seconds=RECOVERY_SECONDS)["version"] == 2


def test_draft_can_be_read_right_after_an_outage(fragile: Fragile) -> None:
    open_fragile, cut = fragile
    desk = open_fragile(FakeLlm()).start()
    before = desk.view()
    cut()
    assert desk.view() == before
