"""Every test that uses `storage` runs in memory, and on Postgres when ANTOVA_TEST_DATABASE_URL is set.

    docker run -d --name antova-agents-test -p 127.0.0.1:55434:5432 -e POSTGRES_USER=antova \
        -e POSTGRES_PASSWORD=test-only -e POSTGRES_DB=antova pgvector/pgvector:pg17
    ANTOVA_TEST_DATABASE_URL=postgresql://antova:test-only@127.0.0.1:55434/antova pytest tests/agents

Tests only add rows under random ids, they never delete.
"""

import os
from collections.abc import Iterator
from typing import Any

import psycopg
import pytest
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.repositories.orchestration_repository import MemoryDecisions, PostgresDecisions
from app.repositories.run_repository import MemoryRuns, PostgresRuns
from app.service.run_service import RunService
from tests.agents.helpers import law_tools

TEST_URL = "ANTOVA_TEST_DATABASE_URL"


@pytest.fixture(scope="session")
def database() -> str:
    url = os.environ.get(TEST_URL)
    if not url:
        pytest.skip(f"{TEST_URL} is not set")
    with psycopg.connect(url, autocommit=True) as connection:
        connection.execute("create schema if not exists ai")
    return url


@pytest.fixture(params=["memory", "postgres"])
def storage(request: pytest.FixtureRequest) -> Iterator[tuple[Any, Any]]:
    if request.param == "memory":
        yield MemoryRuns(), InMemorySaver()
        return
    with open_pool(request.getfixturevalue("database"), 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        yield PostgresRuns(pool), saver


@pytest.fixture
def open_service(storage: tuple[Any, Any]) -> Iterator[Any]:
    services = []
    runs = storage[0]
    # One store for every service of a test, like one database: a second service reads what the first saved.
    decisions = PostgresDecisions(runs._pool) if isinstance(runs, PostgresRuns) else MemoryDecisions()

    def open_one(model: Any, mode: Any = "MOCK", moderator: Any = None, orchestrator: Any = None) -> RunService:
        # A service in api mode needs the gateway: an agent has a tool of an MCP server.
        remote = law_tools() if mode == "API" else None
        services.append(RunService(
            mode, {"fast": model, "smart": model}, *storage, moderator, remote, orchestrator=orchestrator,
            decisions=decisions))
        return services[-1]

    yield open_one
    for service in services:
        service.close()
