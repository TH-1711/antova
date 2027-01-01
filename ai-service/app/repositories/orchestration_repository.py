"""What the orchestrator decided for a run: its plan and its latest summary. In the ai schema next to the runs,
or in memory without a database."""

from threading import Lock
from typing import Protocol
from uuid import UUID

from psycopg.types.json import Jsonb
from pydantic import JsonValue

from app.core.db import Pool

Saved = dict[str, JsonValue]


class Decisions(Protocol):
    def save_plan(self, run_id: UUID, company_id: UUID, plan: Saved) -> None: ...

    def save_summary(self, run_id: UUID, company_id: UUID, summary: Saved) -> None:
        """The newest summary replaces the one before. The log keeps that there were earlier ones."""

    def find(self, run_id: UUID, company_id: UUID) -> tuple[Saved | None, Saved | None]:
        """Plan and summary of this run of this company. None for what was never saved."""


TABLE = """
create table if not exists ai.agent_orchestration (
    run_id uuid primary key references ai.agent_run (id) on delete cascade,
    company_id uuid not null,
    plan jsonb,
    summary jsonb,
    updated_at timestamptz not null default now()
);
"""
SAVE = (
    "insert into ai.agent_orchestration (run_id, company_id, {column}) values (%s, %s, %s)"
    " on conflict (run_id) do update set {column} = excluded.{column}, updated_at = now()"
)


class PostgresDecisions:
    """Made after PostgresRuns, because every row belongs to a run."""

    def __init__(self, pool: Pool) -> None:
        self._pool = pool
        with pool.connection() as connection:
            connection.execute(TABLE, prepare=False)

    def save_plan(self, run_id: UUID, company_id: UUID, plan: Saved) -> None:
        self._save("plan", run_id, company_id, plan)

    def save_summary(self, run_id: UUID, company_id: UUID, summary: Saved) -> None:
        self._save("summary", run_id, company_id, summary)

    def find(self, run_id: UUID, company_id: UUID) -> tuple[Saved | None, Saved | None]:
        with self._pool.connection() as connection:
            row = connection.execute(
                "select plan, summary from ai.agent_orchestration where run_id = %s and company_id = %s",
                [run_id, company_id],
            ).fetchone()
        return (row["plan"], row["summary"]) if row else (None, None)

    def _save(self, column: str, run_id: UUID, company_id: UUID, value: Saved) -> None:
        # column is one of two names written in this file, never input.
        with self._pool.connection() as connection:
            connection.execute(SAVE.format(column=column), [run_id, company_id, Jsonb(value)])


class MemoryDecisions:
    """Same behavior without a database."""

    def __init__(self) -> None:
        self._rows: dict[tuple[UUID, UUID], dict[str, Saved]] = {}
        self._lock = Lock()

    def save_plan(self, run_id: UUID, company_id: UUID, plan: Saved) -> None:
        with self._lock:
            self._rows.setdefault((run_id, company_id), {})["plan"] = plan

    def save_summary(self, run_id: UUID, company_id: UUID, summary: Saved) -> None:
        with self._lock:
            self._rows.setdefault((run_id, company_id), {})["summary"] = summary

    def find(self, run_id: UUID, company_id: UUID) -> tuple[Saved | None, Saved | None]:
        row = self._rows.get((run_id, company_id), {})
        return row.get("plan"), row.get("summary")
