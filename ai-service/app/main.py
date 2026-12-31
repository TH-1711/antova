from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.answers.router import router as answers_router
from app.config import load_settings
from app.drafts.router import router as drafts_router
from app.errors import AiError
from app.internal_key import require_internal_key
from app.llm.client import ClaudeLlm
from app.llm.deps import LlmDep
from app.requirements.router import router as requirements_router
from app.risks.router import router as risks_router
from app.shared import ServiceMode


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = load_settings()
    llm = ClaudeLlm(settings) if settings.mode == "api" else None
    app.state.llm = llm
    app.state.internal_key = settings.internal_key
    yield
    if llm:
        llm.close()


app = FastAPI(title="ANTOVA AI Service", lifespan=lifespan)
app.middleware("http")(require_internal_key)
for router in (requirements_router, drafts_router, answers_router, risks_router):
    app.include_router(router)


@app.exception_handler(AiError)
def handle_ai_error(_: Request, error: AiError) -> JSONResponse:
    return JSONResponse({"detail": error.message}, status_code=error.status)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.get("/v1/mode")
def mode(llm: LlmDep) -> ServiceMode:
    """Backend hỏi để biết có phải chặn công ty chưa được duyệt hay không."""
    return ServiceMode(mode="MOCK" if llm is None else "API")
