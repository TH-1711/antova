"""Crashes of a whole team, several crashes in a row, and the real server started and killed from the outside."""

import os
import signal
import socket
import subprocess
import sys
from collections.abc import Iterator
from contextlib import contextmanager
from typing import Any

import httpx
import pytest

from tests.scenarios.crash_lab import ROOT, find_desk, run_child
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ALL, URL, bid, until, without_facts

if not hasattr(signal, "SIGKILL"):
    pytest.skip("Giả lập mất điện cần SIGKILL, Windows không có.", allow_module_level=True)


def test_four_agents_in_four_states_come_back_as_they_were(database: str, open_postgres_office) -> None:
    """Finance waits for the user, technical failed, people is in a paid call, legal is approved. Then the power fails."""
    wanted = bid(*ALL)
    child = run_child(url=database, scene="mixed", wanted=wanted)
    assert child.returncode == -signal.SIGKILL, child.stderr

    model = FakeLlm()
    office = open_postgres_office(model)
    desk = find_desk(database, office, wanted)
    before = {task["agent"]: task for task in desk.view()["tasks"]}
    office.service.continue_unfinished()
    desk.wait()
    after = {task["agent"]: task for task in desk.view()["tasks"]}

    status = {"finance": "WAITING_USER", "technical": "FAILED", "people": "WAITING_USER", "legal": "DONE"}
    assert {agent: task["status"] for agent, task in after.items()} == status
    for untouched in ("finance", "technical", "legal"):
        assert after[untouched] == before[untouched]
    assert {data.kind for _, data in model.data_for(desk.tender)} == {"PERSONNEL"}


def test_three_power_cuts_in_a_row_during_the_same_model_call(database: str, open_postgres_office) -> None:
    wanted = bid()
    first = run_child(url=database, scene="story", die_at=1, only=["review"], wanted=wanted, replies=[["APPROVE", ""]])
    again = [run_child(url=database, scene="resume", die_at=1, only=["write", "review"], wanted=wanted) for _ in range(2)]
    assert [child.returncode for child in (first, *again)] == [-signal.SIGKILL] * 3

    model = FakeLlm()
    office = open_postgres_office(model)
    office.service.continue_unfinished()
    desk = find_desk(database, office, wanted)
    task = desk.wait()
    assert (task["status"], task["version"], task["problems"]) == ("WAITING_USER", 1, [])
    assert model.calls_for(desk.tender) == ["review", "write", "review"], "the first draft is not paid for again"


@contextmanager
def server(database: str) -> Iterator[tuple[subprocess.Popen, httpx.Client]]:
    """The whole service as it is deployed, in mock mode."""
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
    env = os.environ | {"ANTOVA_AI_DATABASE_URL": database, "ANTOVA_AI_MODE": "mock"}
    process = subprocess.Popen(
        [sys.executable, "-m", "uvicorn", "app.main:app", "--port", str(port), "--log-level", "warning"],
        cwd=ROOT, env=env,
    )

    def healthy() -> bool:
        try:
            return client.get("/health").is_success
        except httpx.TransportError:
            return False

    with httpx.Client(base_url=f"http://127.0.0.1:{port}") as client:
        try:
            until(healthy, "the server did not start", 20)
            yield process, client
        finally:
            process.kill()
            process.wait(10)


@pytest.mark.parametrize("stop", [signal.SIGKILL, signal.SIGTERM], ids=["power cut", "normal stop"])
def test_real_server_keeps_the_run_and_its_question(database: str, stop: signal.Signals) -> None:
    """The bidder closes the laptop on an open question, the server restarts at night, the answer comes next day."""
    wanted = bid("finance", facts=without_facts())
    query = {"companyId": wanted["companyId"]}

    def read(client: httpx.Client) -> dict[str, Any]:
        return client.get(f"{URL}/{run_id}", params=query).json()

    with server(database) as (process, client):
        run_id = client.post(URL, json=wanted).json()["id"]
        evening = until(lambda: (run := read(client))["busy"] is False and run, "still busy")
        process.send_signal(stop)
        process.wait(10)
    assert evening["tasks"][0]["questions"]

    with server(database) as (_, client):
        assert read(client) == evening
        answer = {"action": "ANSWER", "version": 1, "text": "Audited reports are ready"}
        assert client.post(f"{URL}/{run_id}/tasks/finance/replies", params=query, json=answer).status_code == 202
        after = until(lambda: (run := read(client))["busy"] is False and run, "still busy")
    assert (after["tasks"][0]["version"], after["tasks"][0]["questions"]) == (2, [])
