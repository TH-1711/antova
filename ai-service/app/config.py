"""Nơi duy nhất đọc biến môi trường."""

import os
from collections.abc import Mapping
from dataclasses import dataclass, field
from urllib.parse import urlsplit

DEFAULT_MODEL = "anthropic/claude-opus-5-6"
PROVIDERS = ("anthropic", "openai")
LOCAL_HOSTS = ("localhost", "127.0.0.1")


@dataclass(frozen=True)
class IdgKeys:
    """Ba khóa VNPT cấp cho mỗi sản phẩm trên cổng IDG."""

    access_token: str = field(repr=False)
    token_id: str = field(repr=False)
    token_key: str = field(repr=False)


@dataclass(frozen=True)
class SmartBotKeys(IdgKeys):
    bot_id: str


@dataclass(frozen=True)
class VnSocialLogin:
    username: str = field(repr=False)
    password: str = field(repr=False)


@dataclass(frozen=True)
class VnptSettings:
    """None nghĩa là chưa cấu hình dịch vụ đó."""

    smartreader: IdgKeys | None = None
    smartbot: SmartBotKeys | None = None
    vnsocial: VnSocialLogin | None = None


@dataclass(frozen=True)
class Settings:
    """mock: trả dữ liệu mẫu, không ra mạng. api: gọi mô hình thật bằng khóa API."""

    mode: str
    model: str = DEFAULT_MODEL
    api_key: str = field(default="", repr=False)
    base_url: str = ""
    db_url: str = field(default="", repr=False)
    vnpt: VnptSettings = VnptSettings()

    @property
    def provider(self) -> str:
        return self.model.partition("/")[0]


def load_settings(env: Mapping[str, str] = os.environ) -> Settings:
    """Cấu hình sai thì dừng ngay lúc khởi động, không âm thầm chuyển về mock."""
    model = env.get("ANTOVA_LLM_MODEL", "").strip() or DEFAULT_MODEL
    settings = Settings(
        mode=env.get("ANTOVA_AI_MODE", "").strip().lower() or "mock",
        # Cấu hình cũ chỉ ghi tên mô hình Claude, không có tiền tố.
        model=model if "/" in model else f"anthropic/{model}",
        api_key=env.get("ANTOVA_LLM_API_KEY", "").strip(),
        base_url=env.get("ANTOVA_LLM_BASE_URL", "").strip(),
        db_url=env.get("ANTOVA_AI_DB_URL", "").strip(),
        # Chế độ mock không ra mạng, nên không đọc khóa VNPT.
        vnpt=_load_vnpt(env) if env.get("ANTOVA_AI_MODE", "").strip().lower() == "api" else VnptSettings(),
    )
    if settings.mode not in ("mock", "api"):
        raise RuntimeError("ANTOVA_AI_MODE chỉ nhận mock hoặc api.")
    if settings.mode == "api":
        _check_api(settings)
        _check_db_url(settings.db_url)
    return settings


def _load_vnpt(env: Mapping[str, str]) -> VnptSettings:
    idg = ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY")
    reader = _group(env, "SMARTREADER", idg)
    bot = _group(env, "SMARTBOT", (*idg, "BOT_ID"))
    social = _group(env, "VNSOCIAL", ("USERNAME", "PASSWORD"))
    return VnptSettings(
        smartreader=IdgKeys(*reader) if reader else None,
        smartbot=SmartBotKeys(*bot) if bot else None,
        vnsocial=VnSocialLogin(*social) if social else None,
    )


def _group(env: Mapping[str, str], service: str, names: tuple[str, ...]) -> list[str] | None:
    """Để trống cả nhóm thì bỏ qua dịch vụ. Điền thiếu thì dừng ngay."""
    keys = [f"ANTOVA_VNPT_{service}_{name}" for name in names]
    values = [env.get(key, "").strip() for key in keys]
    if not any(values):
        return None
    missing = [key for key, value in zip(keys, values) if not value]
    if missing:
        raise RuntimeError(f"Thiếu {', '.join(missing)}.")
    return values


def _check_api(settings: Settings) -> None:
    """Lời báo không in giá trị đã nhập, vì có thể là khóa dán nhầm chỗ."""
    if not settings.api_key:
        raise RuntimeError("ANTOVA_AI_MODE=api cần có ANTOVA_LLM_API_KEY.")
    if settings.provider not in PROVIDERS or settings.model.endswith("/"):
        raise RuntimeError("ANTOVA_LLM_MODEL phải có dạng anthropic/<tên mô hình> hoặc openai/<tên mô hình>.")
    if settings.provider != "openai":
        return
    if not settings.base_url:
        raise RuntimeError("ANTOVA_LLM_MODEL dạng openai/ cần có ANTOVA_LLM_BASE_URL.")
    if not _is_safe_url(settings.base_url):
        raise RuntimeError("ANTOVA_LLM_BASE_URL phải là địa chỉ https, chỉ localhost và 127.0.0.1 được dùng http.")


def _check_db_url(url: str) -> None:
    if url and not url.startswith(("postgresql://", "postgres://")):
        raise RuntimeError("ANTOVA_AI_DB_URL phải bắt đầu bằng postgresql://.")


def _is_safe_url(url: str) -> bool:
    try:
        parts = urlsplit(url)
        host = parts.hostname
        _ = parts.port  # Cổng sai thì ném ValueError ở đây.
    except ValueError:
        return False
    if not host or parts.username is not None:
        return False
    return parts.scheme == "https" or (parts.scheme == "http" and host in LOCAL_HOSTS)
