"""Asks the next model when one fails or is too slow. Logs never contain what was sent or received."""

import logging
import time
from collections.abc import Sequence
from concurrent.futures import Future
from concurrent.futures import TimeoutError as FutureTimeout
from dataclasses import dataclass, replace
from threading import Thread
from typing import TypeVar

from pydantic import BaseModel

from app.config import Settings
from app.core.text import text
from app.errors import ModelError, ModelTimeout
from app.llm.client import ClaudeLlm, Llm

LOG = logging.getLogger(__name__)
T = TypeVar("T", bound=BaseModel)

# The backend waits 60 seconds for the whole answer.
TOTAL_SECONDS = 55
# Kept for each model that has not been tried yet, so a slow first model cannot use all the time.
RESERVED_SECONDS = 15


def with_fallback(models: Sequence[Llm]) -> Llm:
    if not models:
        raise ValueError("with_fallback needs at least one model")
    return _Fallback(tuple(models))


def claude_models(settings: Settings) -> Llm:
    """The main model of the settings, then its fallback models."""
    names = dict.fromkeys((settings.model, *settings.fallback_models))
    return with_fallback([ClaudeLlm(replace(settings, model=name)) for name in names])


@dataclass(frozen=True)
class _Fallback:
    models: tuple[Llm, ...]

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        deadline = time.monotonic() + TOTAL_SECONDS
        *others, last = self.models
        for index, model in enumerate(others):
            try:
                return _ask_in_time(model, _share(deadline, len(others) - index), instructions, data, output)
            except (ModelError, ModelTimeout):
                # _ask_in_time already logged it, and the next model may still answer.
                continue
        return _ask_in_time(last, _share(deadline, 0), instructions, data, output)

    def close(self) -> None:
        for model in self.models:
            if hasattr(model, "close"):
                model.close()


def _share(deadline: float, waiting: int) -> float:
    """Seconds one model may use while others are still waiting for their turn."""
    left = max(deadline - time.monotonic(), 0)
    return max(left - RESERVED_SECONDS * waiting, left / (waiting + 1))


def _ask_in_time(model: Llm, seconds: float, instructions: str, data: BaseModel, output: type[T]) -> T:
    """Runs in its own thread, because a model may answer slowly without ever hitting its own timeout.

    A late call is not stopped, only ignored. It still ends at the timeout of its client, and still costs tokens.
    """
    name = getattr(model, "name", type(model).__name__)
    answer: Future[T] = Future()

    def run() -> None:
        try:
            answer.set_result(model.ask(instructions, data, output))
        except Exception as error:  # noqa: BLE001 - handed to the caller, not hidden
            answer.set_exception(error)

    started, outcome = time.monotonic(), "ok"
    Thread(target=run, daemon=True).start()
    try:
        return answer.result(seconds)
    except FutureTimeout:
        outcome = "too slow"
        raise ModelTimeout(text("MODEL_TOO_SLOW")) from None
    except Exception as error:
        outcome = type(error).__name__
        raise
    finally:
        # Tokens are in the line that the client logs for the same model.
        LOG.info("LLM attempt: model=%s outcome=%s seconds=%.1f", name, outcome, time.monotonic() - started)
