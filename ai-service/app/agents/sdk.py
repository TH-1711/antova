"""Everything needed to declare agents and run them. A task is one agent's work, saved under its thread_id.

start_task and reply_task only check and save, so they are quick and nothing is lost once they return.
run_task does the work and can be called again after a crash: it goes on from the last saved step.
"""

import json
import re
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass
from pathlib import Path
from typing import Any

from langchain_core.runnables import RunnableConfig
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.graph import START
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import StateSnapshot
from langsmith import tracing_context

from app.agents.agent import Agent, Ask, Level, McpTool, RemoteTools, Task, tool_name
from app.agents.lessons import cases_for, lessons_for
from app.agents.worker import (
    ASK_DEPARTMENT, TEAM_SERVER, CheckDraft, Emit, Router, build_worker, make_kit, to_json,
)
from app.core.text import text
from app.drafts.agent import OWNED
from app.llm.mock_llm import MockLlm
from app.model.problem import Problem, ProblemCode
from app.model.run import (
    Answered, ReplyAction, RunError, RunErrorCode, RunRequirement, Step, TaskState, TaskStatus, TaskView, UserReply,
    Work,
)
from app.shared import BidContext, Capability, SourcedRequirement

__all__ = [
    "Agent", "McpTool", "Task", "Team", "WorkLost", "check_agent", "check_reply", "check_work", "forget_task", "make_team",
    "read_task", "reply_task", "run_task", "save_task", "start_task",
]


class WorkLost(Exception):
    """Nothing is saved for this task, for example after an older backup was restored."""


CheckInput = Callable[[BidContext, list[str]], list[Problem]]
SAMPLE = Path(__file__).with_name("sample.json")
NAME = re.compile(r"[a-z][a-z0-9_]*")


@dataclass(frozen=True)
class Team:
    agents: Mapping[str, Agent]
    worker: CompiledStateGraph
    saver: BaseCheckpointSaver
    check_input: CheckInput


def make_team(
    agents: Sequence[Agent], ask: Ask, saver: BaseCheckpointSaver, check_input: CheckInput, check_draft: CheckDraft,
    remote: RemoteTools | None = None, emit: Emit | None = None, colleagues: RemoteTools | None = None,
    route: Router | None = None,
) -> Team:
    """remote is the gateway to MCP servers. Without it a tool of a server gives its sample and nothing goes out.

    emit writes the log of the run. Without it nothing is written down.
    colleagues is the gateway to the agents of this team. Without it no agent can ask another.
    route is the orchestrator deciding where such a question goes. Without it the question goes to the owner.
    """
    by_name = {agent.name: agent for agent in agents}
    if len(by_name) != len(agents):
        raise ValueError("Two agents share a name")
    for agent in agents:
        _check_declaration(agent)
        for tool in agent.tools:
            if remote is not None and isinstance(tool, McpTool):
                # Raises when the server is not configured, so a wrong declaration stops the service at start.
                remote.attach(agent.name, tool.server, tool.tool)
        if colleagues is not None:
            colleagues.attach(agent.name, TEAM_SERVER, ASK_DEPARTMENT)
    worker = build_worker(make_kit(by_name, ask, check_draft, remote, emit, colleagues, route), saver)
    return Team(agents=by_name, worker=worker, saver=saver, check_input=check_input)


def check_work(team: Team, agent: str, work: Work) -> TaskState:
    """The first state of a task. Raises RunError when the input must not reach a model."""
    if agent not in team.agents:
        raise RunError(RunErrorCode.AGENT_NOT_FOUND)
    owned = [requirement for requirement in work.requirements if requirement.group in team.agents[agent].groups]
    context = _context_for(team.agents[agent], work, owned)
    problems = _checked_input(team, context, work.notes)
    peers: dict[str, list[Capability]] = {}
    for fact in work.facts:
        if fact.kind not in team.agents[agent].facts:
            peers.setdefault(fact.kind, []).append(fact)
    ids = [requirement.id for requirement in owned]
    return TaskState(
        agent=agent, context=context, notes=work.notes, input_problems=problems,
        requirement_ids=ids, score=work.score, peer_facts=peers,
        loss_cases=cases_for(owned, ids, work.loss_cases), lessons=lessons_for(ids, work.loss_cases),
    )


def start_task(team: Team, thread_id: str, agent: str, work: Work) -> None:
    """Check and save a new task. No model call yet, that is run_task."""
    save_task(team, thread_id, check_work(team, agent, work))


def save_task(team: Team, thread_id: str, state: TaskState) -> None:
    """Save a state that check_work returned, for a caller that checks every agent before it saves any."""
    team.worker.update_state(_config(thread_id), to_json(state.model_dump()), as_node=START)


def check_reply(team: Team, thread_id: str, reply: UserReply) -> TaskState:
    """Raises RunError when this reply does not fit what the user was asked."""
    state = TaskState(**_load(team, thread_id).values)
    if reply.version != state.version:
        raise RunError(RunErrorCode.DRAFT_CHANGED)
    if reply.action == ReplyAction.APPROVE:
        _check_approval(state, reply)
    if reply.action == ReplyAction.ANSWER and not state.questions:
        raise RunError(RunErrorCode.NO_QUESTIONS)
    if reply.text:
        # The size was checked at the start. A reply is short, and refusing it would leave the user stuck.
        _checked_input(team, state.context, [reply.text], ignore=ProblemCode.INPUT_TOO_LONG)
    return state


def reply_task(team: Team, thread_id: str, reply: UserReply) -> TaskView:
    """Save the user's reply as the result of the wait_user step. run_task goes on from there."""
    if read_task(team, thread_id).status != TaskStatus.WAITING_USER:
        raise RunError(RunErrorCode.WRONG_STATE)
    update = _reply_update(check_reply(team, thread_id, reply), reply)
    team.worker.update_state(_config(thread_id), to_json(update), as_node="wait_user")
    return read_task(team, thread_id)


def run_task(team: Team, thread_id: str) -> TaskView:
    """Work until the user is needed or the draft is approved. Does nothing when that is already so."""
    if read_task(team, thread_id).status == TaskStatus.RUNNING:
        # Tracing would send the bid to LangSmith as soon as someone sets its variables.
        with tracing_context(enabled=False):
            team.worker.invoke(None, _config(thread_id), durability="sync")
    return read_task(team, thread_id)


def read_task(team: Team, thread_id: str) -> TaskView:
    saved = _load(team, thread_id)
    state = TaskState(**saved.values)
    status = _status(saved)
    return TaskView(
        agent=state.agent,
        section=team.agents[state.agent].section,
        status=status,
        step=_step(saved) if status == TaskStatus.RUNNING else None,
        version=state.version,
        draft=state.content,
        citations=state.citations,
        problems=[problem.model_dump() for problem in (*state.input_problems, *state.problems)],
        questions=state.questions,
        consults=state.consults,
    )


def forget_task(team: Team, thread_id: str) -> None:
    team.saver.delete_thread(thread_id)


def check_agent(agent: Agent) -> TaskView:
    """Try one agent on sample data with the mock model: no key, no database. Raises when it is declared wrong."""
    work = Work.model_validate(json.loads(SAMPLE.read_text(encoding="utf-8")))
    mock = MockLlm()

    def ask(level: Level, instructions: str, data: Any, output: Any) -> Any:
        return mock.ask(instructions, data, output)

    team = make_team([agent], ask, InMemorySaver(), lambda *_: [], lambda *_: [])
    start_task(team, agent.name, agent.name, work)
    return run_task(team, agent.name)


def _check_declaration(agent: Agent) -> None:
    if not NAME.fullmatch(agent.name):
        raise ValueError(f"Agent name must be snake_case: {agent.name}")
    foreign = set(agent.facts) - set(OWNED[agent.section])
    if foreign:
        raise ValueError(f"{agent.name} may not read {sorted(foreign)} for section {agent.section}")
    names = [tool_name(tool) for tool in agent.tools]
    if len(set(names)) != len(names) or not all(NAME.fullmatch(name) for name in names):
        # The name is the key of the result the writer reads, so two tools must not share one.
        raise ValueError(f"Tools of {agent.name} need snake_case names that differ: {names}")


def _context_for(agent: Agent, work: Work, owned: Sequence[RunRequirement]) -> BidContext:
    """Only the requirements and facts this agent owns."""
    return BidContext(
        tender=work.tender,
        requirements=[SourcedRequirement(**requirement.model_dump(exclude={"group", "id"})) for requirement in owned],
        capabilities=[fact for fact in work.facts if fact.kind in agent.facts],
    )


def _checked_input(
    team: Team, context: BidContext, notes: list[str], ignore: ProblemCode | None = None,
) -> list[Problem]:
    problems = [problem for problem in team.check_input(context, notes) if problem.code != ignore]
    if any(problem.level == "BLOCKER" for problem in problems):
        raise RunError(RunErrorCode.INPUT_REJECTED, problems)
    return problems


def _check_approval(state: TaskState, reply: UserReply) -> None:
    """A draft that shows the bid price is never approved. Other blockers need the user's explicit word."""
    if state.questions:
        raise RunError(RunErrorCode.QUESTIONS_OPEN)
    blockers = [problem for problem in state.problems if problem.level == "BLOCKER"]
    prices = [problem for problem in blockers if problem.code == ProblemCode.BID_PRICE_FOUND]
    if prices:
        raise RunError(RunErrorCode.BID_PRICE_IN_DRAFT, prices)
    if blockers and not reply.accept_problems:
        raise RunError(RunErrorCode.PROBLEMS_NOT_ACCEPTED, blockers)


def _reply_update(state: TaskState, reply: UserReply) -> dict[str, Any]:
    """RETURN opens a new draft and counts from zero. ANSWER goes on with the same draft and its call count."""
    if reply.action == ReplyAction.APPROVE:
        return {"action": reply.action}
    update = {"action": reply.action, "version": state.version + 1, "writes": 0, "questions": []}
    if reply.score is not None:
        # The tools run again before the rewrite, so the new verdict is the one the writer reads.
        update["score"] = reply.score
    if reply.action == ReplyAction.RETURN:
        # A new draft may ask the colleagues again, so what they said for the old one is not shown with it.
        return update | {"note": reply.text, "calls": 0, "asked": False, "consults": []}
    # An answer is company data: as a fact, its numbers have a source when the draft is checked.
    # The questions stay out of the facts, or a number that only the model came up with would count as known.
    kinds = dict.fromkeys(question.capability_kind for question in state.questions)
    facts = [Capability(kind=kind, name=text("USER_ANSWER"), detail=reply.text) for kind in kinds]
    context = state.context.model_copy(update={"capabilities": [*state.context.capabilities, *facts]})
    answered = Answered(questions=[question.question for question in state.questions], answer=reply.text)
    return update | {"context": context, "answers": [*state.answers, answered], "asked": True}


def _status(saved: StateSnapshot) -> TaskStatus:
    # next is also empty when the process died between a finished step and its checkpoint.
    # So only the user's word ends a task.
    if not saved.next and saved.values.get("action") == ReplyAction.APPROVE:
        return TaskStatus.DONE
    return TaskStatus.WAITING_USER if saved.interrupts else TaskStatus.RUNNING


def _step(saved: StateSnapshot) -> Step | None:
    """The step the agent is at or about to take. None for a name that is not one of its working steps."""
    name = saved.next[0].upper() if saved.next else ""
    return Step(name) if name in Step.__members__ else None


def _load(team: Team, thread_id: str) -> StateSnapshot:
    saved = team.worker.get_state(_config(thread_id))
    if not saved.values:
        raise WorkLost(f"No saved work for {thread_id}")
    return saved


def _config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}
