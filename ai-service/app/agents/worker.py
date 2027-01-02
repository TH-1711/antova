"""The one loop every agent runs: collect, write, check, review, wait for the user."""

import time
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Annotated, Any
from zoneinfo import ZoneInfo

from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import interrupt
from pydantic import Field, JsonValue, TypeAdapter

from app.agents.agent import Agent, Ask, McpTool, RemoteTools, Task, Tool, tool_name
from app.agents.consult import foreign_needs, other_kinds, owner_of
from app.agents.lessons import FOR_WRITER, for_reviewer, repeated_faults
from app.drafts.agent import allowed_questions, citations, numbered
from app.drafts.schemas import (
    AgentOutput,
    AgentTask,
    AskingOutput,
    Brief,
    MissingInfo,
    PreviousDraft,
    PreviousIssue,
)
from app.core.labels import Label
from app.core.text import text, without_hidden
from app.model.event import ORCHESTRATOR, USER, EventKind
from app.model.orchestration import RouteAction, Routed
from app.model.problem import Problem, ProblemCode
from app.model.run import (
    Answered, Consult, ConsultStatus, Lesson, ReplyAction, TaskState, TaskStatus, problem_text,
)
from app.reviews.schemas import CaseReviewTask, ReviewOutput, ReviewTask
from app.shared import BidContext, Capability, Citation

MAX_FIXES = 2
# Counted from one hand-over to the next draft, answers included. Stops a loop bug from spending money.
MAX_CALLS = 8
# A colleague answers with a model call, which takes longer than a lookup.
CONSULT_SECONDS = 40.0
# The server of this service where an agent answers for the data it owns, see app/mcp/team_server.py.
TEAM_SERVER, ASK_DEPARTMENT = "team", "ask_department"
PROMPTS = Path(__file__).resolve().parents[1] / "prompts" / "agents"
VIETNAM = ZoneInfo("Asia/Ho_Chi_Minh")

CheckDraft = Callable[[BidContext, str, list[Citation]], list[Problem]]
# Asker, what it lacks, how many items of each kind the company has: one decision for each thing lacked.
Router = Callable[[str, Sequence[MissingInfo], Mapping[str, int]], list[Routed]]
Update = dict[str, Any]


class WriteTask(AgentTask):
    """What the writer gets: the numbered bid, the brief, what the tools found and what the user answered."""

    tool_results: Annotated[dict[str, JsonValue], Label.COMPANY]
    answers: list[Answered]
    # Kinds of data a colleague owns and may be asked about. Empty when agents cannot ask each other.
    other_kinds: Annotated[list[str], Label.COMPANY] = []
    # What to do differently from a bid that was lost. Left out of the JSON when there is none.
    lessons: list[Lesson] = Field(default=[], exclude_if=lambda lessons: not lessons)


Emit = Callable[[str, EventKind, dict[str, JsonValue]], None]


def _no_log(actor: str, kind: EventKind, data: dict[str, JsonValue]) -> None:
    """For a team that runs without a run service, such as an agent tried out on sample data."""


@dataclass(frozen=True)
class Kit:
    """What the steps need. Prompts are read once, so a missing file fails at startup."""

    agents: Mapping[str, Agent]
    prompts: Mapping[str, str]
    ask: Ask
    check_draft: CheckDraft
    # The gateway to MCP servers. None in mock mode: a tool of a server then gives its sample.
    remote: RemoteTools | None = None
    # Writes a line of the log of the run: actor, what happened, small data. Does nothing when nobody keeps a log.
    emit: Emit = _no_log
    # The gateway to the agents of this team, for a question to the one that owns some data. None: nobody to ask.
    colleagues: RemoteTools | None = None
    # The orchestrator agent decides where a question about another department's data goes. None: the owner.
    route: Router | None = None


class ReviewWithAnswers(ReviewTask):
    """The reviewer sees the same answers as the writer, or it would take "yes" turned into a sentence for invented."""

    answers: list[Answered]


def make_kit(
    agents: Mapping[str, Agent], ask: Ask, check_draft: CheckDraft, remote: RemoteTools | None = None,
    emit: Emit | None = None, colleagues: RemoteTools | None = None, route: Router | None = None,
) -> Kit:
    names = {"_rules.md", "_revise.md", "_ask.md", "_ask_others.md", "_review.md", "_review_cases.md", "_lessons.md"}
    names |= {agent.prompt for agent in agents.values()}
    prompts = {name: (PROMPTS / name).read_text(encoding="utf-8").strip() for name in names}
    return Kit(agents=agents, prompts=prompts, ask=ask, check_draft=check_draft, remote=remote,
               emit=emit or _no_log, colleagues=colleagues, route=route)


def build_worker(kit: Kit, saver: BaseCheckpointSaver) -> CompiledStateGraph:
    graph = StateGraph(TaskState)
    for step in (collect, write, consult, check, review):
        graph.add_node(step.__name__, _step(kit, step))
    graph.add_node("wait_user", wait_user)
    graph.add_edge(START, "collect")
    graph.add_edge("collect", "write")
    graph.add_conditional_edges("write", after_write, ["consult", "check"])
    graph.add_conditional_edges("consult", after_consult, ["write", "check"])
    graph.add_conditional_edges("check", after_check, ["write", "review", "wait_user"])
    graph.add_conditional_edges("review", after_review, ["write", "wait_user"])
    graph.add_conditional_edges("wait_user", after_user, ["collect", END])
    return graph.compile(checkpointer=saver)


def _step(kit: Kit, step: Callable[[Kit, TaskState], Update]) -> Callable[[TaskState], Update]:
    name = step.__name__.upper()

    def run(state: TaskState) -> Update:
        """A step that breaks leaves its start in the log and no end, which is what happened."""
        started = time.monotonic()
        kit.emit(state.agent, EventKind.STEP_STARTED, {"step": name})
        update = to_json(step(kit, state))
        kit.emit(state.agent, EventKind.STEP_FINISHED, {"step": name, "ms": _ms_since(started)})
        return update

    return run


def to_json(update: Update) -> Update:
    """Plain JSON, so saved work still opens after a class is renamed."""
    return without_hidden(TypeAdapter(Update).dump_python(update, mode="json"))


def collect(kit: Kit, state: TaskState) -> Update:
    agent = kit.agents[state.agent]
    task = Task(
        tender=state.context.tender,
        requirements=tuple(state.context.requirements),
        facts=tuple(state.context.capabilities),
        fact_kinds=agent.facts,
        today=datetime.now(VIETNAM).date(),
        requirement_ids=tuple(state.requirement_ids),
        score=state.score,
    )
    return {"tool_results": {tool_name(tool): _run_tool(kit, agent, tool, task) for tool in agent.tools}}


def _run_tool(kit: Kit, agent: Agent, tool: Tool, task: Task) -> JsonValue:
    """Runs one tool and writes down which one, how it ended and how long it took. Never what it returned."""
    started = time.monotonic()
    result = _result_of(kit, agent, tool, task)
    failed = result.get("error") if isinstance(tool, McpTool) and isinstance(result, dict) else None
    server = {"server": tool.server} if isinstance(tool, McpTool) else {}
    outcome = str(failed) if failed else "ok"
    kit.emit(agent.name, EventKind.TOOL_CALLED,
             {"tool": tool_name(tool), **server, "outcome": outcome, "ms": _ms_since(started)})
    return result


def _result_of(kit: Kit, agent: Agent, tool: Tool, task: Task) -> JsonValue:
    """A tool of this service runs here. A tool of an MCP server goes through the gateway, or gives its sample."""
    if not isinstance(tool, McpTool):
        return tool(task)
    if kit.remote is None:
        return tool.sample
    return kit.remote.call(agent.name, tool.server, tool.tool, tool.arguments(task))


def _ms_since(started: float) -> int:
    return int((time.monotonic() - started) * 1000)


def write(kit: Kit, state: TaskState) -> Update:
    agent = kit.agents[state.agent]
    # One round of questions per draft, and only before the first fix.
    can_ask = not state.asked and state.writes == 0
    others = other_kinds(kit.agents, agent.name) if kit.colleagues and can_ask else []
    data = WriteTask(
        kind=agent.section,
        context=numbered(state.context),
        brief=Brief(preferences=state.notes, can_ask=can_ask, previous=_previous(state)),
        tool_results=state.tool_results,
        answers=state.answers,
        other_kinds=others,
        lessons=state.lessons,
    )
    instructions = _instructions(kit, agent, data)
    output = kit.ask(agent.level, instructions, data, AskingOutput if can_ask else AgentOutput)
    asked = output.missing if isinstance(output, AskingOutput) else []
    return {
        "content": output.content,
        "citations": citations(output.used_requirements, state.context),
        # A rewrite after a colleague answered may not ask again, and keeps what is still open for the user.
        "questions": allowed_questions(agent.section, asked, state.context) if can_ask else state.questions,
        "needs": foreign_needs(kit.agents, agent.name, asked) if others else [],
        "rewrite": False,
        "writes": state.writes + 1,
        "calls": state.calls + 1,
    }


def consult(kit: Kit, state: TaskState) -> Update:
    """For each kind of data the writer lacks, the question goes where the orchestrator sends it: to the department
    that holds the data, or to the user. An answer of a colleague becomes a fact of this agent, named after the
    department it came from. What no colleague answered goes to the user."""
    context, questions, asked = state.context, list(state.questions), list(state.consults)
    for need, routed in zip(state.needs, _routes(kit, state), strict=True):
        held = _ask_colleague(kit, state, need, routed) if routed.to else _to_user(need, routed)
        asked.append(held)
        if held.status == ConsultStatus.ANSWERED:
            name = text("CONSULT_ANSWER", detail=text(f"ACTOR_{held.to.upper()}"))
            fact = Capability(kind=held.kind, name=name, detail=held.answer)
            context = context.model_copy(update={"capabilities": [*context.capabilities, fact]})
        else:
            questions.append(need)
    new = asked[len(state.consults):]
    return {
        "context": context, "questions": questions, "consults": asked, "needs": [],
        "rewrite": any(held.status == ConsultStatus.ANSWERED for held in new),
        # A question sent straight to the user cost no model call of a colleague.
        "calls": state.calls + sum(held.status != ConsultStatus.TO_USER for held in new),
    }


def _routes(kit: Kit, state: TaskState) -> list[Routed]:
    """Where each need goes, one decision for each. Without an orchestrator: to the department that holds the data."""
    if kit.route is None:
        owners = [owner_of(kit.agents, state.agent, need.capability_kind) for need in state.needs]
        return [
            Routed(kind=need.capability_kind, action=RouteAction.CONSULT, to=owner)
            for need, owner in zip(state.needs, owners, strict=True)
        ]
    routes = kit.route(state.agent, state.needs, {kind: len(facts) for kind, facts in state.peer_facts.items()})
    for routed in routes:
        data: dict[str, JsonValue] = {
            "from": state.agent, "kind": routed.kind, "to": routed.to or USER, "fallback": routed.fallback}
        kit.emit(ORCHESTRATOR, EventKind.ROUTE, data)
    return routes


def _to_user(need: MissingInfo, routed: Routed) -> Consult:
    return Consult(to=USER, kind=need.capability_kind, question=need.question, status=ConsultStatus.TO_USER,
                   reason=routed.reason)


def _ask_colleague(kit: Kit, state: TaskState, need: MissingInfo, routed: Routed) -> Consult:
    """One question through the gateway, so the answer passes the same limits and filters as any tool result."""
    kind, to = need.capability_kind, routed.to
    assert kit.colleagues is not None and to is not None
    facts = [fact.model_dump(mode="json", by_alias=True) for fact in state.peer_facts.get(kind, [])]
    kit.emit(state.agent, EventKind.CONSULT_ASKED, {"to": to, "kind": kind})
    arguments: dict[str, JsonValue] = {"to": to, "kind": kind, "question": need.question, "facts": facts}
    reply = kit.colleagues.call(state.agent, TEAM_SERVER, ASK_DEPARTMENT, arguments, CONSULT_SECONDS)
    held = Consult(to=to, kind=kind, question=need.question, status=ConsultStatus.FAILED, reason=routed.reason)
    if isinstance(reply, dict) and "error" not in reply:
        found = reply.get("found") is True
        status = ConsultStatus.ANSWERED if found else ConsultStatus.NO_DATA
        held = held.model_copy(update={"status": status, "answer": str(reply.get("answer") or "") if found else ""})
    kit.emit(to, EventKind.CONSULT_ANSWERED, {"from": state.agent, "kind": kind, "status": held.status.value})
    return held


def check(kit: Kit, state: TaskState) -> Update:
    """Code only, so a draft with false sources never costs a review call."""
    return {"problems": kit.check_draft(state.context, state.content or "", state.citations)}


def review(kit: Kit, state: TaskState) -> Update:
    data = ReviewWithAnswers(
        kind=kit.agents[state.agent].section, context=state.context, draft=state.content or "", loss_cases=[],
        answers=state.answers,
    )
    found = kit.ask("smart", kit.prompts["_review.md"], data, ReviewOutput).issues
    pages = {requirement.page for requirement in state.context.requirements}
    notes = [
        Problem(code=ProblemCode.REVIEWER_NOTE, level=issue.level, page=issue.page, detail=issue.text)
        for issue in found
        if issue.page is None or issue.page in pages
    ]
    if not state.loss_cases:
        return {"problems": [*state.problems, *notes], "calls": state.calls + 1}
    return {"problems": [*state.problems, *notes, *_review_cases(kit, state)], "calls": state.calls + 2}


def _review_cases(kit: Kit, state: TaskState) -> list[Problem]:
    """Whether the draft repeats what lost a bid before. A question of its own: asked together with the general
    review, the old cases drew a real model away from plain faults of the draft."""
    data = CaseReviewTask(
        kind=kit.agents[state.agent].section, context=state.context, draft=state.content or "",
        loss_cases=for_reviewer(state.loss_cases),
    )
    return repeated_faults(kit.ask("smart", kit.prompts["_review_cases.md"], data, ReviewOutput).issues, state)


def wait_user(state: TaskState) -> Update:
    """Stops here. The reply is saved from outside as the result of this step, see reply_task."""
    interrupt(TaskStatus.WAITING_USER.value)
    return {}


def after_write(state: TaskState) -> str:
    return "consult" if state.needs else "check"


def after_consult(state: TaskState) -> str:
    """With an answer the draft is written once more. That write cannot ask, so this never loops."""
    return "write" if state.rewrite and state.calls < MAX_CALLS else "check"


def after_check(state: TaskState) -> str:
    # New facts are on the way, so fixing or reviewing now would waste calls.
    if state.questions or state.calls >= MAX_CALLS:
        return "wait_user"
    if _has_blocker(state):
        return "write" if state.writes <= MAX_FIXES else "wait_user"
    return "review"


def after_review(state: TaskState) -> str:
    can_fix = state.writes <= MAX_FIXES and state.calls < MAX_CALLS
    return "write" if _has_blocker(state) and can_fix else "wait_user"


def after_user(state: TaskState) -> str:
    """Tools run again: a paper may have expired while the draft was waiting."""
    return END if state.action == ReplyAction.APPROVE else "collect"


def _has_blocker(state: TaskState) -> bool:
    return any(problem.level == "BLOCKER" for problem in state.problems)


def _instructions(kit: Kit, agent: Agent, data: WriteTask) -> str:
    parts = [kit.prompts[agent.prompt], kit.prompts["_rules.md"]]
    if data.lessons:
        parts.append(kit.prompts["_lessons.md"])
    if data.brief.previous:
        parts.append(kit.prompts["_revise.md"])
    if data.brief.can_ask:
        parts.append(kit.prompts["_ask.md"].format(kinds=", ".join(agent.facts)))
    if data.other_kinds:
        parts.append(kit.prompts["_ask_others.md"].format(kinds=", ".join(data.other_kinds)))
    return "\n\n".join(parts)


def _previous(state: TaskState) -> PreviousDraft | None:
    if state.content is None:
        return None
    issues = [issue for problem in state.problems if (issue := _for_writer(state, problem))]
    return PreviousDraft(content=state.content, issues=issues, note=state.note)


def _for_writer(state: TaskState, problem: Problem) -> PreviousIssue | None:
    """What the reviewer wrote about an old lost bid may name it or quote its figures. The writer gets the lesson in
    its place, and nothing when writing cannot fix it. The user still sees the note with the case."""
    if problem.loss_case is None:
        return PreviousIssue(level=problem.level, text=problem_text(problem))
    case = next((one for one in state.loss_cases if one.id == problem.loss_case.id), None)
    if case is None or case.cause not in FOR_WRITER:
        return None
    return PreviousIssue(level=problem.level, text=text("LESSON_MISSED", page=problem.page or "?", detail=case.lesson))
