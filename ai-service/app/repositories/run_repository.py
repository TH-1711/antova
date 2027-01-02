"""Which runs exist and what state each task is in. Drafts live in the LangGraph checkpoints, not here."""

from collections.abc import Sequence
from dataclasses import dataclass, replace
from datetime import datetime
from threading import Lock
from typing import Protocol
from uuid import UUID

from psycopg.errors import UniqueViolation

from app.core.db import Pool
from app.model.run import FailureCode, TaskStatus
from app.shared import Mode


@dataclass(frozen=True)
class RunRow:
    id: UUID
    company_id: UUID
    bid_id: UUID
    mode: Mode
    closing_at: datetime


@dataclass(frozen=True)
class TaskRow:
    run_id: UUID
    company_id: UUID
    agent: str
    mode: Mode
    status: TaskStatus = TaskStatus.RUNNING
    version: int = 1
    error: FailureCode | None = None


class AlreadyRunning(Exception):
    """The same agent is still working on the same bid."""


class RunRepository(Protocol):
    def save_run(self, run: RunRow, agents: Sequence[str]) -> None:
        """Save a run with every task RUNNING, or raise AlreadyRunning and save nothing."""

    def find_run(self, run_id: UUID, company_id: UUID) -> RunRow | None: ...

    def is_taken(self, run_id: UUID) -> bool:
        """True when any company has a run with this id. Only asked before a run is saved under a chosen id."""

    def find_tasks(self, run_id: UUID, company_id: UUID) -> list[TaskRow]: ...

    def save_closing(self, run_id: UUID, company_id: UUID, closing_at: datetime) -> None: ...

    def claim_task(
        self, run_id: UUID, company_id: UUID, agent: str, version: int, seen: TaskStatus,
    ) -> bool:
        """To RUNNING in one step, if the task still has the status that was seen. Only one of two equal replies gets True."""

    def finish_task(self, task: TaskRow) -> None:
        """Save how a RUNNING task ended."""

    def find_running(self) -> list[TaskRow]:
        """For the restart only, so the one query that covers every company."""


TABLES = """
create table if not exists ai.agent_run (
    id uuid primary key,
    company_id uuid not null,
    bid_id uuid not null,
    mode text not null,
    closing_at timestamptz not null,
    created_at timestamptz not null default now()
);
create table if not exists ai.agent_task (
    run_id uuid not null references ai.agent_run (id) on delete cascade,
    company_id uuid not null,
    bid_id uuid not null,
    agent text not null,
    status text not null,
    version integer not null default 1,
    error text,
    updated_at timestamptz not null default now(),
    primary key (run_id, agent)
);
create unique index if not exists agent_task_one_running
    on ai.agent_task (company_id, bid_id, agent) where status = 'RUNNING';
"""
TASK_COLUMNS = "t.run_id, t.company_id, t.agent, r.mode, t.status, t.version, t.error"
TASKS = f"select {TASK_COLUMNS} from ai.agent_task t join ai.agent_run r on r.id = t.run_id"


class PostgresRuns:
    def __init__(self, pool: Pool) -> None:
        self._pool = pool
        with pool.connection() as connection:
            connection.execute(TABLES, prepare=False)  # several statements at once

    def save_run(self, run: RunRow, agents: Sequence[str]) -> None:
        rows = [(run.id, run.company_id, run.bid_id, agent) for agent in agents]
        try:
            with self._pool.connection() as connection, connection.transaction(), connection.cursor() as cursor:
                cursor.execute(
                    "insert into ai.agent_run (id, company_id, bid_id, mode, closing_at) values (%s, %s, %s, %s, %s)",
                    [run.id, run.company_id, run.bid_id, run.mode, run.closing_at],
                )
                cursor.executemany(
                    "insert into ai.agent_task (run_id, company_id, bid_id, agent, status)"
                    " values (%s, %s, %s, %s, 'RUNNING')",
                    rows,
                )
        except UniqueViolation as error:
            raise AlreadyRunning from error

    def find_run(self, run_id: UUID, company_id: UUID) -> RunRow | None:
        with self._pool.connection() as connection:
            row = connection.execute(
                "select id, company_id, bid_id, mode, closing_at from ai.agent_run where id = %s and company_id = %s",
                [run_id, company_id],
            ).fetchone()
        return RunRow(**row) if row else None

    def is_taken(self, run_id: UUID) -> bool:
        with self._pool.connection() as connection:
            return connection.execute("select 1 from ai.agent_run where id = %s", [run_id]).fetchone() is not None

    def find_tasks(self, run_id: UUID, company_id: UUID) -> list[TaskRow]:
        return self._tasks(f"{TASKS} where t.run_id = %s and t.company_id = %s order by t.agent", [run_id, company_id])

    def save_closing(self, run_id: UUID, company_id: UUID, closing_at: datetime) -> None:
        with self._pool.connection() as connection:
            connection.execute(
                "update ai.agent_run set closing_at = %s where id = %s and company_id = %s",
                [closing_at, run_id, company_id],
            )

    def claim_task(
        self, run_id: UUID, company_id: UUID, agent: str, version: int, seen: TaskStatus,
    ) -> bool:
        try:
            with self._pool.connection() as connection:
                done = connection.execute(
                    "update ai.agent_task set status = 'RUNNING', error = null, updated_at = now()"
                    " where run_id = %s and company_id = %s and agent = %s"
                    " and status = %s and version = %s",
                    [run_id, company_id, agent, seen, version],
                )
        except UniqueViolation as error:
            raise AlreadyRunning from error
        return done.rowcount == 1

    def finish_task(self, task: TaskRow) -> None:
        with self._pool.connection() as connection:
            connection.execute(
                "update ai.agent_task set status = %s, version = %s, error = %s, updated_at = now()"
                " where run_id = %s and company_id = %s and agent = %s and status = 'RUNNING'",
                [task.status, task.version, task.error, task.run_id, task.company_id, task.agent],
            )

    def find_running(self) -> list[TaskRow]:
        return self._tasks(f"{TASKS} where t.status = 'RUNNING' order by t.updated_at", [])

    def _tasks(self, query: str, values: list[object]) -> list[TaskRow]:
        with self._pool.connection() as connection:
            rows = connection.execute(query, values).fetchall()
        return [TaskRow(**row | {"status": TaskStatus(row["status"])}) for row in rows]


class MemoryRuns:
    """Same behavior without a database. Everything is lost when the process stops."""

    def __init__(self) -> None:
        self._runs: dict[UUID, RunRow] = {}
        self._tasks: dict[tuple[UUID, str], TaskRow] = {}
        self._lock = Lock()

    def save_run(self, run: RunRow, agents: Sequence[str]) -> None:
        with self._lock:
            for agent in agents:
                self._require_idle(run, agent)
            self._runs[run.id] = run
            for agent in agents:
                self._tasks[run.id, agent] = TaskRow(run.id, run.company_id, agent, run.mode)

    def find_run(self, run_id: UUID, company_id: UUID) -> RunRow | None:
        run = self._runs.get(run_id)
        return run if run and run.company_id == company_id else None

    def is_taken(self, run_id: UUID) -> bool:
        return run_id in self._runs

    def find_tasks(self, run_id: UUID, company_id: UUID) -> list[TaskRow]:
        with self._lock:
            tasks = [task for task in self._tasks.values() if (task.run_id, task.company_id) == (run_id, company_id)]
        return sorted(tasks, key=lambda task: task.agent)

    def save_closing(self, run_id: UUID, company_id: UUID, closing_at: datetime) -> None:
        with self._lock:
            if run := self.find_run(run_id, company_id):
                self._runs[run_id] = replace(run, closing_at=closing_at)

    def claim_task(
        self, run_id: UUID, company_id: UUID, agent: str, version: int, seen: TaskStatus,
    ) -> bool:
        with self._lock:
            task = self._tasks.get((run_id, agent))
            if task is None or task.company_id != company_id:
                return False
            if (task.status, task.version) != (seen, version):
                return False
            self._require_idle(self._runs[run_id], agent)
            self._tasks[run_id, agent] = replace(task, status=TaskStatus.RUNNING, error=None)
            return True

    def finish_task(self, task: TaskRow) -> None:
        with self._lock:
            if self._tasks[task.run_id, task.agent].status == TaskStatus.RUNNING:
                self._tasks[task.run_id, task.agent] = task

    def find_running(self) -> list[TaskRow]:
        with self._lock:
            return [task for task in self._tasks.values() if task.status == TaskStatus.RUNNING]

    def _require_idle(self, run: RunRow, agent: str) -> None:
        for task in self._tasks.values():
            other = self._runs[task.run_id]
            same = (other.company_id, other.bid_id, task.agent) == (run.company_id, run.bid_id, agent)
            if same and task.status == TaskStatus.RUNNING:
                raise AlreadyRunning
