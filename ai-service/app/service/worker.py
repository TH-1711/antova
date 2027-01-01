"""The one loop every agent runs: collect, write, check, review, wait for the user."""

from collections.abc import Callable, Mapping
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Any
from zoneinfo import ZoneInfo

from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import interrupt
from pydantic import JsonValue, TypeAdapter

from app.agents.agent import Agent, Ask, McpTool, RemoteTools, Task, Tool, tool_name
from app.drafts.agent import allowed_questions
from app.drafts.schemas import (
    AgentOutput,
    AgentTask,
    AskingOutput,
    Brief,
    NumberedContext,
    NumberedRequirement,
    PreviousDraft,
    PreviousIssue,
)
from app.core.text import without_hidden
from app.model.problem import Problem, ProblemCode
from app.model.run import Answered, ReplyAction, TaskState, TaskStatus, problem_text
from app.reviews.schemas import ReviewOutput, ReviewTask
from app.shared import BidContext, Citation

MAX_FIXES = 2
# Counted from one hand-over to the next draft, answers included. Stops a loop bug from spending money.
MAX_CALLS = 8
PROMPTS = Path(__file__).resolve().parents[1] / "prompts" / "agents"
VIETNAM = ZoneInfo("Asia/Ho_Chi_Minh")

CheckDraft = Callable[[BidContext, str, list[Citation]], list[Problem]]
Update = dict[str, Any]


class WriteTask(AgentTask):
    """What the writer gets: the numbered bid, the brief, what the tools found and what the user answered."""

    tool_results: dict[str, JsonValue]
    answers: list[Answered]


@dataclass(frozen=True)
class Kit:
    """What the steps need. Prompts are read once, so a missing file fails at startup."""

    agents: Mapping[str, Agent]
    prompts: Mapping[str, str]
    ask: Ask
    check_draft: CheckDraft
    # The gateway to MCP servers. None in mock mode: a tool of a server then gives its sample.
    remote: RemoteTools | None = None


class ReviewWithAnswers(ReviewTask):
    """The reviewer sees the same answers as the writer, or it would take "yes" turned into a sentence for invented."""

    answers: list[Answered]


def make_kit(
    agents: Mapping[str, Agent], ask: Ask, check_draft: CheckDraft, remote: RemoteTools | None = None,
) -> Kit:
    names = {"_rules.md", "_revise.md", "_ask.md", "_review.md", *(agent.prompt for agent in agents.values())}
    prompts = {name: (PROMPTS / name).read_text(encoding="utf-8").strip() for name in names}
    return Kit(agents=agents, prompts=prompts, ask=ask, check_draft=check_draft, remote=remote)


def build_worker(kit: Kit, saver: BaseCheckpointSaver) -> CompiledStateGraph:
    graph = StateGraph(TaskState)
    for step in (collect, write, check, review):
        graph.add_node(step.__name__, _step(kit, step))
    graph.add_node("wait_user", wait_user)
    graph.add_edge(START, "collect")
    graph.add_edge("collect", "write")
    graph.add_edge("write", "check")
    graph.add_conditional_edges("check", after_check, ["write", "review", "wait_user"])
    graph.add_conditional_edges("review", after_review, ["write", "wait_user"])
    graph.add_conditional_edges("wait_user", after_user, ["collect", END])
    return graph.compile(checkpointer=saver)


def _step(kit: Kit, step: Callable[[Kit, TaskState], Update]) -> Callable[[TaskState], Update]:
    def run(state: TaskState) -> Update:
        return to_json(step(kit, state))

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
    )
    return {"tool_results": {tool_name(tool): _run_tool(kit, agent, tool, task) for tool in agent.tools}}


def _run_tool(kit: Kit, agent: Agent, tool: Tool, task: Task) -> JsonValue:
    """A tool of this service runs here. A tool of an MCP server goes through the gateway, or gives its sample."""
    if not isinstance(tool, McpTool):
        return tool(task)
    if kit.remote is None:
        return tool.sample
    return kit.remote.call(agent.name, tool.server, tool.tool, tool.arguments(task))


def write(kit: Kit, state: TaskState) -> Update:
    agent = kit.agents[state.agent]
    # One round of questions per draft, and only before the first fix.
    can_ask = not state.asked and state.writes == 0
    data = WriteTask(
        kind=agent.section,
        context=_numbered(state.context),
        brief=Brief(preferences=state.notes, can_ask=can_ask, previous=_previous(state)),
        tool_results=state.tool_results,
        answers=state.answers,
    )
    output = kit.ask(agent.level, _instructions(kit, agent, data.brief), data, AskingOutput if can_ask else AgentOutput)
    asked = output.missing if isinstance(output, AskingOutput) else []
    return {
        "content": output.content,
        "citations": _citations(output.used_requirements, state.context),
        "questions": allowed_questions(agent.section, asked, state.context),
        "writes": state.writes + 1,
        "calls": state.calls + 1,
    }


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
    return {"problems": [*state.problems, *notes], "calls": state.calls + 1}


def wait_user(state: TaskState) -> Update:
    """Stops here. The reply is saved from outside as the result of this step, see reply_task."""
    interrupt(TaskStatus.WAITING_USER.value)
    return {}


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


def _instructions(kit: Kit, agent: Agent, brief: Brief) -> str:
    parts = [kit.prompts[agent.prompt], kit.prompts["_rules.md"]]
    if brief.previous:
        parts.append(kit.prompts["_revise.md"])
    if brief.can_ask:
        parts.append(kit.prompts["_ask.md"].format(kinds=", ".join(agent.facts)))
    return "\n\n".join(parts)


def _previous(state: TaskState) -> PreviousDraft | None:
    if state.content is None:
        return None
    issues = [PreviousIssue(level=problem.level, text=problem_text(problem)) for problem in state.problems]
    return PreviousDraft(content=state.content, issues=issues, note=state.note)


def _numbered(context: BidContext) -> NumberedContext:
    requirements = [
        NumberedRequirement(number=number, **requirement.model_dump())
        for number, requirement in enumerate(context.requirements, 1)
    ]
    return NumberedContext(tender=context.tender, requirements=requirements, capabilities=context.capabilities)


def _citations(used: list[int], context: BidContext) -> list[Citation]:
    """Pages and quotes come from the requirements, so the model has no room to invent them."""
    return [
        Citation(page=requirement.page, quote=requirement.quote)
        for number, requirement in enumerate(context.requirements, 1)
        if number in used
    ]
