"""Fake models and a small wait loop for the agent tests."""

import json
import time
from collections.abc import Callable
from datetime import UTC, datetime, timedelta
from typing import Any
from uuid import UUID, uuid4

from app.agents import sdk
from app.agents.consult import ConsultTask
from app.core.labels import Destination
from app.embedding.store import IndexStore, MemoryIndex
from app.llm.mock_llm import MockLlm
from app.llm.outbound import prepare
from app.mcp.gateway import McpGateway
from app.mcp.law_server import LAWS_SERVER, law_server
from app.mcp.server import local_client
from app.model.orchestration import PlanTask, RouteTask, SummaryTask
from app.model.run import RunView, StartRun, Work
from app.reviews.schemas import CaseReviewTask, ReviewTask
from app.service.moderation import ModerationOutput
from app.service.run_service import RunService

BLOCKER = {"level": "BLOCKER", "text": "Say which contract", "page": 22}
KINDS = {
    ReviewTask: "review", CaseReviewTask: "cases", ConsultTask: "consult", PlanTask: "plan", SummaryTask: "summary",
    RouteTask: "route",
}


def law_tools(store: IndexStore | None = None) -> McpGateway:
    """The gateway as the service has it with no outside server: only its own law server, over this store."""
    return McpGateway({LAWS_SERVER: local_client(law_server(store or MemoryIndex()))}, lambda text: False)


def sample() -> dict[str, Any]:
    return json.loads(sdk.SAMPLE.read_text(encoding="utf-8"))


def work(**changes: Any) -> Work:
    return Work.model_validate(sample() | changes)


def closing(**later: float) -> str:
    """A closing time from now, tomorrow when nothing is given."""
    return (datetime.now(UTC) + timedelta(**later or {"days": 1})).isoformat()


def request(*agents: str, **changes: Any) -> StartRun:
    """A new company, bid and tender code each time, so tests can share one database."""
    tender = sample()["tender"] | {"code": uuid4().hex[:12]}
    ids = {"companyId": str(uuid4()), "bidId": str(uuid4()), "tender": tender, "closingAt": closing()}
    return StartRun.model_validate(sample() | ids | {"agents": agents or ("finance",)} | changes)


class RecordingLlm(MockLlm):
    """The mock model, plus a list of what it was asked and a hook that may fail or block."""

    def __init__(self, before: Callable[[str, Any], None] = lambda *_: None) -> None:
        self.calls: list[str] = []
        self.data: list[Any] = []
        self._before = before

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        kind = next((name for task, name in KINDS.items() if isinstance(data, task)), "write")
        self.calls.append(kind)
        self.data.append(data)
        # A paid model would refuse here what the gate refuses, so no agent may get stuck on it.
        prepare(data, Destination.VNPT)
        self._before(kind, data)
        return super().ask(instructions, data, output)

    def calls_for(self, wanted: StartRun) -> list[str]:
        """A restart also picks up what other tests left unfinished. This leaves those out."""
        pairs = zip(self.calls, self.data, strict=True)
        return [kind for kind, data in pairs if data.context.tender.code == wanted.tender.code]


class StubbornLlm(RecordingLlm):
    """Its reviewer is never satisfied."""

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        answer = super().ask(instructions, data, output)
        return output.model_validate({"issues": [BLOCKER]}) if isinstance(data, ReviewTask) else answer


class Moderator:
    """Stands in for the model that reads the tender pages. Answers with the findings it was given, or fails."""

    def __init__(self, *findings: dict[str, Any], error: Exception | None = None) -> None:
        self.findings, self.error, self.asked = list(findings), error, []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        self.asked.append((instructions, data))
        if self.error:
            raise self.error
        return ModerationOutput.model_validate({"findings": self.findings})


def wait_idle(service: RunService, run_id: UUID, company_id: UUID) -> RunView:
    deadline = time.monotonic() + 10
    while (run := service.get_run(run_id, company_id)).busy:
        assert time.monotonic() < deadline, "the run is still busy"
        time.sleep(0.01)
    return run
