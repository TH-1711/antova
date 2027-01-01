"""The table ai.llm_log, with a fake pool: no database is needed."""

from collections.abc import Iterator
from contextlib import contextmanager

import pytest

from app.llm import gateway
from app.repositories import llm_log_repository
from app.repositories.llm_log_repository import open_llm_log

RECORD = gateway.CallRecord("claude-x", 120, 8, 1.5, "ok")
URL = "postgresql://ai:bi-mat@may-chu/antova"


class Pool:
    def __init__(self, broken: bool = False) -> None:
        self.statements, self.broken = [], broken

    @contextmanager
    def connection(self, timeout: float | None = None) -> Iterator["Pool"]:
        if self.broken and timeout is not None:
            raise OSError("mất kết nối")
        yield self

    def execute(self, query: str, values: list | None = None) -> None:
        self.statements.append((query, values))


def use_pool(monkeypatch: pytest.MonkeyPatch, pool: Pool) -> None:
    @contextmanager
    def fake(url: str, max_size: int) -> Iterator[Pool]:
        yield pool

    monkeypatch.setattr(llm_log_repository, "open_pool", fake)


def test_each_call_becomes_a_row(monkeypatch: pytest.MonkeyPatch) -> None:
    pool = Pool()
    use_pool(monkeypatch, pool)
    with open_llm_log(URL):
        gateway.call("claude-x", 10, lambda meter, _: None)
    (created, _), (insert, values) = pool.statements
    assert "create table if not exists ai.llm_log" in created
    assert insert.startswith("insert into ai.llm_log")
    assert (values[0], values[4]) == ("claude-x", "ok")
    assert isinstance(gateway._log, gateway.PlainLog)


def test_database_that_goes_away_only_loses_the_log(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture,
) -> None:
    use_pool(monkeypatch, Pool(broken=True))
    with open_llm_log(URL):
        assert gateway.call("claude-x", 10, lambda meter, _: "trả lời") == "trả lời"
    assert "LLM call not logged: OSError" in caplog.text


def test_service_starts_when_the_table_cannot_be_made(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture,
) -> None:
    def fail(url: str, max_size: int) -> None:
        raise RuntimeError(f"không nối được {url}")

    monkeypatch.setattr(llm_log_repository, "open_pool", fail)
    with open_llm_log(URL):
        assert isinstance(gateway._log, gateway.PlainLog)
    assert "bi-mat" not in caplog.text


def test_without_a_database_the_call_is_written_to_the_plain_log(caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level("INFO")
    with open_llm_log(None):
        gateway._record(RECORD)
    assert "LLM call: model=claude-x input_tokens=120 output_tokens=8 seconds=1.5 outcome=ok" in caplog.text
