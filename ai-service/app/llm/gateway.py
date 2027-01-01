"""Every request to a language model goes through call(): the input limit, the retries and one log line per request.

It sits under the clients, not around them, so a client that is built directly is covered too.
Nothing here ever sees or keeps what was sent or received.
"""

import logging
import math
import random
import time
from collections.abc import Callable, Iterator
from contextlib import contextmanager
from contextvars import ContextVar
from dataclasses import dataclass
from typing import Protocol, TypeVar

from app.errors import AiError, ModelError

LOG = logging.getLogger(__name__)
T = TypeVar("T")

MAX_INPUT_TOKENS = 65_000
# An estimate, on the safe side: Vietnamese text needs more tokens for the same length than English.
CHARS_PER_TOKEN = 2
# Seconds to wait before the second and the third request.
PAUSES = (1, 2)
# With less time left than this, one more request would only cost money.
MIN_RETRY_SECONDS = 5


@dataclass
class Meter:
    """Filled by the request while it runs, so a reply that is refused later still has its tokens."""

    model: str
    input_tokens: int = 0
    output_tokens: int = 0


@dataclass(frozen=True)
class CallRecord:
    model: str
    input_tokens: int
    output_tokens: int
    seconds: float
    # "ok", or the kind of failure.
    outcome: str


class CallLog(Protocol):
    def save(self, record: CallRecord) -> None: ...


class PlainLog:
    def save(self, record: CallRecord) -> None:
        LOG.info("LLM call: model=%s input_tokens=%s output_tokens=%s seconds=%s outcome=%s", record.model,
                 record.input_tokens, record.output_tokens, record.seconds, record.outcome)


class TransientError(ModelError):
    """A problem that may pass, such as an overloaded server. Worth another request."""

    def __init__(self, message: str, kind: str, retry_after: float = 0) -> None:
        super().__init__(message)
        self.kind = kind
        self.retry_after = retry_after


_log: CallLog = PlainLog()
_DEADLINE: ContextVar[float] = ContextVar("llm_deadline", default=math.inf)


def use_log(log: CallLog | None) -> None:
    """None goes back to the plain log."""
    global _log
    _log = log or PlainLog()


@contextmanager
def until(deadline: float) -> Iterator[None]:
    """The moment, on the monotonic clock, when the caller stops waiting. No retry goes past it."""
    token = _DEADLINE.set(deadline)
    try:
        yield
    finally:
        _DEADLINE.reset(token)


def failed(message: str, kind: str, error_type: type[AiError] = ModelError) -> AiError:
    """An error that names its kind for the log."""
    error = error_type(message)
    error.kind = kind
    return error


def call(model: str, chars: int, attempt: Callable[[Meter, float | None], T], seconds: float | None = None) -> T:
    """attempt sends one request. It gets None the first time, then the seconds that are left for a retry.

    chars is the length of everything sent. seconds is the time for the request and its retries together.
    Leave it out for a client that retries by itself.
    """
    if seconds is None:
        return _once(model, chars, attempt, None)
    deadline = min(time.monotonic() + seconds, _DEADLINE.get())
    left = None
    for pause in PAUSES:
        try:
            return _once(model, chars, attempt, left)
        except TransientError as error:
            wait = max(pause * random.uniform(0.8, 1.2), error.retry_after)
            if deadline - time.monotonic() - wait < MIN_RETRY_SECONDS:
                raise
            LOG.warning("Model %s is called again after %.1f seconds: %s", model, wait, error.kind)
        time.sleep(wait)
        left = deadline - time.monotonic()
    return _once(model, chars, attempt, left)


def _once(model: str, chars: int, attempt: Callable[[Meter, float | None], T], left: float | None) -> T:
    meter = Meter(model)
    started, outcome = time.monotonic(), "ok"
    try:
        _require_size(chars)
        return attempt(meter, left)
    except Exception as error:
        outcome = getattr(error, "kind", type(error).__name__)
        raise
    finally:
        _record(CallRecord(meter.model, meter.input_tokens, meter.output_tokens,
                           round(time.monotonic() - started, 1), outcome))


def _require_size(chars: int) -> None:
    """Refused and never cut: a cut document would silently lose requirements."""
    tokens = math.ceil(chars / CHARS_PER_TOKEN)
    if tokens > MAX_INPUT_TOKENS:
        limit = f"{MAX_INPUT_TOKENS:,}".replace(",", ".")
        raise failed(f"Nội dung gửi cho AI quá dài, vượt giới hạn {limit} token mỗi lượt. "
                     "Giảm số trang hoặc rút gọn nội dung rồi thử lại.", "input_too_long")


def _record(record: CallRecord) -> None:
    """A broken log never breaks the call."""
    try:
        _log.save(record)
    except Exception as error:  # noqa: BLE001 - only the log is lost, and it says so
        LOG.warning("LLM call not logged: %s", type(error).__name__)
