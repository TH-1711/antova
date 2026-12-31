"""The process is killed with SIGKILL in the middle of a step, then a new one goes on. Postgres only."""

import signal
import subprocess
import sys
from pathlib import Path

import pytest
from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.agents.helpers import RecordingLlm, request, wait_idle

ROOT = Path(__file__).resolve().parents[2]


@pytest.mark.parametrize(("killed_at", "left", "version"), [
    (1, ["write", "review", "write", "review"], 1),
    (3, ["write", "review"], 1),
    (5, ["write", "review"], 2),  # after the user's RETURN was accepted
])
def test_killed_process_goes_on_from_the_last_saved_step(database: str, killed_at: int, left: list, version: int) -> None:
    wanted = request()
    child = subprocess.run(
        [sys.executable, "-m", "tests.agents.killed_service", database, str(killed_at),
         wanted.model_dump_json(by_alias=True)],
        cwd=ROOT, capture_output=True, text=True, timeout=60, check=False,
    )
    assert child.returncode == -signal.SIGKILL, child.stderr

    model = RecordingLlm()
    with open_pool(database, 12) as pool:
        runs = PostgresRuns(pool)
        run_id, = (task.run_id for task in runs.find_running() if task.company_id == wanted.company_id)
        service = RunService("MOCK", {"fast": model, "smart": model}, runs, PostgresSaver(pool))
        try:
            service.continue_unfinished()
            task = wait_idle(service, run_id, wanted.company_id).tasks[0]
        finally:
            service.close()
    assert (task.status, task.version) == ("WAITING_USER", version)
    assert model.calls_for(wanted) == left
    if version == 2:
        assert "Shorter" in task.draft


def test_langgraph_tables_are_in_the_ai_schema(database: str) -> None:
    with open_pool(database, 2) as pool:
        PostgresSaver(pool).setup()
        PostgresRuns(pool)
        with pool.connection() as connection:
            rows = connection.execute(
                "select table_schema as place, table_name as name from information_schema.tables"
                " where table_name like 'checkpoint%' or table_name like 'agent_%'",
            ).fetchall()
    assert {row["place"] for row in rows} == {"ai"}
    assert {"checkpoints", "agent_run", "agent_task"} <= {row["name"] for row in rows}
