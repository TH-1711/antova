"""One line of the log of a run: who did what, and when. Code writes every line where the thing happens."""

from collections.abc import Callable
from enum import StrEnum

from pydantic import AwareDatetime, JsonValue

from app.core.text import TEXT, text
from app.shared import ApiModel

ORCHESTRATOR = "orchestrator"
USER = "user"


class EventKind(StrEnum):
    PLAN = "PLAN"
    RUN_STARTED = "RUN_STARTED"
    STEP_STARTED = "STEP_STARTED"
    STEP_FINISHED = "STEP_FINISHED"
    TOOL_CALLED = "TOOL_CALLED"
    ROUTE = "ROUTE"
    CONSULT_ASKED = "CONSULT_ASKED"
    CONSULT_ANSWERED = "CONSULT_ANSWERED"
    USER_ASKED = "USER_ASKED"
    USER_REPLIED = "USER_REPLIED"
    TASK_DONE = "TASK_DONE"
    TASK_FAILED = "TASK_FAILED"
    SUMMARY = "SUMMARY"


class RunEvent(ApiModel):
    """seq grows within a run, so a reader asks for what is newer than the last line it has.

    data is small and structured: names, numbers and codes. Never a prompt, a draft or text of the tender.
    """

    seq: int
    at: AwareDatetime
    actor: str
    kind: EventKind
    text: str
    data: dict[str, JsonValue]


class RunEvents(ApiModel):
    """next is the seq to ask after next time. It stays where it was when nothing is new."""

    events: list[RunEvent]
    next: int


def describe(actor: str, kind: EventKind, data: dict[str, JsonValue]) -> str:
    """The line in words, built from the code of what happened. The words can change without touching the log."""
    return _WORDS[kind](_name(actor), data)


def _plan(who: str, data: dict[str, JsonValue]) -> str:
    if data.get("fallback"):
        return text("EVENT_PLAN_FALLBACK")
    assigned, skipped, left_out = data.get("assigned"), data.get("skipped"), data.get("leftOut")
    given = str(len(assigned) if isinstance(assigned, list) else 0)
    passed = str(len(skipped) if isinstance(skipped, list) else 0)
    if isinstance(left_out, int) and left_out:
        return text("EVENT_PLAN_LEFT_OUT", value=given, found=passed, limit=left_out)
    return text("EVENT_PLAN", value=given, found=passed)


def _run_started(who: str, data: dict[str, JsonValue]) -> str:
    agents = data.get("agents")
    names = [_name(str(agent)) for agent in agents] if isinstance(agents, list) else []
    return text("EVENT_RUN_STARTED", detail=", ".join(names))


def _step(code: str) -> Callable[[str, dict[str, JsonValue]], str]:
    return lambda who, data: text(code, detail=who, value=TEXT.get(f"STEP_{data.get('step')}", str(data.get("step"))))


def _tool_called(who: str, data: dict[str, JsonValue]) -> str:
    outcome = str(data.get("outcome"))
    reason = text("TOOL_OK") if outcome == "ok" else text("TOOL_ERROR", value=outcome)
    return text("EVENT_TOOL_CALLED", detail=who, value=str(data.get("tool")), reason=reason)


def _route(who: str, data: dict[str, JsonValue]) -> str:
    asker = _name(str(data.get("from")))
    to = text("ROUTE_TO_USER") if data.get("to") == USER else _name(str(data.get("to")))
    topic = TEXT.get(f"KIND_{data.get('kind')}", str(data.get("kind")))
    return text("EVENT_ROUTE_FALLBACK" if data.get("fallback") else "EVENT_ROUTE", detail=asker, value=topic, reason=to)


def _consult_asked(who: str, data: dict[str, JsonValue]) -> str:
    topic = TEXT.get(f"KIND_{data.get('kind')}", str(data.get("kind")))
    return text("EVENT_CONSULT_ASKED", detail=who, value=_name(str(data.get("to"))), reason=topic)


def _consult_answered(who: str, data: dict[str, JsonValue]) -> str:
    return text(f"EVENT_CONSULT_{data.get('status')}", detail=who, value=_name(str(data.get("from"))))


def _user_asked(who: str, data: dict[str, JsonValue]) -> str:
    if data.get("interaction") == "ANSWER":
        return text("EVENT_USER_ASKED_ANSWER", detail=who, value=str(data.get("questions")))
    return text("EVENT_USER_ASKED_DECISION", detail=who, value=str(data.get("version")))


def _user_replied(who: str, data: dict[str, JsonValue]) -> str:
    action = TEXT.get(f"REPLY_{data.get('action')}", str(data.get("action")))
    return text("EVENT_USER_REPLIED", detail=_name(str(data.get("agent"))), value=action)


def _task_failed(who: str, data: dict[str, JsonValue]) -> str:
    return text("EVENT_TASK_FAILED", detail=who, reason=TEXT.get(str(data.get("error")), str(data.get("error"))))


_WORDS: dict[EventKind, Callable[[str, dict[str, JsonValue]], str]] = {
    EventKind.PLAN: _plan,
    EventKind.RUN_STARTED: _run_started,
    EventKind.STEP_STARTED: _step("EVENT_STEP_STARTED"),
    EventKind.STEP_FINISHED: _step("EVENT_STEP_FINISHED"),
    EventKind.TOOL_CALLED: _tool_called,
    EventKind.ROUTE: _route,
    EventKind.CONSULT_ASKED: _consult_asked,
    EventKind.CONSULT_ANSWERED: _consult_answered,
    EventKind.USER_ASKED: _user_asked,
    EventKind.USER_REPLIED: _user_replied,
    EventKind.TASK_DONE: lambda who, data: text("EVENT_TASK_DONE", detail=who),
    EventKind.TASK_FAILED: _task_failed,
    EventKind.SUMMARY: lambda who, data: text("EVENT_SUMMARY_FALLBACK" if data.get("fallback") else "EVENT_SUMMARY"),
}


def _name(actor: str) -> str:
    """The name people use for this department. An agent without one keeps the name it was declared with."""
    return TEXT.get(f"ACTOR_{actor.upper()}", actor)
