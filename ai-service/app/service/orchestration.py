"""The orchestrator agent inside a run: it plans when a run opens and sums up when the agents stop.

Without a model for it this does nothing, and a run is the fixed one: every agent asked for works.
"""

import logging
from collections.abc import Callable, Mapping, Sequence
from threading import Lock
from uuid import UUID

from psycopg import Error as DatabaseError
from pydantic import JsonValue

from app.agents.agent import Agent
from app.agents.orchestrator import make_plan, route_needs, summarize
from app.core.text import text
from app.llm.client import Llm
from app.model.event import ORCHESTRATOR, EventKind
from app.drafts.schemas import MissingInfo
from app.model.orchestration import Plan, Routed, Summary
from app.model.run import TaskState, TaskView, Work
from app.repositories.orchestration_repository import Decisions

LOG = logging.getLogger(__name__)
Record = Callable[[UUID, UUID, str, EventKind, dict[str, JsonValue]], None]
# Rounds of different runs end side by side. A lock for each run would grow without end.
ROUND_LOCKS = 16


class Orchestration:
    def __init__(self, model: Llm | None, agents: Mapping[str, Agent], saved: Decisions, record: Record) -> None:
        self._model, self._agents, self._saved, self._record = model, agents, saved, record
        self._rounds = [Lock() for _ in range(ROUND_LOCKS)]

    @property
    def on(self) -> bool:
        return self._model is not None

    def round(self, run_id: UUID) -> Lock:
        """Held while an agent of this run stops, so only the last one to stop sees that nobody works."""
        return self._rounds[run_id.int % ROUND_LOCKS]

    def plan(self, work: Work, requested: Sequence[str]) -> Plan | None:
        """One model call inside the request that opens a run, after the checks of the input."""
        return make_plan(self._model, self._agents, work, requested) if self._model else None

    def save_plan(self, run_id: UUID, company_id: UUID, plan: Plan | None) -> None:
        if plan is None:
            return
        self._keep(lambda: self._saved.save_plan(run_id, company_id, plan.model_dump(mode="json", by_alias=True)))
        data: dict[str, JsonValue] = {
            "assigned": [item.agent for item in plan.assigned], "skipped": [item.agent for item in plan.skipped],
            "fallback": plan.fallback, "leftOut": sum(item.requirements for item in plan.skipped),
        }
        self._record(run_id, company_id, ORCHESTRATOR, EventKind.PLAN, data)

    def route(self, asker: str, needs: Sequence[MissingInfo], held: Mapping[str, int]) -> list[Routed]:
        """Called from the work of an agent that lacks data of another department. held counts the company's data by kind."""
        assert self._model is not None
        return route_needs(self._model, self._agents, asker, needs, held)

    def sum_up(self, run_id: UUID, company_id: UUID, views: Sequence[TaskView]) -> None:
        """Every agent of the run has stopped. Says where the run stands, and never fails the work it sums up."""
        if self._model is None:
            return
        plan, _ = self.read(run_id, company_id)
        summary = summarize(self._model, views, sum(item.requirements for item in plan.skipped) if plan else 0)
        self._keep(lambda: self._saved.save_summary(run_id, company_id, summary.model_dump(mode="json", by_alias=True)))
        self._record(run_id, company_id, ORCHESTRATOR, EventKind.SUMMARY, {"fallback": summary.fallback})

    def read(self, run_id: UUID, company_id: UUID) -> tuple[Plan | None, Summary | None]:
        if self._model is None:
            return None, None
        plan, summary = self._saved.find(run_id, company_id)
        return (Plan.model_validate(plan) if plan else None, Summary.model_validate(summary) if summary else None)

    def _keep(self, save: Callable[[], None]) -> None:
        try:
            save()
        except DatabaseError as error:
            LOG.warning("Could not save a decision of the orchestrator: %s", type(error).__name__)


def briefed(state: TaskState, plan: Plan | None) -> TaskState:
    """The first state of an agent with what the orchestrator asked of it, read like a note of the company."""
    brief = next((item.brief for item in plan.assigned if item.agent == state.agent), "") if plan else ""
    if not brief:
        return state
    return state.model_copy(update={"notes": [*state.notes, text("ORCHESTRATOR_NOTE", detail=brief)]})
