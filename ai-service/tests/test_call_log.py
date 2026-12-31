"""Nơi ghi nhật ký: chạy nền, hỏng thì cảnh báo đúng một lần. Không cần psycopg hay PostgreSQL thật."""

import re
import sys
import threading
import time
from types import SimpleNamespace
from typing import Any
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.config import load_settings
from app.llm import call_log
from app.llm.call_log import CallLog, CallRecord, create_call_log
from app.llm.postgres import PostgresSink
from app.main import app
from test_llm import no_network  # noqa: F401 - tự chạy

URL = "postgresql://ghi:mat-khau@127.0.0.1:1/antova"
API = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "khoa-gia"}


def record() -> CallRecord:
    return CallRecord(request_id=uuid4(), attempt=1, feature="requirements", model="anthropic/x", duration_ms=5)


class FakeSink:
    def __init__(self, error: Exception | None = None) -> None:
        self.error = error
        self.rows: list[CallRecord] = []
        self.closed = False

    def write(self, row: CallRecord) -> None:
        if self.error:
            raise self.error
        self.rows.append(row)

    def close(self) -> None:
        self.closed = True


def warnings(caplog: pytest.LogCaptureFixture) -> list[str]:
    return [entry.getMessage() for entry in caplog.records if entry.name == "app.llm.call_log"]


def test_waiting_rows_are_written_before_closing(caplog: pytest.LogCaptureFixture) -> None:
    sink, rows = FakeSink(), [record() for _ in range(5)]
    log = CallLog(sink)
    for row in rows:
        log.add(row)
    log.close()
    assert (sink.rows, sink.closed, warnings(caplog)) == (rows, True, [])


def test_broken_database_warns_once_without_password(caplog: pytest.LogCaptureFixture) -> None:
    log = CallLog(FakeSink(ConnectionError(f"sai mật khẩu {URL}")))
    for _ in range(3):
        log.add(record())
    log.close()
    assert len(warnings(caplog)) == 1
    assert "ConnectionError" in caplog.text
    assert "mat-khau" not in caplog.text


def test_stuck_database_warns_once_and_blocks_nothing(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture,
) -> None:
    monkeypatch.setattr(call_log, "SLOW_SECONDS", 0.05)
    monkeypatch.setattr(call_log, "CLOSE_SECONDS", 0.3)
    monkeypatch.setattr(call_log, "MAX_WAITING", 2)
    release, sink = threading.Event(), FakeSink()
    sink.write = lambda _: release.wait(10)
    log = CallLog(sink)
    began = time.monotonic()
    try:
        for _ in range(10):
            log.add(record())
        assert time.monotonic() - began < 1
        log.close()
        assert time.monotonic() - began < 2
        assert len(warnings(caplog)) == 1
    finally:
        release.set()


class FakeDatabase:
    """Thay cho gói psycopg: nhớ các lần nối và các dòng đã ghi."""

    class Error(Exception):
        pass

    def __init__(self) -> None:
        self.connections: list[SimpleNamespace] = []
        self.options: list[dict[str, Any]] = []
        self.executed: list[tuple[str, dict[str, Any]]] = []
        self.refuse = False

    def connect(self, url: str, **options: Any) -> SimpleNamespace:
        self.options.append({"url": url} | options)
        connection = SimpleNamespace(closed=False, dead=False)

        def execute(sql: str, values: dict[str, Any]) -> None:
            if connection.dead or self.refuse:
                connection.closed = connection.dead
                raise self.Error("hỏng")
            self.executed.append((sql, values))

        connection.execute = execute
        connection.close = lambda: setattr(connection, "closed", True)
        self.connections.append(connection)
        return connection


@pytest.fixture
def database(monkeypatch: pytest.MonkeyPatch) -> FakeDatabase:
    fake = FakeDatabase()
    monkeypatch.setitem(sys.modules, "psycopg", fake)
    return fake


def test_row_is_sent_as_parameters_over_one_connection(database: FakeDatabase) -> None:
    sink, row = PostgresSink(URL), record()
    assert database.connections == []
    sink.write(row)
    sink.write(record())
    assert len(database.connections) == 1
    options = database.options[0]
    assert (options["url"], options["autocommit"], options["connect_timeout"]) == (URL, True, 3)
    assert "statement_timeout=3000" in options["options"]
    sql, values = database.executed[0]
    assert "insert into ai.llm_log" in sql
    assert values["request_id"] == row.request_id and str(row.request_id) not in sql
    # Cột và giá trị phải cùng thứ tự, nếu không số liệu sẽ vào nhầm cột.
    columns = re.findall(r"\w+", sql[sql.index("("):sql.index(")")])
    assert re.findall(r"%\((\w+)\)s", sql) == columns
    assert set(columns) == set(values)
    sink.close()
    assert database.connections[0].closed


def test_restarted_database_does_not_lose_the_row(database: FakeDatabase) -> None:
    sink = PostgresSink(URL)
    sink.write(record())
    database.connections[0].dead = True
    sink.write(record())
    assert (len(database.connections), len(database.executed)) == (2, 2)


def test_refused_insert_is_not_repeated(database: FakeDatabase) -> None:
    sink = PostgresSink(URL)
    sink.write(record())
    database.refuse = True
    with pytest.raises(database.Error):
        sink.write(record())
    assert len(database.connections) == 1


def start(monkeypatch: pytest.MonkeyPatch, env: dict[str, str]) -> None:
    for name in ("ANTOVA_AI_MODE", "ANTOVA_LLM_MODEL", "ANTOVA_LLM_API_KEY", "ANTOVA_AI_DB_URL"):
        monkeypatch.delenv(name, raising=False)
    for name, value in env.items():
        monkeypatch.setenv(name, value)
    with TestClient(app) as client:
        assert client.get("/health").status_code == 200


def test_service_starts_without_database_address(
    monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture,
) -> None:
    start(monkeypatch, API)
    assert len(warnings(caplog)) == 1
    assert "ANTOVA_AI_DB_URL để trống" in caplog.text


def test_service_starts_without_psycopg(monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture) -> None:
    monkeypatch.setitem(sys.modules, "psycopg", None)  # None khiến lệnh import ném ImportError.
    start(monkeypatch, API | {"ANTOVA_AI_DB_URL": URL})
    assert len(warnings(caplog)) == 1
    assert "Chưa cài gói psycopg" in caplog.text
    assert "mat-khau" not in caplog.text


def test_api_mode_connects_only_when_there_is_a_row(monkeypatch: pytest.MonkeyPatch, database: FakeDatabase) -> None:
    start(monkeypatch, API | {"ANTOVA_AI_DB_URL": URL})
    assert database.connections == []
    log = create_call_log(URL)
    assert log is not None
    log.add(record())
    log.close()
    assert len(database.executed) == 1


def test_mock_mode_never_opens_the_database(
    monkeypatch: pytest.MonkeyPatch, database: FakeDatabase, caplog: pytest.LogCaptureFixture,
) -> None:
    monkeypatch.setenv("ANTOVA_AI_MODE", "mock")
    monkeypatch.setenv("ANTOVA_AI_DB_URL", URL)
    before = {thread.name for thread in threading.enumerate()}
    with TestClient(app) as client:
        body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1"}).json()
        assert "antova-llm-log" not in {thread.name for thread in threading.enumerate()} - before
    assert body["mode"] == "MOCK"
    assert (database.connections, warnings(caplog)) == ([], [])


def test_wrong_kind_of_address_stops_startup_and_is_not_shown() -> None:
    with pytest.raises(RuntimeError, match="ANTOVA_AI_DB_URL") as caught:
        load_settings(API | {"ANTOVA_AI_DB_URL": "jdbc:postgresql://ghi:mat-khau@may/antova"})
    assert "mat-khau" not in str(caught.value)
    assert "mat-khau" not in repr(load_settings(API | {"ANTOVA_AI_DB_URL": URL}))
