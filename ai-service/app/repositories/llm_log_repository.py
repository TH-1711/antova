"""One row per request to a language model: how big, how long, how it ended. Never what was sent or received."""

import logging
from collections.abc import Iterator
from concurrent.futures import ThreadPoolExecutor
from contextlib import ExitStack, contextmanager

from app.core.db import Pool, open_pool
from app.llm import gateway

LOG = logging.getLogger(__name__)
# A log row is not worth a long wait for a database that is away.
WAIT_SECONDS = 2

TABLES = """
create table if not exists ai.llm_log (
    id bigint generated always as identity primary key,
    created_at timestamptz not null default now(),
    model text not null,
    input_tokens integer not null,
    output_tokens integer not null,
    seconds double precision not null,
    outcome text not null
)
"""


class PostgresLlmLog:
    """Writes on its own thread, so a slow database never holds up an answer."""

    def __init__(self, pool: Pool) -> None:
        self._pool = pool
        with pool.connection() as connection:
            connection.execute(TABLES)
        self._writer = ThreadPoolExecutor(1, thread_name_prefix="llm-log")

    def save(self, record: gateway.CallRecord) -> None:
        self._writer.submit(self._insert, record)

    def close(self) -> None:
        """Waits for the rows that are not written yet."""
        self._writer.shutdown(wait=True)

    def _insert(self, record: gateway.CallRecord) -> None:
        try:
            with self._pool.connection(timeout=WAIT_SECONDS) as connection:
                connection.execute(
                    "insert into ai.llm_log (model, input_tokens, output_tokens, seconds, outcome)"
                    " values (%s, %s, %s, %s, %s)",
                    [record.model, record.input_tokens, record.output_tokens, record.seconds, record.outcome],
                )
        except Exception as error:  # noqa: BLE001 - only the log is lost, and it says so
            LOG.warning("LLM call not logged: %s", type(error).__name__)


@contextmanager
def open_llm_log(url: str | None) -> Iterator[None]:
    """Calls go to the database while this is open. Without one, or when it fails, they stay in the plain log."""
    with ExitStack() as stack:
        if url:
            try:
                log = PostgresLlmLog(stack.enter_context(open_pool(url, 1)))
            except Exception as error:  # noqa: BLE001 - the service starts without the table
                # No message: it may hold the address of the database.
                LOG.warning("LLM calls are only in the plain log: %s", type(error).__name__)
            else:
                stack.callback(log.close)
                # Runs first on the way out, so nothing is sent to a closed writer.
                stack.callback(gateway.use_log, None)
                gateway.use_log(log)
        yield
