from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.answers.router import router as answers_router
from app.clients.smart_reader import SmartReaderClient
from app.config import database_url, load_settings, load_smart_reader_keys
from app.consultations.router import router as consultations_router
from app.diffs.router import router as diffs_router
from app.drafts.router import router as drafts_router
from app.embedding.embedder import HttpEmbedder
from app.embedding.search import ClauseSearch
from app.embedding.store import open_index
from app.errors import AiError
from app.facts.router import router as facts_router
from app.indexes.router import router as indexes_router
from app.knowledge.router import router as knowledge_router
from app.llm.fallback import answering_model, claude_models, moderating_model, rewriting_model
from app.repositories.llm_log_repository import open_llm_log
from app.requirements.router import router as requirements_router
from app.reviews.router import router as reviews_router
from app.risks.router import router as risks_router
from app.router.document_router import router as document_router
from app.router.run_router import router as run_router
from app.router.score_router import router as score_router
from app.service.run_service import open_run_service
from app.work_packages.router import router as work_packages_router


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = load_settings()
    llm = claude_models(settings) if settings.mode == "api" else None
    answerer, rewriter, moderator = answering_model(settings), rewriting_model(settings), moderating_model(settings)
    keys = load_smart_reader_keys()
    reader = SmartReaderClient(keys) if keys else None
    app.state.llm, app.state.answerer, app.state.rewriter, app.state.smart_reader = llm, answerer, rewriter, reader
    app.state.clause_search = settings.clause_search
    embedder = HttpEmbedder(settings.embedder_url, settings.embedder_model) if settings.embedder_url else None
    url = database_url()
    with open_llm_log(url), open_run_service(llm, url, moderator) as runs, open_index(url) as index:
        app.state.runs, app.state.index, app.state.knowledge = runs, index, ClauseSearch(index, embedder)
        yield
    for client in (llm, answerer, rewriter, moderator, reader, embedder):
        if client:
            client.close()


app = FastAPI(title="ANTOVA AI Service", lifespan=lifespan)
ROUTERS = (
    requirements_router, drafts_router, reviews_router, answers_router, risks_router, run_router, document_router,
    score_router, indexes_router, knowledge_router, diffs_router, facts_router,
    work_packages_router, consultations_router,
)
for router in ROUTERS:
    app.include_router(router)


@app.exception_handler(AiError)
def handle_ai_error(_: Request, error: AiError) -> JSONResponse:
    return JSONResponse({"detail": error.message}, status_code=error.status)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
