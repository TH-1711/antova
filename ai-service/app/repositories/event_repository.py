"""Where the log of each run is kept. In the ai schema next to the runs, or in memory without a database."""

from collections.abc import Mapping
from dataclasses import dataclass
from datetime import UTC, datetime
from itertools import count
from threading import Lock
from typing import Protocol
from uuid import UUID

from psycopg.types.json import Jsonb
from pydantic import JsonValue

from app.core.db import Pool
from app.model.event import EventKind

Data = Mapping[str, JsonValue]


@dataclass(frozen=True)
class EventRow:
    seq: int
    at: datetime
    actor: str
    kind: EventKind
    data: dict[str, JsonValue]


class EventLog(Protocol):
    def add(self, run_id: UUID, company_id: UUID, actor: str, kind: EventKind, data: Data) -> None: ...

    def list(self, run_id: UUID, company_id: UUID, after: int, limit: int) -> list[EventRow]:
        """Lines of this run of this company with seq above after, oldest first."""


# seq comes from the database: four agents write at once, and a counter in code would hand out the same number.
TABLE = """
create table if not exists ai.agent_event (
    seq bigint generated always as identity primary key,
    run_id uuid not null references ai.agent_run (id) on delete cascade,
    company_id uuid not null,
    at timestamptz not null default now(),
    actor text not null,
    kind text not null,
    data jsonb not null
);
create index if not exists agent_event_by_run on ai.agent_event (run_id, seq);
"""


class PostgresEvents:
    """Made after PostgresRuns, because every line belongs to a run."""

    def __init__(self, pool: Pool) -> None:
        self._pool = pool
        with pool.connection() as connection:
            connection.execute(TABLE, prepare=False)  # several statements at once

    def add(self, run_id: UUID, company_id: UUID, actor: str, kind: EventKind, data: Data) -> None:
        with self._pool.connection() as connection:
            connection.execute(
                "insert into ai.agent_event (run_id, company_id, actor, kind, data) values (%s, %s, %s, %s, %s)",
                [run_id, company_id, actor, kind, Jsonb(dict(data))],
            )

    def list(self, run_id: UUID, company_id: UUID, after: int, limit: int) -> list[EventRow]:
        with self._pool.connection() as connection:
            rows = connection.execute(
                "select seq, at, actor, kind, data from ai.agent_event"
                " where run_id = %s and company_id = %s and seq > %s order by seq limit %s",
                [run_id, company_id, after, limit],
            ).fetchall()
        return [EventRow(row["seq"], row["at"], row["actor"], EventKind(row["kind"]), row["data"]) for row in rows]


class MemoryEvents:
    """Same behavior without a database. Everything is lost when the process stops."""

    def __init__(self) -> None:
        self._rows: list[tuple[UUID, UUID, EventRow]] = []
        self._seq = count(1)
        self._lock = Lock()

    def add(self, run_id: UUID, company_id: UUID, actor: str, kind: EventKind, data: Data) -> None:
        with self._lock:
            row = EventRow(next(self._seq), datetime.now(UTC), actor, kind, dict(data))
            self._rows.append((run_id, company_id, row))

    def list(self, run_id: UUID, company_id: UUID, after: int, limit: int) -> list[EventRow]:
        with self._lock:
            mine = [row for run, company, row in self._rows if (run, company) == (run_id, company_id) and row.seq > after]
        return mine[:limit]
