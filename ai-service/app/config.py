"""Nơi duy nhất đọc biến môi trường."""

import os
import re
from collections.abc import Mapping
from dataclasses import dataclass, field

DEFAULT_MODEL = "claude-opus-5-6"


@dataclass(frozen=True)
class Settings:
    """mock: trả dữ liệu mẫu, không ra mạng. api: gọi mô hình thật bằng khóa API."""

    mode: str
    model: str = DEFAULT_MODEL
    api_key: str = field(default="", repr=False)
    internal_key: str = field(default="", repr=False)


def load_settings(env: Mapping[str, str] = os.environ) -> Settings:
    """Cấu hình sai thì dừng ngay lúc khởi động, không âm thầm chuyển về mock."""
    settings = Settings(
        mode=env.get("ANTOVA_AI_MODE", "").strip().lower() or "mock",
        model=env.get("ANTOVA_LLM_MODEL", "").strip() or DEFAULT_MODEL,
        api_key=env.get("ANTOVA_LLM_API_KEY", "").strip(),
        internal_key=env.get("ANTOVA_AI_INTERNAL_KEY", "").strip(),
    )
    if settings.mode not in ("mock", "api"):
        raise RuntimeError("ANTOVA_AI_MODE chỉ nhận mock hoặc api.")
    if settings.mode == "api" and not settings.api_key:
        raise RuntimeError("ANTOVA_AI_MODE=api cần có ANTOVA_LLM_API_KEY.")
    _check_internal_key(settings)
    return settings


def _check_internal_key(settings: Settings) -> None:
    if settings.mode == "api" and not settings.internal_key:
        raise RuntimeError("ANTOVA_AI_MODE=api cần có ANTOVA_AI_INTERNAL_KEY, giống giá trị của backend.")
    if not re.fullmatch(r"[!-~]*", settings.internal_key):
        raise RuntimeError("ANTOVA_AI_INTERNAL_KEY chỉ được có chữ không dấu, số và ký hiệu, không có dấu cách.")
