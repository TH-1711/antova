"""Thử lại khi lỗi tạm thời: đúng số lần gọi và luôn xong trước 55 giây."""

import itertools
import logging
import threading
import time
from collections.abc import Callable, Iterator
from email.utils import formatdate

import httpx
import pytest

from app.config import Settings
from app.errors import AiError, ModelError, ModelTimeout
from app.llm import retry
from app.requirements.schemas import ExtractionOutput
from app.shared import Page
from fake_clock import FakeClock
from test_llm import BOTH, CLAUDE, DATA, VNPT, choice, llm, no_network, reply  # noqa: F401 - no_network tự chạy


class Server:
    """Máy chủ giả: mỗi bước mất một số giây rồi trả lời hoặc ném lỗi. Hết bước thì lặp bước cuối."""

    def __init__(self, clock: FakeClock, *steps: tuple[float, object]) -> None:
        self.clock = clock
        self.steps = steps
        self.requests: list[httpx.Request] = []

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.requests.append(request)
        seconds, result = self.steps[min(len(self.requests), len(self.steps)) - 1]
        limit = request.extensions["timeout"]["read"]
        self.clock.advance(min(seconds, limit))
        if seconds > limit:
            raise httpx.ReadTimeout("hỏng", request=request)
        if isinstance(result, type):
            raise result("hỏng", request=request)
        return result() if callable(result) else result


def status(code: int, **headers: str) -> Callable[[], httpx.Response]:
    return lambda: httpx.Response(code, headers={name.replace("_", "-"): value for name, value in headers.items()})


def good(settings: Settings) -> httpx.Response:
    return reply("end_turn") if settings is CLAUDE else choice("stop")


@BOTH
@pytest.mark.parametrize("first", [status(429), status(503), httpx.ConnectError, httpx.ConnectTimeout, httpx.WriteError])
def test_success_after_one_temporary_failure(settings: Settings, first: object) -> None:
    clock = FakeClock()
    server = Server(clock, (1, first), (1, good(settings)))
    assert llm(server, settings, clock).ask("Trích", DATA, ExtractionOutput).requirements == []
    assert len(server.requests) == 2
    assert server.requests[0].content == server.requests[1].content
    assert clock.pauses == [1]


@BOTH
@pytest.mark.parametrize(("failure", "message"), [(status(503), "gặp lỗi"), (httpx.ConnectError, "Không kết nối")])
def test_gives_up_after_three_calls(settings: Settings, failure: object, message: str) -> None:
    clock = FakeClock()
    server = Server(clock, (1, failure))
    with pytest.raises(ModelError, match=message):
        llm(server, settings, clock).ask("Trích", DATA, ExtractionOutput)
    assert len(server.requests) == 3
    assert clock.pauses == [1, 2]


@pytest.mark.parametrize(("settings", "result"), [
    *itertools.product((CLAUDE, VNPT), (
        status(400), status(401), status(408), status(413),
        # Đứt sau khi đã gửi xong: lệnh có thể đã tính tiền.
        httpx.ReadTimeout, httpx.ReadError, httpx.RemoteProtocolError,
    )),
    (CLAUDE, reply("refusal")), (CLAUDE, reply("max_tokens")), (CLAUDE, reply("end_turn", "{}")),
    (VNPT, choice("content_filter")), (VNPT, choice("length")), (VNPT, choice("stop", "{}")),
])
def test_other_failures_are_called_once(settings: Settings, result: object) -> None:
    clock = FakeClock()
    server = Server(clock, (1, result))
    with pytest.raises(AiError):
        llm(server, settings, clock).ask("Trích", DATA, ExtractionOutput)
    assert len(server.requests) == 1
    assert clock.pauses == []


@pytest.mark.parametrize(("value", "pauses"), [
    ("7", [7, 7]), ("0", [0, 0]), ("60", []), ("abc", [1, 2]), ("nan", [1, 2]), ("inf", [1, 2]),
])
def test_retry_after_is_followed_when_time_allows(value: str, pauses: list[float]) -> None:
    clock = FakeClock()
    server = Server(clock, (1, status(429, retry_after=value)))
    with pytest.raises(ModelError, match="hết hạn mức"):
        llm(server, CLAUDE, clock).ask("Trích", DATA, ExtractionOutput)
    assert clock.pauses == pauses
    assert len(server.requests) == len(pauses) + 1


def test_retry_after_can_be_a_date() -> None:
    assert retry.read_retry_after(formatdate(time.time() + 30, usegmt=True)) == pytest.approx(30, abs=2)
    assert retry.read_retry_after(formatdate(time.time() - 30, usegmt=True)) == 0


@BOTH
def test_every_combination_ends_before_55_seconds(settings: Settings) -> None:
    delays = (0, 20, 33, 43, 100)
    for first, second, after in itertools.product(delays, delays, (None, "0", "9", "30", "44")):
        failure = status(503) if after is None else status(503, retry_after=after)
        clock = FakeClock()
        server = Server(clock, (first, failure), (second, failure), (100, failure))
        with pytest.raises(AiError):
            llm(server, settings, clock).ask("Trích", DATA, ExtractionOutput)
        assert clock.elapsed < 55, (first, second, after)
        for request in server.requests[1:]:
            assert request.extensions["timeout"]["read"] >= retry.MIN_CALL_SECONDS


class Drip(httpx.SyncByteStream):
    """Mỗi mẩu tới trước giới hạn của một lần đọc, nên httpx không tự báo quá giờ."""

    def __init__(self, clock: FakeClock) -> None:
        self.clock = clock
        self.closed = False

    def __iter__(self) -> Iterator[bytes]:
        for _ in range(1000):
            self.clock.advance(4)
            yield b" "

    def close(self) -> None:
        self.closed = True


@BOTH
def test_dripping_reply_is_cut_off(settings: Settings) -> None:
    clock = FakeClock()
    body = Drip(clock)
    server = Server(clock, (1, lambda: httpx.Response(200, stream=body)))
    with pytest.raises(ModelTimeout):
        llm(server, settings, clock).ask("Trích", DATA, ExtractionOutput)
    assert len(server.requests) == 1
    assert clock.elapsed < 55
    assert body.closed


def test_call_stuck_outside_httpx_limits_is_abandoned(monkeypatch: pytest.MonkeyPatch) -> None:
    """Luồng thật nên phải chờ thật, rút hạn còn 0,2 giây."""
    monkeypatch.setattr(retry, "CALL_SECONDS", 0.2)
    entered, release, calls = threading.Event(), threading.Event(), []

    def stuck(_: httpx.Request) -> httpx.Response:
        calls.append(1)
        entered.set()
        release.wait(10)
        return httpx.Response(503)

    try:
        with pytest.raises(ModelTimeout):
            llm(stuck).ask("Trích", DATA, ExtractionOutput)
        # Lần gọi đầu của LiteLLM có thể nạp chậm hơn 0,2 giây.
        assert entered.wait(10)
    finally:
        release.set()
    assert calls == [1]


@BOTH
def test_retry_log_has_only_count_code_and_time(settings: Settings, caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level(logging.DEBUG)
    clock = FakeClock()
    failure = lambda: httpx.Response(503, json={"error": {"type": "x", "message": "BI-MAT-TRA-LOI"}})  # noqa: E731
    server = Server(clock, (2, failure), (1, httpx.ConnectError), (1, good(settings)))
    llm(server, settings, clock).ask("BI-MAT-HUONG-DAN", Page(page=1, text="BI-MAT-HO-SO"), ExtractionOutput)
    assert [record.getMessage() for record in caplog.records if record.name == "app.llm.retry"] == [
        "Thử lại lần 1 vì lỗi 503, nghỉ 1.0 giây, đã qua 2.0 giây",
        "Thử lại lần 2 vì lỗi ConnectError, nghỉ 2.0 giây, đã qua 4.0 giây",
    ]
    assert "BI-MAT" not in caplog.text
    assert "khoa-gia" not in caplog.text
