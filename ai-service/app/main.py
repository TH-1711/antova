from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.answers.router import router as answers_router
from app.config import Settings, load_settings
from app.drafts.router import router as drafts_router
from app.errors import AiError
from app.llm.call_log import CallLog, create_call_log
from app.llm.client import LiteLlm
from app.requirements.router import router as requirements_router
from app.risks.router import router as risks_router
from app.vnpt.clients import create_vnpt_clients


def _create_llm(settings: Settings, call_log: CallLog | None) -> LiteLlm:
    return LiteLlm(settings, record=call_log.add) if call_log else LiteLlm(settings)


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = load_settings()
    call_log = create_call_log(settings.db_url) if settings.mode == "api" else None
    llm = _create_llm(settings, call_log) if settings.mode == "api" else None
    app.state.llm = llm
    app.state.vnpt = create_vnpt_clients(settings.vnpt)
    yield
    app.state.vnpt.close()
    if llm:
        llm.close()
    if call_log:
        call_log.close()


app = FastAPI(title="ANTOVA AI Service", lifespan=lifespan)
for router in (requirements_router, drafts_router, answers_router, risks_router):
    app.include_router(router)


@app.exception_handler(AiError)
def handle_ai_error(_: Request, error: AiError) -> JSONResponse:
    return JSONResponse({"detail": error.message}, status_code=error.status)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
