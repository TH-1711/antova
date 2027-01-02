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

from app.config import Settings, SmartBotKeys
from app.core.text import text
from app.errors import ModelError, ModelTimeout
from app.llm import gateway
from app.llm.client import ClaudeLlm, Llm
from app.llm.smartbot import SmartBotLlm

LOG = logging.getLogger(__name__)
T = TypeVar("T", bound=BaseModel)

# The backend waits 60 seconds for the whole answer.
TOTAL_SECONDS = 55
# Kept for each model that has not been tried yet, so a slow first model cannot use all the time.
RESERVED_SECONDS = 15
# Rewriting a question comes before the answer, and both must fit in the 60 seconds.
REWRITE_SECONDS = 4
# SmartBot often needs 3 to 5 seconds for a rewrite, so it gets more time there and less for the answer.
SMARTBOT_REWRITE_SECONDS = 8
SMARTBOT_ANSWER_SECONDS = 50
# Moderation runs inside the request that starts an agent run, before anything is saved.
SMARTBOT_MODERATE_SECONDS = 15
# Agents work in the background, so this only keeps a silent bot from holding a worker.
SMARTBOT_AGENT_SECONDS = 50


def with_fallback(models: Sequence[Llm], seconds: float | None = None) -> Llm:
    """seconds is the limit for all models together, TOTAL_SECONDS when left out."""
    if not models:
        raise ValueError("with_fallback needs at least one model")
    return _Fallback(tuple(models), seconds)


def claude_models(settings: Settings) -> Llm:
    """The main model of the settings, then its fallback models."""
    names = dict.fromkeys((settings.model, *settings.fallback_models))
    return with_fallback([ClaudeLlm(replace(settings, model=name)) for name in names])


def answering_model(settings: Settings) -> Llm | None:
    """SmartBot alone, never Claude behind it: it retries by itself. None when TovaBot uses the model of the rest."""
    return _smartbot(settings.smartbot, SMARTBOT_ANSWER_SECONDS) if settings.smartbot else None


def team_model(settings: Settings, main: Llm | None) -> Llm | None:
    """For the agents that write a bid, their reviewer and their orchestrator: SmartBot alone, or main when that was
    asked for. main is the model of the rest, None in mock mode. None: the team runs on sample data.

    Raises instead of using Claude when nobody chose it: the company data of a bid would go abroad unnoticed.
    """
    if settings.agents:
        return _smartbot(settings.agents, SMARTBOT_AGENT_SECONDS)
    if main is None or settings.agents_on_main_model:
        return main
    raise RuntimeError("Đội agent chạy bằng SmartBot nhưng chưa có khóa. Điền bốn biến ANTOVA_VNPT_SMARTBOT_*, "
                       "hoặc đặt ANTOVA_LLM_AGENTS=claude.")


def moderating_model(settings: Settings) -> Llm | None:
    """SmartBot reading the tender pages for the guardrail. None when only the patterns check them."""
    return _smartbot(settings.moderator, SMARTBOT_MODERATE_SECONDS) if settings.moderator else None


def _smartbot(keys: SmartBotKeys, seconds: float) -> Llm:
    """Also cut off from outside, because a reply that trickles in never hits the timeout of the client."""
    return with_fallback([SmartBotLlm(keys, seconds)], seconds)


def rewriting_model(settings: Settings) -> Llm | None:
    """A small, fast model. No fallback model: without a rewrite the question itself is used."""
    if settings.smartbot:
        return _smartbot(settings.smartbot, SMARTBOT_REWRITE_SECONDS)
    if settings.mode != "api":
        return None
    return with_fallback([ClaudeLlm(replace(settings, model=settings.rewrite_model))], REWRITE_SECONDS)


@dataclass(frozen=True)
class _Fallback:
    models: tuple[Llm, ...]
    seconds: float | None = None

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        deadline = time.monotonic() + (TOTAL_SECONDS if self.seconds is None else self.seconds)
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
            # Retries in the gateway must end when this caller stops waiting.
            with gateway.until(started + seconds):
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
        # Tokens are in the line that the gateway logs for the same model.
        LOG.info("LLM attempt: model=%s outcome=%s seconds=%.1f", name, outcome, time.monotonic() - started)
