"""Postgres connections. Everything this service writes lives in the ai schema."""

from collections.abc import Iterator
from contextlib import contextmanager

from psycopg import Connection
from psycopg.rows import DictRow, dict_row
from psycopg_pool import ConnectionPool

SCHEMA = "ai"
CONNECT_SECONDS = 10
# A connection that died during an outage is replaced before anyone gets it.
CHECKED = {"check": ConnectionPool.check_connection}

Pool = ConnectionPool[Connection[DictRow]]


@contextmanager
def open_pool(url: str, max_size: int, timeout: float | None = None) -> Iterator[Pool]:
    """search_path sends the LangGraph tables, which carry no schema name, into the ai schema.

    timeout is how long a caller waits for a connection, CONNECT_SECONDS when left out.
    """
    wait = CONNECT_SECONDS if timeout is None else timeout
    options = {
        "autocommit": True, "prepare_threshold": 0, "row_factory": dict_row, "options": f"-c search_path={SCHEMA}",
    }
    with ConnectionPool(url, min_size=1, max_size=max_size, timeout=wait, kwargs=options, **CHECKED) as pool:
        with pool.connection() as connection:
            _require_schema(connection)
        yield pool


def _require_schema(connection: Connection[DictRow]) -> None:
    """Not created here: the backend migration creates it and would fail if it already existed."""
    if connection.execute("select 1 from pg_namespace where nspname = %s", [SCHEMA]).fetchone() is None:
        raise RuntimeError(f"Schema {SCHEMA} does not exist. Start the backend once so its migration creates it.")
