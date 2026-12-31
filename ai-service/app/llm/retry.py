"""Thử lại khi lỗi tạm thời, trong một hạn chung cho mọi lần gọi và thời gian nghỉ."""

import logging
import math
import threading
import time
from collections.abc import Callable, Iterator
from concurrent.futures import Future
from dataclasses import dataclass
from email.utils import parsedate_to_datetime
from typing import TypeVar

import httpx

from app.errors import AiError, ModelTimeout

LOG = logging.getLogger(__name__)
R = TypeVar("R")

# Backend chờ tối đa 60 giây. Hạn chung là 55 giây, chừa 1 giây để chắc chắn xong trước mốc đó.
TOTAL_SECONDS = 54
CALL_SECONDS = 45
CONNECT_SECONDS = 5
# Còn ít hơn mức này thì gọi thêm cũng khó kịp, chỉ tốn tiền.
MIN_CALL_SECONDS = 10
# Mỗi số là một lần thử lại.
PAUSES = (1, 2)
TOO_SLOW = "AI trả lời quá lâu. Thử lại, hoặc nạp hồ sơ ngắn hơn."
# Chỉ các lỗi này chắc chắn xảy ra trước khi gửi xong. Đứt lúc chờ trả lời thì lệnh có thể đã tính tiền.
NOT_SENT = (httpx.ConnectError, httpx.ConnectTimeout, httpx.WriteError)


@dataclass(frozen=True)
class Clock:
    now: Callable[[], float] = time.monotonic
    sleep: Callable[[float], None] = time.sleep


class FailedCall(Exception):
    """Lần gọi hỏng. error là lỗi báo cho người dùng, code là mã ngắn cố định để ghi nhật ký."""

    def __init__(self, error: AiError, code: str) -> None:
        super().__init__(code)
        self.error = error
        self.code = code


class TemporaryError(FailedCall):
    """Lần gọi hỏng vì lỗi tạm thời, được thử lại. reason là mã HTTP hoặc tên lỗi kết nối."""

    def __init__(self, failure: FailedCall, reason: int | str, retry_after: float | None) -> None:
        super().__init__(failure.error, failure.code)
        self.reason = reason
        self.retry_after = retry_after


class LimitedStream(httpx.SyncByteStream):
    """httpx chỉ giới hạn từng lần đọc, nên trả lời nhỏ giọt có thể kéo dài mãi nếu không chặn ở đây."""

    def __init__(self, stream: httpx.SyncByteStream, clock: Clock, deadline: float) -> None:
        self._stream = stream
        self._clock = clock
        self._deadline = deadline

    def __iter__(self) -> Iterator[bytes]:
        for chunk in self._stream:
            if self._clock.now() >= self._deadline:
                raise httpx.ReadTimeout("Quá thời gian đọc trả lời")
            yield chunk

    def close(self) -> None:
        self._stream.close()


def call_with_retry(call: Callable[[int, float], R], clock: Clock, started: float) -> R:
    """Gọi call(lần thứ mấy, số giây được chờ). call gọi ra ngoài đúng một lần, ném TemporaryError nếu được thử lại."""
    deadline = started + TOTAL_SECONDS
    for count, pause in enumerate((*PAUSES, None), start=1):
        try:
            return call(count, min(CALL_SECONDS, deadline - clock.now()))
        except TemporaryError as e:
            wait = pause if e.retry_after is None else e.retry_after
            if pause is None or deadline - clock.now() - wait < MIN_CALL_SECONDS:
                raise e.error from None
            LOG.warning(
                "Thử lại lần %s vì lỗi %s, nghỉ %.1f giây, đã qua %.1f giây",
                count, e.reason, wait, clock.now() - started,
            )
        except FailedCall as e:
            raise e.error from None
        clock.sleep(wait)
    raise AssertionError("Vòng lặp luôn trả kết quả hoặc ném lỗi")


def run_within(send: Callable[[float], R], seconds: float) -> R:
    """Chạy ở luồng riêng để bỏ cuộc đúng hạn cả khi kẹt ở chỗ httpx không giới hạn, như tra tên miền."""
    future: Future[R] = Future()

    def work() -> None:
        try:
            future.set_result(send(seconds))
        except BaseException as e:  # noqa: BLE001 - chuyển nguyên lỗi sang luồng đang chờ
            future.set_exception(e)

    threading.Thread(target=work, name="antova-llm", daemon=True).start()
    try:
        return future.result(seconds)
    except TimeoutError:
        raise FailedCall(ModelTimeout(TOO_SLOW), "timeout") from None


def temporary_code(response: httpx.Response | None, error: BaseException) -> int | str | None:
    """Mã lỗi để ghi log nếu được thử lại, None nếu không."""
    if response is not None:
        status = response.status_code
        return status if status == 429 or status >= 500 else None
    # LiteLLM bọc lỗi của httpx, nên lần theo chuỗi lỗi để tìm nguyên nhân gốc.
    cause: BaseException | None = error
    while cause is not None:
        if isinstance(cause, NOT_SENT):
            return type(cause).__name__
        cause = cause.__cause__ or cause.__context__
    return None


def read_retry_after(value: str | None) -> float | None:
    """Retry-After là số giây hoặc ngày giờ. Không đọc được thì coi như không có."""
    if value is None:
        return None
    try:
        seconds = float(value)
    except ValueError:
        try:
            seconds = parsedate_to_datetime(value).timestamp() - time.time()
        except (ValueError, OverflowError):
            return None
    return max(0.0, seconds) if math.isfinite(seconds) else None
