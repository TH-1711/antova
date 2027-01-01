from collections.abc import AsyncIterator
from contextlib import ExitStack, asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.answers.router import router as answers_router
from app.config import load_settings, load_smart_reader_keys
from app.core.config import database_url
from app.drafts.router import router as drafts_router
from app.embedding.embedder import HttpEmbedder
from app.embedding.search import ClauseSearch
from app.embedding.store import open_index
from app.errors import AiError
from app.etl.smart_reader import SmartReader
from app.indexes.router import router as indexes_router
from app.knowledge.router import router as knowledge_router
from app.llm.fallback import answering_model, claude_models, rewriting_model
from app.mcp.gateway import open_gateway
from app.mcp.law_server import LAWS_SERVER, law_server
from app.mcp.router import router as mcp_router
from app.mcp.server import local_client
from app.requirements.router import router as requirements_router
from app.reviews.router import router as reviews_router
from app.risks.router import router as risks_router
from app.router.document_router import router as document_router
from app.router.run_router import router as run_router
from app.service.injection import LIMIT, rule_score
from app.service.run_service import open_run_service


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = load_settings()
    llm = claude_models(settings) if settings.mode == "api" else None
    answerer, rewriter = answering_model(settings), rewriting_model(settings)
    keys = load_smart_reader_keys()
    reader = SmartReader(keys) if keys else None
    app.state.llm, app.state.answerer, app.state.rewriter, app.state.smart_reader = llm, answerer, rewriter, reader
    app.state.clause_search = settings.clause_search
    embedder = HttpEmbedder(settings.embedder_url, settings.embedder_model) if settings.embedder_url else None
    with ExitStack() as stack:
        # Opened in this order, closed in reverse: the agents stop before the tools and the index they use.
        index = stack.enter_context(open_index(database_url()))
        servers = {LAWS_SERVER: law_server(index)}
        local = {name: local_client(server) for name, server in servers.items()}
        tools = stack.enter_context(open_gateway(settings.mcp_servers, _is_instruction, local))
        runs = stack.enter_context(open_run_service(llm, database_url(), tools))
        app.state.runs, app.state.index, app.state.knowledge = runs, index, ClauseSearch(index, embedder)
        app.state.tool_servers = servers
        yield
    for client in (llm, answerer, rewriter, reader, embedder):
        if client:
            client.close()


app = FastAPI(title="ANTOVA AI Service", lifespan=lifespan)
ROUTERS = (
    requirements_router, drafts_router, reviews_router, answers_router, risks_router, run_router, document_router,
    indexes_router, knowledge_router, mcp_router,
)
for router in ROUTERS:
    app.include_router(router)


def _is_instruction(text: str) -> bool:
    """Text that gives orders to a model. A tool result with such text never reaches an agent."""
    return rule_score(text) >= LIMIT


@app.exception_handler(AiError)
def handle_ai_error(_: Request, error: AiError) -> JSONResponse:
    return JSONResponse({"detail": error.message}, status_code=error.status)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
