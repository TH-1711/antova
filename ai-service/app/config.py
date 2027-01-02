"""Nơi duy nhất đọc biến môi trường."""

import os
import re
from collections.abc import Mapping
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import parse_qsl, quote, urlsplit

ENV_FILE = Path(__file__).resolve().parents[2] / ".env"
DEFAULT_MODEL = "claude-sonnet-5-6"
DEFAULT_REWRITE_MODEL = "claude-haiku-5-5"
# Holds a password: never log the value.
DATABASE_URL = "ANTOVA_AI_DATABASE_URL"
# What a feature that may leave the main model can be set to.
CHOICES = ("claude", "smartbot")
SMARTBOT_NAMES = [f"ANTOVA_VNPT_SMARTBOT_{name}" for name in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY", "BOT_ID")]
TOVABOT_SEARCHES = ("pages", "clauses")
DEFAULT_EMBEDDER_MODEL = "BAAI/bge-m3"
MCP_SERVER = re.compile(r"([a-z][a-z0-9_]*)=(https?://\S+)")
MODERATORS = ("", "smartbot")
NEON_POOLER = re.compile(r"-pooler(?=\.[^/]*neon\.tech)")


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
    # The agent team runs on SmartBot as soon as its keys are there, in mock mode too. See team_model in app/llm/fallback.py.
    agents: SmartBotKeys | None = None
    # Only on an explicit choice does the team use the model of the rest, which is Claude.
    agents_on_main_model: bool = False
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
        smartbot=load_smartbot_keys(env) if _choice(env, "ANTOVA_LLM_TOVABOT") == "smartbot" else None,
        agents=_load_agents(env),
        agents_on_main_model=_choice(env, "ANTOVA_LLM_AGENTS") == "claude",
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


def _choice(env: Mapping[str, str], name: str) -> str:
    """name is the variable of one feature. Empty when nothing was chosen."""
    choice = env.get(name, "").strip().lower()
    if choice and choice not in CHOICES:
        raise RuntimeError(f"{name} chỉ nhận {' hoặc '.join(CHOICES)}.")
    return choice


def _load_agents(env: Mapping[str, str]) -> SmartBotKeys | None:
    """SmartBot is the default, so its keys are enough. Only some of them is a mistake and stops the start."""
    choice = _choice(env, "ANTOVA_LLM_AGENTS")
    has_keys = any(_vnpt_values(env, SMARTBOT_NAMES))
    return load_smartbot_keys(env) if choice == "smartbot" or (not choice and has_keys) else None


def _load_moderator(env: Mapping[str, str]) -> SmartBotKeys | None:
    """None when only the patterns check the input."""
    choice = env.get("ANTOVA_GUARDRAIL_MODERATOR", "").strip().lower()
    if choice not in MODERATORS:
        raise RuntimeError("ANTOVA_GUARDRAIL_MODERATOR chỉ nhận smartbot hoặc để trống.")
    return load_smartbot_keys(env) if choice else None


def load_smartbot_keys(env: Mapping[str, str] = os.environ) -> SmartBotKeys:
    """The message names the missing variables, never their values."""
    values = _vnpt_values(env, SMARTBOT_NAMES)
    missing = [name for name, value in zip(SMARTBOT_NAMES, values) if not value]
    if missing:
        raise RuntimeError(f"Dùng SmartBot thì phải điền đủ {', '.join(missing)}.")
    return SmartBotKeys(*values)


def database_url(env: Mapping[str, str] = os.environ) -> str | None:
    """None means no database for the agent team. Without a variable of its own, the service uses the database of the
    backend, which is the same one: each of them keeps to its own schema."""
    url = env.get(DATABASE_URL, "").strip() or _backend_database(env)
    return _without_pooler(url) if url else None


def _backend_database(env: Mapping[str, str]) -> str | None:
    """The three variables that application.yml of the backend reads, as one address psycopg understands."""
    jdbc = env.get("ANTOVA_NEON_DB_URL", "").strip()
    if not jdbc:
        return None
    parts = urlsplit(jdbc.removeprefix("jdbc:"))
    given = dict(parse_qsl(parts.query))
    user = env.get("ANTOVA_NEON_DB_USER", "").strip() or given.get("user") or "antova"
    password = env.get("ANTOVA_NEON_DB_PASSWORD", "") or given.get("password") or env.get("ANTOVA_DB_PASSWORD", "")
    if parts.scheme != "postgresql" or not parts.hostname or not password:
        # Without the values: they hold the password.
        raise RuntimeError("Không đọc được database từ ANTOVA_NEON_DB_URL, ANTOVA_NEON_DB_USER và "
                           f"ANTOVA_NEON_DB_PASSWORD. Sửa các biến đó hoặc đặt {DATABASE_URL}.")
    # The other parameters of the Java driver have other names here, and one unknown name refuses the connection.
    query = f"?sslmode={quote(given['sslmode'])}" if "sslmode" in given else ""
    host = parts.netloc.rpartition("@")[2]
    return f"postgresql://{quote(user, safe='')}:{quote(password, safe='')}@{host}{parts.path}{query}"


def _without_pooler(url: str) -> str:
    """The pooler of Neon refuses search_path, which app/core/db.py sends. The direct host has the same name without
    the suffix."""
    before, at, rest = url.rpartition("@")
    host, slash, path = rest.partition("/")
    return before + at + NEON_POOLER.sub("", host) + slash + path


def read_env(path: Path = ENV_FILE) -> dict[str, str]:
    """Cho lệnh chạy riêng, không qua npm. Biến đã có trong môi trường thắng file .env."""
    lines = path.read_text(encoding="utf-8").splitlines() if path.exists() else []
    pairs = (line.split("=", 1) for line in lines if "=" in line and not line.lstrip().startswith("#"))
    return {key.strip(): value.strip().strip("\"'") for key, value in pairs} | dict(os.environ)
