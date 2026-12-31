"""Mỗi lần gọi mô hình để lại đúng một dòng nhật ký, chỉ có số liệu, không có nội dung."""

import json
import logging
import threading
import time
from collections.abc import Callable

import httpx
import pytest

from app.config import Settings
from app.errors import AiError, DocumentTooLong, ModelTimeout
from app.llm import retry, tokens
from app.llm.call_log import CallLog, CallRecord
from app.llm.client import LiteLlm
from app.requirements.schemas import ExtractionOutput
from app.shared import Page
from fake_clock import FakeClock
from test_llm import BOTH, CLAUDE, DATA, VNPT, choice, no_network, reply, wait_for_background_logging  # noqa: F401
from test_llm_retry import Server, good, status

EMPTY = '{"requirements": []}'


def logged(
    handler: Callable[[httpx.Request], httpx.Response], settings: Settings = CLAUDE, clock: FakeClock | None = None,
) -> tuple[LiteLlm, list[CallRecord]]:
    records: list[CallRecord] = []
    return LiteLlm(settings, httpx.MockTransport(handler), clock or FakeClock(), records.append), records


def with_usage(settings: Settings, usage: object, text: str = EMPTY, stop: str | None = None) -> httpx.Response:
    base = reply(stop or "end_turn", text) if settings is CLAUDE else choice(stop or "stop", text)
    return httpx.Response(200, json=json.loads(base.content) | {"usage": usage})


def usage_of(settings: Settings, sent: object, received: object) -> dict[str, object]:
    if settings is CLAUDE:
        return {"input_tokens": sent, "output_tokens": received}
    return {"prompt_tokens": sent, "completion_tokens": received, "total_tokens": 0}


@BOTH
def test_success_leaves_one_full_row(settings: Settings) -> None:
    clock = FakeClock()
    model, records = logged(Server(clock, (2.5, with_usage(settings, usage_of(settings, 1200, 34)))), settings, clock)
    model.ask("Trích", DATA, ExtractionOutput)
    assert len(records) == 1
    row = records[0]
    assert (row.model, row.feature, row.attempt) == (settings.model, "requirements", 1)
    assert (row.status, row.error_code) == ("DONE", None)
    assert (row.input_tokens, row.output_tokens, row.duration_ms) == (1200, 34, 2500)


@BOTH
def test_retry_leaves_two_rows_with_the_same_request(settings: Settings) -> None:
    clock = FakeClock()
    model, records = logged(Server(clock, (3, status(503)), (1, good(settings))), settings, clock)
    model.ask("Trích", DATA, ExtractionOutput)
    model.ask("Trích", DATA, ExtractionOutput)
    first, second, other = records
    assert first.request_id == second.request_id != other.request_id
    assert len({row.id for row in records}) == 3
    assert [row.attempt for row in records] == [1, 2, 1]
    assert [row.error_code for row in records] == ["http_503", None, None]
    assert [row.status for row in records] == ["FAILED", "DONE", "DONE"]
    # Không tính một giây nghỉ giữa hai lần.
    assert [row.duration_ms for row in records] == [3000, 1000, 1000]
    assert (first.input_tokens, first.output_tokens) == (None, None)


def test_too_long_input_leaves_one_failed_row(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(tokens, "count_tokens", lambda _: 44_001)
    server = Server(FakeClock(), (1, good(CLAUDE)))
    model, records = logged(server)
    with pytest.raises(DocumentTooLong):
        model.ask("Trích", DATA, ExtractionOutput)
    assert server.requests == []
    assert [(row.status, row.error_code, row.attempt) for row in records] == [("FAILED", "too_long", 1)]
    assert (records[0].input_tokens, records[0].output_tokens) == (None, None)


@BOTH
@pytest.mark.parametrize(("result", "codes"), [
    (status(401), ["http_401"]),
    (status(503), ["http_503"] * 3),
    (httpx.ConnectError, ["connection_error"] * 3),
    (httpx.ReadTimeout, ["timeout"]),
    (httpx.Response(200, text="<html>"), ["unreadable"]),
    (httpx.Response(200, json={}), ["unreadable"]),
])
def test_failures_have_fixed_codes(settings: Settings, result: object, codes: list[str]) -> None:
    clock = FakeClock()
    model, records = logged(Server(clock, (1, result)), settings, clock)
    with pytest.raises(AiError):
        model.ask("Trích", DATA, ExtractionOutput)
    assert [row.error_code for row in records] == codes
    assert {row.status for row in records} == {"FAILED"}


@pytest.mark.parametrize(("settings", "stop", "text", "code"), [
    (CLAUDE, "refusal", EMPTY, "refused"), (CLAUDE, "max_tokens", EMPTY, "cut_off"),
    (CLAUDE, "end_turn", "{}", "wrong_shape"), (VNPT, "content_filter", EMPTY, "refused"),
    (VNPT, "length", EMPTY, "cut_off"), (VNPT, "stop", "{}", "wrong_shape"),
])
def test_paid_but_unusable_replies_keep_their_tokens(settings: Settings, stop: str, text: str, code: str) -> None:
    model, records = logged(lambda _: with_usage(settings, usage_of(settings, 7, 8), text, stop), settings)
    with pytest.raises(AiError):
        model.ask("Trích", DATA, ExtractionOutput)
    assert [(row.error_code, row.input_tokens, row.output_tokens) for row in records] == [(code, 7, 8)]


def test_missing_usage_is_left_empty_not_estimated() -> None:
    model, records = logged(lambda _: choice("stop"), VNPT)
    model.ask("Trích", DATA, ExtractionOutput)
    assert (records[0].status, records[0].input_tokens, records[0].output_tokens) == ("DONE", None, None)


@BOTH
@pytest.mark.parametrize("code", [200, 401, 503])
def test_content_never_reaches_rows_or_logs(
    settings: Settings, code: int, caplog: pytest.LogCaptureFixture, capfd: pytest.CaptureFixture[str],
) -> None:
    caplog.set_level(logging.DEBUG)
    answer = '{"requirements": [], "ghi_chu": "DANH-DAU"}'
    good_reply = with_usage(settings, usage_of(settings, 1, 2), answer)
    bad_reply = {"error": {"type": "x", "code": "DANH-DAU", "message": "DANH-DAU"}}
    model, records = logged(
        lambda _: good_reply if code == 200 else httpx.Response(code, json=bad_reply), settings,
    )
    try:
        model.ask("DANH-DAU", Page(page=1, text="DANH-DAU"), ExtractionOutput)
    except AiError:
        assert code != 200
    wait_for_background_logging()
    captured = capfd.readouterr()
    assert len(records) == (3 if code == 503 else 1)
    assert "DANH-DAU" not in repr(records) + caplog.text + captured.out + captured.err


def test_abandoned_call_leaves_one_row_even_if_it_answers_later(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(retry, "CALL_SECONDS", 0.2)
    release, answered = threading.Event(), threading.Event()

    def stuck(_: httpx.Request) -> httpx.Response:
        release.wait(10)
        answered.set()
        return good(CLAUDE)

    model, records = logged(stuck)
    try:
        with pytest.raises(ModelTimeout):
            model.ask("Trích", DATA, ExtractionOutput)
    finally:
        release.set()
    assert answered.wait(10)
    wait_for_background_logging()
    assert [row.error_code for row in records] == ["timeout"]


class StuckSink:
    """Database không bao giờ trả lời cho tới khi test cho phép."""

    def __init__(self) -> None:
        self.release = threading.Event()

    def write(self, record: CallRecord) -> None:
        self.release.wait(30)

    def close(self) -> None:
        pass


class BrokenSink(StuckSink):
    def write(self, record: CallRecord) -> None:
        raise OSError("postgresql://ten:mat-khau@may/antova")


@pytest.mark.parametrize("sink", [StuckSink(), BrokenSink()], ids=["treo", "loi"])
def test_broken_database_does_not_touch_the_answer(sink: StuckSink) -> None:
    log = CallLog(sink)
    model = LiteLlm(CLAUDE, httpx.MockTransport(lambda _: good(CLAUDE)), record=log.add)
    model.ask("Trích", DATA, ExtractionOutput)  # Lần đầu LiteLLM nạp chậm, không tính giờ.
    began = time.monotonic()
    for _ in range(3):
        assert model.ask("Trích", DATA, ExtractionOutput).requirements == []
    assert time.monotonic() - began < 5
    sink.release.set()
    log.close()
