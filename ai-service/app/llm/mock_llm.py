"""A model that needs no key. The first draft always gets one blocker, the fixed draft gets none."""

from typing import TypeVar

from pydantic import BaseModel

from app.agents.consult import ConsultOutput, ConsultTask
from app.agents.orchestrator import next_steps
from app.core.text import TEXT, text
from app.drafts import mock as mock_drafts
from app.drafts.schemas import AgentOutput, AgentTask, AskingOutput, DraftRequest, MissingInfo, PreviousDraft
from app.model.orchestration import (
    Assignment, PlanOutput, PlanTask, Route, RouteAction, RouteOutput, RouteTask, Skip, SummaryOutput, SummaryTask,
)
from app.reviews import mock as mock_reviews
from app.reviews.schemas import CaseReviewTask, Finding, ReviewedDraft, ReviewOutput, ReviewRequest, ReviewTask

T = TypeVar("T", bound=BaseModel)


class MockLlm:
    """Fits the Llm protocol, so it can also stand last in a fallback list."""

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        if isinstance(data, AgentTask):
            return output.model_validate(_write(data, output).model_dump())
        if isinstance(data, ReviewTask):
            return output.model_validate(_review(data).model_dump())
        if isinstance(data, CaseReviewTask):
            return output.model_validate(_repeats(data).model_dump())
        if isinstance(data, ConsultTask):
            return output.model_validate(_answer(data).model_dump())
        if isinstance(data, PlanTask):
            return output.model_validate(_plan(data).model_dump())
        if isinstance(data, RouteTask):
            return output.model_validate(_route(data).model_dump())
        if isinstance(data, SummaryTask):
            return output.model_validate(_summary(data).model_dump())
        raise TypeError(f"The mock model has no reply for {type(data).__name__}")


def _write(task: AgentTask, output: type[BaseModel]) -> AgentOutput:
    brief = task.brief
    if brief.previous and not brief.previous.note:
        # The mock writes the note into the draft. Without one it writes a count, a number with no source.
        previous = PreviousDraft(**brief.previous.model_dump() | {"note": text("MOCK_NOTE")})
        brief = brief.model_copy(update={"previous": previous})
    draft = mock_drafts.draft_with_brief(DraftRequest(kind=task.kind, context=task.context, brief=brief), brief)
    used = [requirement.number for requirement in task.context.requirements]
    content = "\n".join([draft.content, *(text("MOCK_UNMET", detail=name) for name in _unmet(task))])
    if output is AskingOutput:
        missing = [*draft.missing, *_needs(task)]
        return AskingOutput(content=content, used_requirements=used, missing=missing)
    return AgentOutput(content=content, used_requirements=used)


def _needs(task: AgentTask) -> list[MissingInfo]:
    """GIẢ LẬP: a requirement that names what another department keeps, such as a contract, makes the sample
    writer ask for that kind of data, unless it already has some."""
    have = {fact.kind for fact in task.context.capabilities}
    needs = []
    for kind in getattr(task, "other_kinds", []):
        word = TEXT.get(f"MOCK_NEED_{kind}")
        named = [r for r in task.context.requirements if word and word in f"{r.name} {r.condition}".lower()]
        if named and kind not in have:
            question = f"[Mẫu] Cần dữ liệu {word} cho: {named[0].name}"[:500]
            needs.append(MissingInfo(capability_kind=kind, question=question, page=named[0].page))
    return needs


def _answer(task: ConsultTask) -> ConsultOutput:
    """GIẢ LẬP: answers with the facts it was given, word for word, or says it has none."""
    if not task.facts:
        return ConsultOutput(found=False)
    lines = [" ".join(filter(None, [fact.name, fact.detail, str(fact.amount or "")])) for fact in task.facts]
    used = [fact.name for fact in task.facts]
    return ConsultOutput(found=True, answer=("[Mẫu] " + "; ".join(lines))[:1000], used_facts=used)


def _plan(task: PlanTask) -> PlanOutput:
    """Gives work to every department that has requirements, and warns the ones the scorer found short."""
    plan = PlanOutput()
    for agent in task.agents:
        if not agent.requirements:
            plan.skip.append(Skip(agent=agent.agent, reason=text("MOCK_PLAN_SKIP")))
            continue
        unmet = any(requirement.status == "khong_dat" for requirement in agent.requirements)
        plan.assign.append(Assignment(agent=agent.agent, brief=text("MOCK_PLAN_UNMET") if unmet else ""))
    return plan


def _route(task: RouteTask) -> RouteOutput:
    """To the department that holds the data when the company has any of that kind, else straight to the user."""
    return RouteOutput(routes=[
        Route(kind=need.kind, action=RouteAction.CONSULT, to=need.owner, reason=text("MOCK_ROUTE_CONSULT"))
        if need.facts else Route(kind=need.kind, action=RouteAction.ASK_USER, reason=text("MOCK_ROUTE_USER"))
        for need in task.needs
    ])


def _summary(task: SummaryTask) -> SummaryOutput:
    words = text("MOCK_SUMMARY", value=str(task.waiting_decision), found=str(task.waiting_answer),
                 wanted=str(task.done), limit=task.failed)
    return SummaryOutput(text=words, next_steps=next_steps(task))


def _unmet(task: AgentTask) -> list[str]:
    """Names of the requirements the scorer failed. The sample draft marks them, so the path from a failed line
    to a rewritten draft can be followed without a model."""
    results = getattr(task, "tool_results", {}).get("score_results") or {}
    failed = {row["number"] for row in results.get("results", []) if row["status"] == "khong_dat"}
    return [requirement.name for requirement in task.context.requirements if requirement.number in failed]


def _review(task: ReviewTask) -> ReviewOutput:
    draft = ReviewedDraft(content=task.draft)
    return ReviewOutput(issues=mock_reviews.find(ReviewRequest(kind=task.kind, context=task.context, draft=draft)))


def _repeats(task: CaseReviewTask) -> ReviewOutput:
    """GIẢ LẬP: always points at the first old case, so the way of a hint to the user can be followed."""
    hint = Finding(level="SUGGESTION", text=text("MOCK_LOSS_CASE"), loss_case_id=task.loss_cases[0].id)
    return ReviewOutput(issues=[hint])
