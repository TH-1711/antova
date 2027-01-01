"""One line of the log of a run: who did what, and when. Code writes every line where the thing happens."""

from enum import StrEnum

from pydantic import AwareDatetime, JsonValue

from app.core.text import TEXT, text
from app.shared import ApiModel

ORCHESTRATOR = "orchestrator"
USER = "user"


class EventKind(StrEnum):
    RUN_STARTED = "RUN_STARTED"
    STEP_STARTED = "STEP_STARTED"
    STEP_FINISHED = "STEP_FINISHED"
    TOOL_CALLED = "TOOL_CALLED"
    USER_ASKED = "USER_ASKED"
    USER_REPLIED = "USER_REPLIED"
    TASK_DONE = "TASK_DONE"
    TASK_FAILED = "TASK_FAILED"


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
    who = _name(actor)
    if kind == EventKind.RUN_STARTED:
        agents = data.get("agents")
        return text("EVENT_RUN_STARTED", detail=", ".join(_name(str(agent)) for agent in agents or []))
    if kind in (EventKind.STEP_STARTED, EventKind.STEP_FINISHED):
        return text(f"EVENT_{kind}", detail=who, value=TEXT.get(f"STEP_{data.get('step')}", str(data.get("step"))))
    if kind == EventKind.TOOL_CALLED:
        outcome = str(data.get("outcome"))
        reason = text("TOOL_OK") if outcome == "ok" else text("TOOL_ERROR", value=outcome)
        return text("EVENT_TOOL_CALLED", detail=who, value=str(data.get("tool")), reason=reason)
    if kind == EventKind.USER_ASKED:
        asking = data.get("interaction") == "ANSWER"
        value = str(data.get("questions") if asking else data.get("version"))
        return text("EVENT_USER_ASKED_ANSWER" if asking else "EVENT_USER_ASKED_DECISION", detail=who, value=value)
    if kind == EventKind.USER_REPLIED:
        action = TEXT.get(f"REPLY_{data.get('action')}", str(data.get("action")))
        return text("EVENT_USER_REPLIED", detail=_name(str(data.get("agent"))), value=action)
    if kind == EventKind.TASK_FAILED:
        return text("EVENT_TASK_FAILED", detail=who, reason=TEXT.get(str(data.get("error")), str(data.get("error"))))
    return text("EVENT_TASK_DONE", detail=who)


def _name(actor: str) -> str:
    """The name people use for this department. An agent without one keeps the name it was declared with."""
    return TEXT.get(f"ACTOR_{actor.upper()}", actor)
