"""The orchestrator agent. A model decides how the departments should work and says where a run stands.

Code keeps what must not depend on a model: every requirement is given to a department, a brief that must not
reach an agent is dropped, a summary names only figures of the run, and when the model fails the run goes on
by the fixed rule. The orchestrator cannot approve a draft and cannot change a verdict of the scorer.
"""

import logging
from collections.abc import Mapping, Sequence
from pathlib import Path

from app.agents.agent import Agent
from app.agents.consult import figures, owner_of
from app.core.deadline import TooSlow, run_within
from app.core.text import text
from app.errors import ModelError, ModelTimeout
from app.llm.client import Llm
from app.drafts.schemas import MissingInfo
from app.model.orchestration import (
    MAX_BRIEF, AgentStanding, Assignment, Plan, PlannedAgent, PlannedRequirement, PlanOutput, PlanTask, Route,
    RouteAction, Routed, RouteOutput, RoutedNeed, RouteTask, Skip, Summary, SummaryOutput, SummaryTask,
)
from app.model.run import Interaction, TaskStatus, TaskView, Work
from app.service.bid_price import mentions_bid_price
from app.service.injection import has_instruction
from app.service.score_request import score_request

LOG = logging.getLogger(__name__)
PROMPTS = Path(__file__).resolve().parents[1] / "prompts" / "agents"
# Planning happens inside the request that opens a run, which the backend waits for.
PLAN_SECONDS = 20.0
SUMMARY_SECONDS = 20.0
# Routing happens inside the work of an agent, before it asks anybody.
ROUTE_SECONDS = 20.0
FAILED = (ModelError, ModelTimeout, TooSlow)


def make_plan(model: Llm, agents: Mapping[str, Agent], work: Work, requested: Sequence[str]) -> Plan:
    """Who works on this run and how. Falls back to the fixed rule when the model cannot plan."""
    task = _plan_task(agents, work, requested)
    counts = {planned.agent: len(planned.requirements) for planned in task.agents}
    guide = (PROMPTS / "orchestrator.md").read_text(encoding="utf-8").strip()
    try:
        output = run_within(PLAN_SECONDS, lambda: model.ask(guide, task, PlanOutput))
    except FAILED as error:
        LOG.warning("The orchestrator could not plan: %s", type(error).__name__)
        return checked_plan(PlanOutput(), requested, counts, fallback=True)
    return checked_plan(output, requested, counts)


def checked_plan(
    output: PlanOutput, requested: Sequence[str], counts: Mapping[str, int], fallback: bool = False,
) -> Plan:
    """What of the model's plan is carried out. Among the departments that have requirements the model decides
    who works, and it must say why it leaves one out. A department with no requirement never works, and a plan
    that leaves nobody working is replaced by the fixed rule."""
    briefs = {item.agent: item.brief for item in output.assign}
    reasons = {item.agent: item.reason.strip()[:MAX_BRIEF] for item in output.skip}
    any_work = any(counts.get(agent, 0) for agent in requested)
    plan = Plan(assigned=[], skipped=[], fallback=fallback)
    for agent in requested:
        owned = counts.get(agent, 0)
        left_out = bool(reasons.get(agent)) and agent not in briefs
        if not any_work or (owned and not left_out):
            plan.assigned.append(Assignment(agent=agent, brief=_safe_brief(briefs.get(agent, ""))))
        else:
            plan.skipped.append(Skip(agent=agent, reason=reasons.get(agent) or text("PLAN_NO_WORK"), requirements=owned))
    if not plan.assigned:
        return checked_plan(PlanOutput(), requested, counts, fallback=True)
    return plan


def route_needs(
    model: Llm, agents: Mapping[str, Agent], asker: str, needs: Sequence[MissingInfo], held: Mapping[str, int],
) -> list[Routed]:
    """Where each question of an agent goes. Falls back to the table of owners when the model cannot say."""
    task = RouteTask(asker=asker, needs=[
        RoutedNeed(
            kind=need.capability_kind, owner=owner_of(agents, asker, need.capability_kind) or "",
            # The question was written by a model from the tender. One that gives orders is not passed on.
            question="" if has_instruction(need.question) else need.question, facts=held.get(need.capability_kind, 0),
        )
        for need in needs
    ])
    guide = (PROMPTS / "_route.md").read_text(encoding="utf-8").strip()
    try:
        output = run_within(ROUTE_SECONDS, lambda: model.ask(guide, task, RouteOutput))
    except FAILED as error:
        LOG.warning("The orchestrator could not route: %s", type(error).__name__)
        output = RouteOutput()
    return checked_routes(output, task, agents)


def checked_routes(output: RouteOutput, task: RouteTask, agents: Mapping[str, Agent]) -> list[Routed]:
    """One decision for each need, in the order of the needs. The model chooses between the department that
    holds the data and the user. Anything else it names is replaced by that department."""
    chosen: dict[str, Route] = {}
    for route in output.routes:
        chosen.setdefault(route.kind, route)
    made = []
    for need in task.needs:
        route = chosen.get(need.kind)
        if route and route.action == RouteAction.ASK_USER:
            made.append(Routed(kind=need.kind, action=route.action, reason=route.reason.strip()[:MAX_BRIEF]))
        elif route and route.to == need.owner and need.owner in agents and need.kind in agents[need.owner].facts:
            made.append(Routed(kind=need.kind, action=route.action, to=need.owner, reason=route.reason.strip()[:MAX_BRIEF]))
        else:
            made.append(Routed(kind=need.kind, action=RouteAction.CONSULT, to=need.owner, fallback=True))
    return made


def summarize(model: Llm, views: Sequence[TaskView], left_out: int = 0) -> Summary:
    """Where the run stands, for the user. Falls back to words built from the state when the model cannot say."""
    task = _summary_task(views).model_copy(update={"left_out": left_out})
    guide = (PROMPTS / "_summary.md").read_text(encoding="utf-8").strip()
    try:
        output = run_within(SUMMARY_SECONDS, lambda: model.ask(guide, task, SummaryOutput))
    except Exception as error:
        # Not only a model that fails: without words for this round the user would keep reading those of the last one.
        LOG.warning("The orchestrator could not sum up: %s", type(error).__name__)
        return _rule_summary(task)
    return checked_summary(output, task)


def checked_summary(output: SummaryOutput, task: SummaryTask) -> Summary:
    """A summary counts only when every figure in it is a figure of the run."""
    said = " ".join([output.text, *output.next_steps])
    known = figures(task.model_dump_json(by_alias=True))
    if not output.text.strip() or not figures(said) <= known or has_instruction(said):
        return _rule_summary(task)
    return Summary(text=output.text.strip(), next_steps=[step.strip() for step in output.next_steps if step.strip()])


def _safe_brief(brief: str) -> str:
    """A brief goes into the prompt of another agent, like a note of the user, so it passes the same checks."""
    brief = brief.strip()
    return "" if mentions_bid_price(brief) or has_instruction(brief) else brief[:MAX_BRIEF]


def _plan_task(agents: Mapping[str, Agent], work: Work, requested: Sequence[str]) -> PlanTask:
    verdicts = {row.requirement_id: row.status.value for row in score_request(work.score).results} if work.score else {}
    planned = []
    for name in requested:
        agent = agents[name]
        owned = [requirement for requirement in work.requirements if requirement.group in agent.groups]
        facts: dict[str, int] = {}
        for fact in work.facts:
            if fact.kind in agent.facts:
                facts[fact.kind] = facts.get(fact.kind, 0) + 1
        lines = [PlannedRequirement(name=r.name, status=verdicts.get(r.id or "")) for r in owned]
        planned.append(PlannedAgent(agent=name, section=agent.section, requirements=lines, facts=facts))
    return PlanTask(agents=planned)


def _summary_task(views: Sequence[TaskView]) -> SummaryTask:
    standing = [
        AgentStanding(
            agent=view.agent, section=view.section, status=view.status.value, interaction=view.interaction.value,
            questions=len(view.questions), blockers=sum(problem.level == "BLOCKER" for problem in view.problems),
            consults=[consult.status.value for consult in view.consults], error=view.error.value if view.error else None,
        )
        for view in views
    ]
    waiting = [view for view in views if view.status == TaskStatus.WAITING_USER]
    return SummaryTask(
        waiting_decision=sum(view.interaction == Interaction.DECISION for view in waiting),
        waiting_answer=sum(view.interaction == Interaction.ANSWER for view in waiting),
        done=sum(view.status == TaskStatus.DONE for view in views),
        failed=sum(view.status == TaskStatus.FAILED for view in views),
        agents=standing,
    )


def _rule_summary(task: SummaryTask) -> Summary:
    words = text("SUMMARY_RULE", value=str(task.waiting_decision), found=str(task.waiting_answer),
                 wanted=str(task.done), limit=task.failed)
    return Summary(text=words, next_steps=next_steps(task), fallback=True)


def next_steps(task: SummaryTask) -> list[str]:
    """What waits for the user, read off the counts. Also what the sample model answers."""
    waiting = (("NEXT_ANSWER", task.waiting_answer), ("NEXT_DECIDE", task.waiting_decision), ("NEXT_RETRY", task.failed))
    steps = [text(code) for code, count in waiting if count]
    if task.left_out:
        steps.append(text("NEXT_LEFT_OUT", limit=task.left_out))
    return steps or [text("NEXT_NONE")]
