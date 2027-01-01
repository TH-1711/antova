"""A limit for a whole call. The timeout of an HTTP client is for each read, so a reply that trickles in never hits it."""

from collections.abc import Callable
from concurrent.futures import Future
from concurrent.futures import TimeoutError as FutureTimeout
from threading import Thread
from typing import TypeVar

T = TypeVar("T")


class TooSlow(Exception):
    """The call did not end in time."""


def run_within(seconds: float, call: Callable[[], T]) -> T:
    """Runs call in its own thread and gives up after seconds. A late call is not stopped, only ignored."""
    answer: Future[T] = Future()

    def run() -> None:
        try:
            answer.set_result(call())
        except Exception as error:  # noqa: BLE001 - handed to the caller, not hidden
            answer.set_exception(error)

    Thread(target=run, daemon=True).start()
    try:
        return answer.result(max(seconds, 0))
    except FutureTimeout:
        raise TooSlow from None
