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

from app.agents.agent import Agent, Ask, Level, Task
from app.core.text import text
from app.drafts.agent import OWNED
from app.llm.mock_llm import MockLlm
from app.model.problem import Problem
from app.model.run import ReplyAction, RunError, RunErrorCode, TaskState, TaskStatus, TaskView, UserReply, Work
from app.service.worker import CheckDraft, build_worker, make_kit, to_json
from app.shared import BidContext, Capability, SourcedRequirement

__all__ = [
    "Agent", "Task", "Team", "check_agent", "check_reply", "check_work", "forget_task", "make_team", "read_task",
    "reply_task", "run_task", "start_task",
]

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
) -> Team:
    by_name = {agent.name: agent for agent in agents}
    if len(by_name) != len(agents):
        raise ValueError("Two agents share a name")
    for agent in agents:
        _check_declaration(agent)
    worker = build_worker(make_kit(by_name, ask, check_draft), saver)
    return Team(agents=by_name, worker=worker, saver=saver, check_input=check_input)


def check_work(team: Team, agent: str, work: Work) -> TaskState:
    """The first state of a task. Raises RunError when the input must not reach a model."""
    if agent not in team.agents:
        raise RunError(RunErrorCode.AGENT_NOT_FOUND)
    context = _context_for(team.agents[agent], work)
    problems = _checked_input(team, context, work.notes)
    return TaskState(agent=agent, context=context, notes=work.notes, input_problems=problems)


def start_task(team: Team, thread_id: str, agent: str, work: Work) -> TaskView:
    """Save a new task. No model call yet, that is run_task."""
    state = to_json(check_work(team, agent, work).model_dump())
    team.worker.update_state(_config(thread_id), state, as_node=START)
    return read_task(team, thread_id)


def check_reply(team: Team, thread_id: str, reply: UserReply) -> TaskState:
    """Raises RunError when this reply does not fit what the user was asked."""
    state = TaskState(**_load(team, thread_id).values)
    if reply.version != state.version:
        raise RunError(RunErrorCode.DRAFT_CHANGED)
    if reply.action == ReplyAction.APPROVE and state.questions:
        raise RunError(RunErrorCode.QUESTIONS_OPEN)
    if reply.action == ReplyAction.ANSWER and not state.questions:
        raise RunError(RunErrorCode.NO_QUESTIONS)
    if reply.text:
        _checked_input(team, state.context, [reply.text])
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
    return TaskView(
        agent=state.agent,
        section=team.agents[state.agent].section,
        status=_status(saved),
        version=state.version,
        draft=state.content,
        citations=state.citations,
        problems=[problem.model_dump() for problem in (*state.input_problems, *state.problems)],
        questions=state.questions,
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


def _context_for(agent: Agent, work: Work) -> BidContext:
    """Only the requirements and facts this agent owns."""
    return BidContext(
        tender=work.tender,
        requirements=[
            SourcedRequirement(**requirement.model_dump(exclude={"group"}))
            for requirement in work.requirements
            if requirement.group in agent.groups
        ],
        capabilities=[fact for fact in work.facts if fact.kind in agent.facts],
    )


def _checked_input(team: Team, context: BidContext, notes: list[str]) -> list[Problem]:
    problems = team.check_input(context, notes)
    if any(problem.level == "BLOCKER" for problem in problems):
        raise RunError(RunErrorCode.INPUT_REJECTED, problems)
    return problems


def _reply_update(state: TaskState, reply: UserReply) -> dict[str, Any]:
    """RETURN opens a new draft and counts from zero. ANSWER goes on with the same draft and its call count."""
    if reply.action == ReplyAction.APPROVE:
        return {"action": reply.action}
    update = {"action": reply.action, "version": state.version + 1, "writes": 0, "questions": []}
    if reply.action == ReplyAction.RETURN:
        return update | {"note": reply.text, "calls": 0, "asked": False}
    # An answer is company data: as a fact, its numbers have a source when the draft is checked.
    answer = Capability(kind=state.questions[0].capability_kind, name=text("USER_ANSWER"), detail=reply.text)
    context = state.context.model_copy(update={"capabilities": [*state.context.capabilities, answer]})
    return update | {"context": context, "asked": True}


def _status(saved: StateSnapshot) -> TaskStatus:
    if not saved.next:
        return TaskStatus.DONE
    return TaskStatus.WAITING_USER if saved.interrupts else TaskStatus.RUNNING


def _load(team: Team, thread_id: str) -> StateSnapshot:
    saved = team.worker.get_state(_config(thread_id))
    if not saved.values:
        raise LookupError(f"No saved work for {thread_id}")
    return saved


def _config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}
