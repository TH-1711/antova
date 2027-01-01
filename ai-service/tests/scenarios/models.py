"""A stand-in for the paid model whose drafts show the facts and notes it was given, so tests can read them."""

from collections.abc import Callable
from threading import Event, Lock
from typing import Any

from app.core.labels import Destination
from app.drafts.schemas import AskingOutput
from app.llm.outbound import prepare
from app.reviews.schemas import ReviewTask

REVISED = "Revised."
UNHAPPY = {"issues": [{"level": "BLOCKER", "text": "Say which contract", "page": None}]}
HAPPY: dict[str, Any] = {"issues": []}


def draft_of(data: Any) -> str:
    """Every requirement, every fact, and the user's note. Nothing that is not in the data."""
    lines = [f"- {item.name}: {item.condition}" for item in data.context.requirements]
    lines += [f"- {fact.name}. {fact.detail}" for fact in data.context.capabilities]
    if data.brief.previous:
        lines += [REVISED, data.brief.previous.note or ""]
    return "\n".join(lines)


def ask_when_empty(data: Any) -> list[dict[str, Any]]:
    if data.context.capabilities:
        return []
    return [{"capabilityKind": "FINANCE", "question": "What was the revenue of the last three years?", "page": None}]


def fix_once(data: Any) -> dict[str, Any]:
    return HAPPY if REVISED in data.draft else UNHAPPY


class FakeLlm:
    """write returns the text of a draft, questions what is missing, review the findings. before may block or raise."""

    def __init__(
        self,
        write: Callable[[Any], str] = draft_of,
        questions: Callable[[Any], list[dict[str, Any]]] = ask_when_empty,
        review: Callable[[Any], dict[str, Any]] = fix_once,
        used: Callable[[Any], list[int]] | None = None,
        before: Callable[[str, Any], None] = lambda *_: None,
    ) -> None:
        self._write, self._questions, self._review, self.before = write, questions, review, before
        self._used = used or (lambda data: [item.number for item in data.context.requirements])
        self.log: list[tuple[str, Any]] = []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        kind = "review" if isinstance(data, ReviewTask) else "write"
        self.log.append((kind, data))
        # A paid model would refuse here what the gate refuses, so no agent may get stuck on it.
        prepare(data, Destination.VNPT)
        self.before(kind, data)
        if kind == "review":
            return output.model_validate(self._review(data))
        answer = {"content": self._write(data), "usedRequirements": self._used(data)}
        if output is AskingOutput:
            answer["missing"] = self._questions(data)
        return output.model_validate(answer)

    def never_happy(self) -> None:
        self._review = lambda _: UNHAPPY

    def data_for(self, tender: str, section: str | None = None) -> list[tuple[str, Any]]:
        """Only this bid: a restart also picks up what other tests left unfinished."""
        return [
            (kind, data) for kind, data in list(self.log)
            if data.context.tender.code == tender and section in (None, data.kind)
        ]

    def calls_for(self, tender: str, section: str | None = None) -> list[str]:
        return [kind for kind, _ in self.data_for(tender, section)]


class HeldCall:
    """Use as before: the n-th model call for one section stays in flight until the test sets release."""

    def __init__(self, section: str, number: int = 1) -> None:
        self.reached, self.release = Event(), Event()
        self._section, self._left, self._lock = section, number, Lock()

    def __call__(self, kind: str, data: Any) -> None:
        if data.kind != self._section:
            return
        with self._lock:
            self._left -= 1
            mine = self._left == 0
        if mine:
            self.reached.set()
            assert self.release.wait(10), "nobody let the model call go"
