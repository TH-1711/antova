"""Nơi duy nhất đọc biến môi trường."""

import os
import re
from collections.abc import Mapping
from dataclasses import dataclass, field
from pathlib import Path

ENV_FILE = Path(__file__).resolve().parents[2] / ".env"
DEFAULT_MODEL = "claude-sonnet-5-6"
DEFAULT_REWRITE_MODEL = "claude-haiku-5-5"
# Holds a password: never log the value.
DATABASE_URL = "ANTOVA_AI_DATABASE_URL"
TOVABOT_MODELS = ("claude", "smartbot")
TOVABOT_SEARCHES = ("pages", "clauses")
DEFAULT_EMBEDDER_MODEL = "BAAI/bge-m3"
MCP_SERVER = re.compile(r"([a-z][a-z0-9_]*)=(https?://\S+)")
MODERATORS = ("", "smartbot")


@dataclass(frozen=True)
class SmartBotKeys:
    """The keys that VNPT gives for SmartBot, and the bot made on their console."""

    access_token: str = field(repr=False)
    token_id: str = field(repr=False)
    token_key: str = field(repr=False)
    bot_id: str


@dataclass(frozen=True)
class McpServer:
    """A server whose tools agents may attach. Only an operator names one, in the environment, never a request."""

    name: str
    url: str
    token: str = field(default="", repr=False)


@dataclass(frozen=True)
class SmartReaderKeys:
    """Khóa VNPT SmartReader. SmartBot và các dịch vụ VNPT khác có token id và token key riêng, không dùng chung."""

    access_token: str = field(repr=False)
    token_id: str = field(repr=False)
    token_key: str = field(repr=False)


@dataclass(frozen=True)
class Settings:
    """mock: trả dữ liệu mẫu, không ra mạng. api: gọi mô hình thật bằng khóa API."""

    mode: str
    model: str = DEFAULT_MODEL
    api_key: str = field(default="", repr=False)
    # Off: nothing is sent to a model hosted abroad (Claude). See ClaudeLlm in app/llm/client.py.
    foreign_model: bool = False
    # Tried in this order when the main model fails or is too slow. Empty: only the main model runs.
    fallback_models: tuple[str, ...] = ()
    # Rewrites a question in tender terms before TovaBot looks for pages. Small, because it runs for every question.
    rewrite_model: str = DEFAULT_REWRITE_MODEL
    # Set when SmartBot answers for TovaBot. Works in mock mode too: only TovaBot then leaves the sample data.
    smartbot: SmartBotKeys | None = None
    # TovaBot searches clause by clause, follows the references between them and explains what it read.
    clause_search: bool = False
    # Where the embedding model answers, in our own network. Empty: the search uses words and references only.
    embedder_url: str = ""
    embedder_model: str = DEFAULT_EMBEDDER_MODEL
    # MCP servers the agents may call tools on. Empty: agents have only the tools written in this service.
    mcp_servers: tuple[McpServer, ...] = ()
    # Set when SmartBot also reads the tender pages for orders to an AI, next to the patterns of the guardrail.
    moderator: SmartBotKeys | None = None


def load_smart_reader_keys(env: Mapping[str, str] = os.environ) -> SmartReaderKeys | None:
    """None: trang scan đọc bằng tesseract trên máy. Không phụ thuộc ANTOVA_AI_MODE."""
    names = [f"ANTOVA_SMARTREADER_{part}" for part in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY")]
    values = _vnpt_values(env, names)
    if not any(values):
        return None
    if not all(values):
        raise RuntimeError(f"Dùng SmartReader thì phải điền đủ {', '.join(names)}.")
    return SmartReaderKeys(*values)


def _vnpt_values(env: Mapping[str, str], names: list[str]) -> list[str]:
    """The first name is the access token. The VNPT page lets it be copied with the word Bearer, and files add quotes."""
    token, *others = (env.get(name, "").strip().strip("\"'") for name in names)
    return [token.removeprefix("Bearer").strip(), *others]


def load_settings(env: Mapping[str, str] = os.environ) -> Settings:
    """Cấu hình sai thì dừng ngay lúc khởi động, không âm thầm chuyển về mock."""
    settings = Settings(
        mode=env.get("ANTOVA_AI_MODE", "").strip().lower() or "mock",
        model=env.get("ANTOVA_LLM_MODEL", "").strip() or DEFAULT_MODEL,
        api_key=env.get("ANTOVA_LLM_API_KEY", "").strip(),
        foreign_model=env.get("ANTOVA_LLM_FOREIGN", "").strip().lower() == "on",
        fallback_models=tuple(
            name.strip() for name in env.get("ANTOVA_LLM_FALLBACK_MODELS", "").split(",") if name.strip()
        ),
        rewrite_model=env.get("ANTOVA_LLM_REWRITE_MODEL", "").strip() or DEFAULT_REWRITE_MODEL,
        smartbot=_load_smartbot(env),
        clause_search=_load_search(env),
        embedder_url=env.get("ANTOVA_EMBEDDER_URL", "").strip(),
        embedder_model=env.get("ANTOVA_EMBEDDER_MODEL", "").strip() or DEFAULT_EMBEDDER_MODEL,
        mcp_servers=_load_mcp_servers(env),
        moderator=_load_moderator(env),
    )
    if settings.mode not in ("mock", "api"):
        raise RuntimeError("ANTOVA_AI_MODE chỉ nhận mock hoặc api.")
    if settings.mode == "api" and not settings.api_key:
        raise RuntimeError("ANTOVA_AI_MODE=api cần có ANTOVA_LLM_API_KEY.")
    return settings


def _load_mcp_servers(env: Mapping[str, str]) -> tuple[McpServer, ...]:
    """ANTOVA_MCP_SERVERS is "name=url,name=url". The token of a server, when it has one, is ANTOVA_MCP_TOKEN_NAME."""
    servers: dict[str, McpServer] = {}
    for entry in filter(None, (part.strip() for part in env.get("ANTOVA_MCP_SERVERS", "").split(","))):
        match = MCP_SERVER.fullmatch(entry)
        if not match or match[1] in servers:
            # The entry is not repeated in the message: a URL may carry a secret.
            raise RuntimeError("ANTOVA_MCP_SERVERS phải có dạng ten=http://dia-chi, cách nhau bằng dấu phẩy, tên không trùng.")
        name, url = match.groups()
        servers[name] = McpServer(name, url, env.get(f"ANTOVA_MCP_TOKEN_{name.upper()}", "").strip())
    return tuple(servers.values())


def _load_search(env: Mapping[str, str]) -> bool:
    """True when TovaBot searches clauses. Whole pages stay the default until the clause search is measured."""
    choice = env.get("ANTOVA_TOVABOT_SEARCH", "").strip().lower() or "pages"
    if choice not in TOVABOT_SEARCHES:
        raise RuntimeError(f"ANTOVA_TOVABOT_SEARCH chỉ nhận {' hoặc '.join(TOVABOT_SEARCHES)}.")
    return choice == "clauses"


def _load_smartbot(env: Mapping[str, str]) -> SmartBotKeys | None:
    """None when TovaBot uses the same model as the rest."""
    choice = env.get("ANTOVA_LLM_TOVABOT", "").strip().lower() or "claude"
    if choice not in TOVABOT_MODELS:
        raise RuntimeError(f"ANTOVA_LLM_TOVABOT chỉ nhận {' hoặc '.join(TOVABOT_MODELS)}.")
    return load_smartbot_keys(env) if choice == "smartbot" else None


def _load_moderator(env: Mapping[str, str]) -> SmartBotKeys | None:
    """None when only the patterns check the input."""
    choice = env.get("ANTOVA_GUARDRAIL_MODERATOR", "").strip().lower()
    if choice not in MODERATORS:
        raise RuntimeError("ANTOVA_GUARDRAIL_MODERATOR chỉ nhận smartbot hoặc để trống.")
    return load_smartbot_keys(env) if choice else None


def load_smartbot_keys(env: Mapping[str, str] = os.environ) -> SmartBotKeys:
    """The message names the missing variables, never their values."""
    names = [f"ANTOVA_VNPT_SMARTBOT_{name}" for name in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY", "BOT_ID")]
    values = _vnpt_values(env, names)
    missing = [name for name, value in zip(names, values) if not value]
    if missing:
        raise RuntimeError(f"Dùng SmartBot thì phải điền đủ {', '.join(missing)}.")
    return SmartBotKeys(*values)


def database_url(env: Mapping[str, str] = os.environ) -> str | None:
    """None means no database for the agent team."""
    return env.get(DATABASE_URL, "").strip() or None


def read_env(path: Path = ENV_FILE) -> dict[str, str]:
    """Cho lệnh chạy riêng, không qua npm. Biến đã có trong môi trường thắng file .env."""
    lines = path.read_text(encoding="utf-8").splitlines() if path.exists() else []
    pairs = (line.split("=", 1) for line in lines if "=" in line and not line.lstrip().startswith("#"))
    return {key.strip(): value.strip().strip("\"'") for key, value in pairs} | dict(os.environ)
