"""Runs of the agent team: hands work to the agents, takes the user's replies, goes on after a restart.

The orchestrator agent decides how the work is given out and says where a run stands (app/service/orchestration.py).
This file carries those decisions out, and works by the fixed rule when there is no orchestrator.
"""

import logging
from collections.abc import Iterator, Mapping
from concurrent.futures import Future, ThreadPoolExecutor
from contextlib import contextmanager
from contextvars import ContextVar
from dataclasses import replace
from datetime import UTC, datetime
from threading import Event
from traceback import format_tb
from uuid import UUID, uuid4

from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.checkpoint.postgres import PostgresSaver
from psycopg import OperationalError
from pydantic import BaseModel, JsonValue

from app.agents.agent import Level, McpTool, RemoteTools, T
from app.agents.sdk import (
    Team, WorkLost, check_reply, check_work, forget_task, make_team, read_task, reply_task, run_task,
    save_task,
)
from app.agents.teams.bid_team import AGENTS
from app.config import DATABASE_URL
from app.core.db import open_pool
from app.core.turns import Turns
from app.errors import ModelError, ModelTimeout
from app.llm.client import Llm
from app.llm.mock_llm import MockLlm
from app.model.event import ORCHESTRATOR, USER, EventKind, RunEvent, RunEvents, describe
from app.model.run import (
    FailureCode, ReplyAction, RunError, RunErrorCode, RunView, StartRun, TaskState, TaskStatus, TaskView, UserReply,
)
from app.repositories.event_repository import EventLog, MemoryEvents, PostgresEvents
from app.repositories.orchestration_repository import Decisions, MemoryDecisions, PostgresDecisions
from app.repositories.run_repository import AlreadyRunning, MemoryRuns, PostgresRuns, RunRepository, RunRow, TaskRow
from app.service.guardrail import check_draft, check_input, requirement_pages
from app.service.moderation import moderate
from app.service.orchestration import Orchestration, briefed
from app.shared import Mode

LOG = logging.getLogger(__name__)
# Two whole teams at once. More would mostly wait on the model's rate limit.
MAX_WORKERS = 8
# One connection per worker, the rest for requests.
MAX_CONNECTIONS = MAX_WORKERS + 4
SAVE_AGAIN_SECONDS = 2
# The task the current worker is busy with.
CURRENT: ContextVar[TaskRow] = ContextVar("current_task")


class Stopping(Exception):
    """The service is shutting down. The task stays RUNNING and goes on after the restart."""


class BidClosed(Exception):
    """The bid closed while the agent was working."""


class RunService:
    def __init__(
        self, mode: Mode, models: Mapping[Level, Llm], runs: RunRepository, saver: BaseCheckpointSaver,
        moderator: Llm | None = None, remote: RemoteTools | None = None, *, events: EventLog | None = None,
        colleagues: RemoteTools | None = None, orchestrator: Llm | None = None, decisions: Decisions | None = None,
    ) -> None:
        self._mode = mode
        self._events: EventLog = events or MemoryEvents()
        self._moderator = moderator
        self._models = models
        self._runs = runs
        self._stopping = Event()
        self._opening = Turns()
        self._pool = ThreadPoolExecutor(MAX_WORKERS, thread_name_prefix="agent")
        if mode == "API" and remote is None and any(isinstance(tool, McpTool) for one in AGENTS for tool in one.tools):
            # Without this a real run would be written from the samples of the tools.
            raise RuntimeError("Có agent gắn tool của máy chủ MCP nhưng chưa đặt ANTOVA_MCP_SERVERS.")
        # Mock mode never leaves the service, so the gateway is only handed over in api mode.
        gateway = remote if mode == "API" else None
        # Agents ask each other in mock mode too: the colleague is a model of this service, nothing goes out.
        route = (lambda *asked: self._orchestration.route(*asked)) if orchestrator else None
        self._team: Team = make_team(
            AGENTS, self._ask, saver, check_input, check_draft, gateway, self._emit, colleagues, route)
        self._orchestration = Orchestration(
            orchestrator, self._team.agents, decisions or MemoryDecisions(), self._record)

    def start_run(self, request: StartRun) -> RunView:
        run_id = request.run_id or uuid4()
        # The backend may send one id twice at once, for example after a double click. Planning takes seconds, so both
        # would find no run and write over each other's work. The second waits here, then finds the run.
        with self._opening.take(run_id):
            return self._start_run(request, run_id)

    def _start_run(self, request: StartRun, run_id: UUID) -> RunView:
        if request.run_id and self._runs.find_run(request.run_id, request.company_id):
            # The backend asks again for a run it already opened, for example after a lost answer.
            return self.get_run(request.run_id, request.company_id)
        if request.run_id and self._runs.is_taken(request.run_id):
            # Another company has this id. Going on would write over their saved work.
            raise RunError(RunErrorCode.WRONG_STATE)
        if _closed(request.closing_at):
            raise RunError(RunErrorCode.BID_CLOSED)
        agents = list(dict.fromkeys(request.agents))
        # Every agent is checked before any is saved, and only once: the checks read every requirement.
        checked = {agent: check_work(self._team, agent, request) for agent in agents}
        self._moderate(request)
        # The orchestrator plans last, on input that passed every check. It may leave out a department with no work.
        plan = self._orchestration.plan(request, agents)
        agents = [item.agent for item in plan.assigned] if plan else agents
        run = RunRow(run_id, request.company_id, request.bid_id, self._mode, request.closing_at)
        self._save_new(run, [briefed(checked[agent], plan) for agent in agents])
        try:
            self._orchestration.save_plan(run.id, run.company_id, plan)
            self._record(run.id, run.company_id, ORCHESTRATOR, EventKind.RUN_STARTED, {"agents": agents})
        finally:
            # The rows say RUNNING by now. Whatever failed, a row nobody works on would stay so until a restart.
            for agent in sorted(agents):
                self._submit(TaskRow(run.id, run.company_id, agent, run.mode))
        return self.get_run(run.id, run.company_id)

    def _save_new(self, run: RunRow, states: list[TaskState]) -> None:
        """Work first, row second: a row without work could never run, work without a row is only unused."""
        threads = [_thread(run.id, state.agent) for state in states]
        for state, thread in zip(states, threads, strict=True):
            save_task(self._team, thread, state)
        try:
            self._runs.save_run(run, [state.agent for state in states])
        except AlreadyRunning:
            for thread in threads:
                forget_task(self._team, thread)
            raise RunError(RunErrorCode.ALREADY_RUNNING) from None

    def events(self, run_id: UUID, company_id: UUID, after: int, limit: int) -> RunEvents:
        """The log of a run from the line after the given one, for the company that owns the run."""
        self._find_run(run_id, company_id)
        rows = self._events.list(run_id, company_id, after, limit)
        events = [
            RunEvent(seq=row.seq, at=row.at, actor=row.actor, kind=row.kind, data=row.data,
                     text=describe(row.actor, row.kind, row.data))
            for row in rows
        ]
        return RunEvents(events=events, next=events[-1].seq if events else after)

    def get_run(self, run_id: UUID, company_id: UUID) -> RunView:
        run = self._find_run(run_id, company_id)
        tasks = [self._view(task) for task in self._runs.find_tasks(run_id, company_id)]
        busy = any(task.status == TaskStatus.RUNNING for task in tasks)
        plan, summary = self._orchestration.read(run_id, company_id)
        return RunView(id=run.id, bid_id=run.bid_id, mode=run.mode, busy=busy, tasks=tasks, plan=plan, summary=summary)

    def reply(self, run_id: UUID, company_id: UUID, agent: str, reply: UserReply) -> RunView:
        if reply.closing_at:
            self._runs.save_closing(run_id, company_id, reply.closing_at)
        if _closed(self._find_run(run_id, company_id).closing_at):
            raise RunError(RunErrorCode.BID_CLOSED)
        task = self._find_task(run_id, company_id, agent)
        if self._view(task).error == FailureCode.WORK_LOST:
            raise RunError(RunErrorCode.WORK_LOST)
        retry = reply.action == ReplyAction.RETRY
        if task.status != (TaskStatus.FAILED if retry else TaskStatus.WAITING_USER):
            raise RunError(RunErrorCode.WRONG_STATE)
        if task.mode != self._mode:
            raise RunError(RunErrorCode.MODE_CHANGED)
        thread = _thread(run_id, agent)
        check_reply(self._team, thread, reply)
        try:
            if not self._runs.claim_task(run_id, company_id, agent, task.version, task.status):
                raise RunError(RunErrorCode.WRONG_STATE)
        except AlreadyRunning:
            raise RunError(RunErrorCode.ALREADY_RUNNING) from None
        self._record(run_id, company_id, USER, EventKind.USER_REPLIED,
                     {"agent": agent, "action": reply.action.value, "version": reply.version})
        try:
            if not retry:
                reply_task(self._team, thread, reply)
        finally:
            # If saving failed, the worker finds the task still waiting and hands it back to the user.
            self._submit(task)
        return self.get_run(run_id, company_id)

    def continue_unfinished(self) -> None:
        """Called once at startup."""
        tasks = self._runs.find_running()
        for task in tasks:
            if task.mode == self._mode:
                self._submit(task)
            else:
                # No summary here: this runs while the service starts, before it answers anyone.
                self._fail(task, FailureCode.MODE_CHANGED, sum_up=False)
        if tasks:
            LOG.info("Found %s unfinished agent tasks", len(tasks))

    def close(self) -> None:
        """Waits for model calls in flight. No new one starts."""
        self._stopping.set()
        self._pool.shutdown(wait=True, cancel_futures=True)

    def _moderate(self, request: StartRun) -> None:
        """Once for the whole run and after the free checks, because it is a model call inside the request."""
        if self._moderator is None:
            return
        # Only what the chosen agents will read, the same text the patterns checked.
        groups = {group for agent in request.agents for group in self._team.agents[agent].groups}
        wanted = [requirement for requirement in request.requirements if requirement.group in groups]
        problems = moderate(requirement_pages(wanted), self._moderator)
        if problems:
            raise RunError(RunErrorCode.INPUT_REJECTED, problems)

    def _find_run(self, run_id: UUID, company_id: UUID) -> RunRow:
        run = self._runs.find_run(run_id, company_id)
        if run is None:
            raise RunError(RunErrorCode.RUN_NOT_FOUND)
        return run

    def _find_task(self, run_id: UUID, company_id: UUID, agent: str) -> TaskRow:
        for task in self._runs.find_tasks(run_id, company_id):
            if task.agent == agent:
                return task
        raise RunError(RunErrorCode.AGENT_NOT_FOUND)

    def _view(self, task: TaskRow) -> TaskView:
        """Row and saved work are read one after the other, so a reply may fall in between."""
        section = self._team.agents[task.agent].section
        shown = TaskView(agent=task.agent, section=section, status=task.status, version=task.version, error=task.error)
        try:
            saved = read_task(self._team, _thread(task.run_id, task.agent))
        except WorkLost:
            return shown.model_copy(update={"status": TaskStatus.FAILED, "error": FailureCode.WORK_LOST})
        moved_on = task.status == TaskStatus.WAITING_USER and saved.status != TaskStatus.WAITING_USER
        if moved_on or task.status == TaskStatus.RUNNING:
            # No text while the agent works: it may still change under the same version number.
            return shown.model_copy(update={"status": TaskStatus.RUNNING, "version": saved.version, "step": saved.step})
        # The row decides the status here, for example a failure, so a step read from the saved work is dropped.
        return saved.model_copy(update={"status": task.status, "error": task.error, "step": None})

    def _submit(self, task: TaskRow) -> None:
        self._pool.submit(self._work, task).add_done_callback(_log_lost_result)

    def _work(self, task: TaskRow) -> None:
        """One agent, start to stop. Its failure is saved on its own row, so the others go on."""
        CURRENT.set(task)
        try:
            view = run_task(self._team, _thread(task.run_id, task.agent))
        except Stopping:
            return
        except BidClosed:
            return self._fail(task, FailureCode.BID_CLOSED)
        except Exception as error:
            LOG.error("Agent task %s:%s failed with %s", task.run_id, task.agent, _without_message(error))
            self._fail(task, _failure_code(error))
            return
        self._record_stop(task, view)
        self._stop(replace(task, status=view.status, version=view.version, error=None), view)

    def _fail(self, task: TaskRow, code: FailureCode, sum_up: bool = True) -> None:
        self._record(task.run_id, task.company_id, task.agent, EventKind.TASK_FAILED, {"error": code.value})
        failed = replace(task, status=TaskStatus.FAILED, error=code)
        section = self._team.agents[task.agent].section
        view = TaskView(agent=task.agent, section=section, status=failed.status, version=task.version, error=code)
        self._stop(failed, view if sum_up else None)

    def _stop(self, task: TaskRow, view: TaskView | None) -> None:
        """Save how a task ended. The last agent of a round to stop lets the orchestrator sum up first, so a run
        that is no longer busy already has its summary."""
        with self._orchestration.round(task.run_id):
            if view is not None and self._orchestration.on:
                self._sum_up(task, view)
            self._finish(task)

    def _sum_up(self, task: TaskRow, view: TaskView) -> None:
        try:
            others = [row for row in self._runs.find_tasks(task.run_id, task.company_id) if row.agent != task.agent]
            if not any(row.status == TaskStatus.RUNNING for row in others):
                self._orchestration.sum_up(task.run_id, task.company_id, [*map(self._view, others), view])
        except Exception as error:
            # Any error, even a mistake in our code: the outcome still has to be saved, or the agent works forever.
            LOG.error("No summary for run %s: %s", task.run_id, _without_message(error))

    def _record_stop(self, task: TaskRow, view: TaskView) -> None:
        """Why the agent stopped: its part is approved, or it waits for the user."""
        if view.status == TaskStatus.DONE:
            return self._record(task.run_id, task.company_id, task.agent, EventKind.TASK_DONE, {"version": view.version})
        waiting: dict[str, JsonValue] = {
            "interaction": view.interaction.value, "actions": [action.value for action in view.actions],
            "version": view.version, "questions": len(view.questions),
        }
        self._record(task.run_id, task.company_id, task.agent, EventKind.USER_ASKED, waiting)

    def _emit(self, actor: str, kind: EventKind, data: dict[str, JsonValue]) -> None:
        """For the steps of an agent, which do not know which run they work for."""
        task = CURRENT.get(None)
        if task is not None:
            self._record(task.run_id, task.company_id, actor, kind, data)

    def _record(self, run_id: UUID, company_id: UUID, actor: str, kind: EventKind, data: dict[str, JsonValue]) -> None:
        """The log is for people to follow the work. Failing to write a line never stops the work itself."""
        try:
            self._events.add(run_id, company_id, actor, kind, data)
        except Exception as error:
            LOG.warning("Could not write %s of run %s to the log: %s", kind.value, run_id, type(error).__name__)

    def _finish(self, task: TaskRow) -> None:
        """Tried until the database is back. Otherwise the user would see "still working" until the next restart."""
        while True:
            try:
                return self._runs.finish_task(task)
            except OperationalError:
                LOG.warning("Database is away, outcome of %s:%s not saved yet", task.run_id, task.agent)
                if self._stopping.wait(SAVE_AGAIN_SECONDS):
                    raise

    def _ask(self, level: Level, instructions: str, data: BaseModel, output: type[T]) -> T:
        if self._stopping.is_set():
            raise Stopping
        # Here and not for the whole task: an approval given in time still counts when a restart finishes it later.
        # Read again before every call, because the bid may be extended while the agent works.
        task = CURRENT.get()
        if _closed(self._find_run(task.run_id, task.company_id).closing_at):
            raise BidClosed
        return self._models[level].ask(instructions, data, output)


@contextmanager
def open_run_service(
    model: Llm | None, url: str | None, moderator: Llm | None = None, remote: RemoteTools | None = None,
    colleagues: RemoteTools | None = None, orchestrator: Llm | None = None,
) -> Iterator[RunService | None]:
    """model is None in mock mode. Without a database only sample runs are made, because paid work must not vanish.

    remote is the gateway to MCP servers, for the tools agents attach. colleagues is the gateway through which
    agents ask each other, used in mock mode too. orchestrator is the model of the orchestrator agent.
    """
    if url:
        with open_pool(url, MAX_CONNECTIONS) as pool:
            saver = PostgresSaver(pool)
            saver.setup()
            runs = PostgresRuns(pool)
            stores = PostgresEvents(pool), PostgresDecisions(pool)
            with _running(model, runs, saver, moderator, remote, stores, colleagues, orchestrator) as service:
                yield service
    elif model is None:
        LOG.warning("%s is not set: agent runs are kept in memory and are lost when the service stops", DATABASE_URL)
        memory = MemoryRuns(), InMemorySaver()
        stores = MemoryEvents(), MemoryDecisions()
        with _running(model, *memory, moderator, remote, stores, colleagues, orchestrator) as service:
            yield service
    else:
        LOG.warning("%s is not set: agent runs are off, a real model may only write runs that are kept", DATABASE_URL)
        yield None


@contextmanager
def _running(
    model: Llm | None, runs: RunRepository, saver: BaseCheckpointSaver, moderator: Llm | None,
    remote: RemoteTools | None, stores: tuple[EventLog, Decisions], colleagues: RemoteTools | None,
    orchestrator: Llm | None,
) -> Iterator[RunService]:
    chosen = model or MockLlm()
    models: Mapping[Level, Llm] = {"fast": chosen, "smart": chosen}
    service = RunService(
        "API" if model else "MOCK", models, runs, saver, moderator, remote, events=stores[0], colleagues=colleagues,
        orchestrator=orchestrator, decisions=stores[1])
    try:
        service.continue_unfinished()
        yield service
    finally:
        service.close()


def _closed(closing_at: datetime) -> bool:
    return datetime.now(UTC) >= closing_at


def _thread(run_id: UUID, agent: str) -> str:
    return f"{run_id}:{agent}"


def _failure_code(error: Exception) -> FailureCode:
    if isinstance(error, WorkLost):
        return FailureCode.WORK_LOST
    if isinstance(error, ModelTimeout):
        return FailureCode.MODEL_TIMEOUT
    return FailureCode.MODEL_ERROR if isinstance(error, ModelError) else FailureCode.INTERNAL_ERROR


def _without_message(error: Exception) -> str:
    """For the log. The message may quote the bid; the type and the lines of code are enough to find the bug."""
    return f"{type(error).__name__}\n{''.join(format_tb(error.__traceback__))}"


def _log_lost_result(future: Future[None]) -> None:
    """Only when even the outcome could not be saved. The row stays RUNNING, so a restart picks it up."""
    if not future.cancelled() and (error := future.exception()):
        LOG.error("Could not save the outcome of an agent task: %s", type(error).__name__)
