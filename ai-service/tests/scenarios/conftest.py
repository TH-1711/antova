"""Runs in memory, and on Postgres when ANTOVA_TEST_DATABASE_URL is set. Tests only add rows under random ids."""

import os
from collections.abc import Callable, Iterator
from typing import Any

import psycopg
import pytest
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.repositories.run_repository import MemoryRuns, PostgresRuns
from app.service.run_service import RunService
from tests.agents.helpers import law_tools
from tests.scenarios.office import Office

TEST_URL = "ANTOVA_TEST_DATABASE_URL"
Storage = tuple[Any, Any]
OpenOffice = Callable[..., Office]


@pytest.fixture(scope="session")
def database() -> str:
    url = os.environ.get(TEST_URL)
    if not url:
        pytest.skip(f"{TEST_URL} is not set")
    with psycopg.connect(url, autocommit=True) as connection:
        connection.execute("create schema if not exists ai")
    return url


@pytest.fixture
def postgres(database: str) -> Iterator[Storage]:
    with open_pool(database, 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        yield PostgresRuns(pool), saver


@pytest.fixture(params=["memory", "postgres"])
def storage(request: pytest.FixtureRequest) -> Storage:
    return (MemoryRuns(), InMemorySaver()) if request.param == "memory" else request.getfixturevalue("postgres")


def _offices(storage: Storage) -> Iterator[OpenOffice]:
    offices: list[Office] = []

    def open_one(model: Any, mode: Any = "MOCK") -> Office:
        # A service in api mode needs the gateway: an agent has a tool of an MCP server.
        remote = law_tools() if mode == "API" else None
        offices.append(Office(RunService(mode, {"fast": model, "smart": model}, *storage, remote=remote)))
        return offices[-1]

    yield open_one
    for office in offices:
        office.service.close()


@pytest.fixture
def open_office(storage: Storage) -> Iterator[OpenOffice]:
    """A second office on the same storage stands for the service after a restart."""
    yield from _offices(storage)


@pytest.fixture
def open_postgres_office(postgres: Storage) -> Iterator[OpenOffice]:
    yield from _offices(postgres)
