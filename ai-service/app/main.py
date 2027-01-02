from collections.abc import AsyncIterator
from contextlib import ExitStack, asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.agents.teams.bid_team import AGENTS
from app.answers.router import router as answers_router
from app.clients.press import PressClient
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
from app.llm.fallback import answering_model, claude_models, moderating_model, rewriting_model, team_model
from app.llm.mock_llm import MockLlm
from app.mcp.gateway import open_gateway
from app.mcp.law_server import LAWS_SERVER, law_server
from app.mcp.router import router as mcp_router
from app.mcp.server import local_client
from app.mcp.team_server import TEAM_SERVER, team_server
from app.news.router import router as news_router
from app.repositories.llm_log_repository import open_llm_log
from app.reasons.router import router as reasons_router
from app.requirements.router import router as requirements_router
from app.reviews.router import router as reviews_router
from app.risks.router import router as risks_router
from app.router.document_router import router as document_router
from app.router.run_router import router as run_router
from app.router.score_router import router as score_router
from app.service.injection import has_instruction
from app.service.run_service import open_run_service
from app.work_packages.router import router as work_packages_router


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = load_settings()
    llm = claude_models(settings) if settings.mode == "api" else None
    answerer, rewriter, moderator = answering_model(settings), rewriting_model(settings), moderating_model(settings)
    team = team_model(settings, llm)
    keys = load_smart_reader_keys()
    reader = SmartReaderClient(keys) if keys else None
    app.state.llm, app.state.answerer, app.state.rewriter, app.state.smart_reader = llm, answerer, rewriter, reader
    app.state.clause_search = settings.clause_search
    app.state.press = press = PressClient()
    embedder = HttpEmbedder(settings.embedder_url, settings.embedder_model) if settings.embedder_url else None
    url = database_url()
    with ExitStack() as stack:
        # Opened in this order, closed in reverse: the agents stop before the tools and the index they use.
        stack.enter_context(open_llm_log(url))
        index = stack.enter_context(open_index(url))
        colleague = team or MockLlm()
        servers = {
            LAWS_SERVER: law_server(index),
            # An agent answers a colleague with the same model the agents write with.
            TEAM_SERVER: team_server(AGENTS, lambda level, guide, data, output: colleague.ask(guide, data, output)),
        }
        local = {name: local_client(server) for name, server in servers.items()}
        # A tool result that gives orders to a model never reaches an agent.
        tools = stack.enter_context(open_gateway(settings.mcp_servers, has_instruction, local))
        # The orchestrator agent plans and sums up with the same model the agents write with.
        runs = stack.enter_context(open_run_service(team, url, moderator, tools, tools, colleague))
        app.state.runs, app.state.index, app.state.knowledge = runs, index, ClauseSearch(index, embedder)
        app.state.tool_servers = servers
        yield
    # The team may share the main model, which is closed once.
    opened = (llm, team, answerer, rewriter, moderator, reader, embedder, press)
    for client in {id(one): one for one in opened if one}.values():
        client.close()


app = FastAPI(title="ANTOVA AI Service", lifespan=lifespan)
ROUTERS = (
    requirements_router, drafts_router, reviews_router, answers_router, risks_router, run_router, document_router,
    score_router, indexes_router, knowledge_router, diffs_router, reasons_router, facts_router, news_router,
    work_packages_router, consultations_router, mcp_router,
)
for router in ROUTERS:
    app.include_router(router)


@app.exception_handler(AiError)
def handle_ai_error(_: Request, error: AiError) -> JSONResponse:
    return JSONResponse({"detail": error.message}, status_code=error.status)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
