"""Agent runs, called by the backend only. The backend takes companyId from the user's token."""

from collections.abc import Iterator
from contextlib import contextmanager
from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Query, Request, Response

from app.core.text import text
from app.model.event import RunEvents
from app.model.run import ProblemView, RunError, RunErrorCode, RunView, StartRun, UserReply
from app.service.run_service import RunService

router = APIRouter(prefix="/v1/agent-runs", tags=["agent-runs"])

STATUS = {
    RunErrorCode.RUN_NOT_FOUND: 404,
    RunErrorCode.AGENT_NOT_FOUND: 404,
    RunErrorCode.INPUT_REJECTED: 422,
    RunErrorCode.DATABASE_REQUIRED: 503,
}
WRONG_STATE = 409


@contextmanager
def clear_errors() -> Iterator[None]:
    """detail holds a stable code, words for the user, and the problems when the input was rejected."""
    try:
        yield
    except RunError as error:
        problems = [ProblemView(**problem.model_dump()).model_dump(mode="json", by_alias=True)
                    for problem in error.problems]
        detail = {"code": error.code, "message": text(error.code), "problems": problems}
        raise HTTPException(STATUS.get(error.code, WRONG_STATE), detail) from error


def get_runs(request: Request) -> RunService:
    """Set by lifespan in main.py. None means api mode without a database."""
    runs = request.app.state.runs
    if runs is None:
        with clear_errors():
            raise RunError(RunErrorCode.DATABASE_REQUIRED)
    return runs


RunsDep = Annotated[RunService, Depends(get_runs)]
CompanyId = Annotated[UUID, Query(alias="companyId")]


@router.post("", status_code=202)
def create_run(request: StartRun, runs: RunsDep, response: Response) -> RunView:
    with clear_errors():
        run = runs.start_run(request)
    response.headers["Location"] = f"{router.prefix}/{run.id}"
    return run


@router.get("/{run_id}")
def get_run(run_id: UUID, company_id: CompanyId, runs: RunsDep) -> RunView:
    with clear_errors():
        return runs.get_run(run_id, company_id)


@router.get("/{run_id}/events")
def list_events(
    run_id: UUID, company_id: CompanyId, runs: RunsDep,
    after: Annotated[int, Query(ge=0)] = 0, limit: Annotated[int, Query(ge=1, le=500)] = 200,
) -> RunEvents:
    """The log of the run after the given line, so a reader asks only for what is new."""
    with clear_errors():
        return runs.events(run_id, company_id, after, limit)


@router.post("/{run_id}/tasks/{agent}/replies", status_code=202)
def create_reply(run_id: UUID, agent: str, reply: UserReply, company_id: CompanyId, runs: RunsDep) -> RunView:
    with clear_errors():
        return runs.reply(run_id, company_id, agent, reply)
