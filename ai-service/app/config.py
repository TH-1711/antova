"""Nơi duy nhất đọc biến môi trường."""

import os
from collections.abc import Mapping
from dataclasses import dataclass, field
from pathlib import Path

ENV_FILE = Path(__file__).resolve().parents[2] / ".env"
DEFAULT_MODEL = "claude-opus-5-6"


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
    # Tried in this order when the main model fails or is too slow. Empty: only the main model runs.
    fallback_models: tuple[str, ...] = ()


def load_smart_reader_keys(env: Mapping[str, str] = os.environ) -> SmartReaderKeys | None:
    """None: trang scan đọc bằng tesseract trên máy. Không phụ thuộc ANTOVA_AI_MODE."""
    names = [f"ANTOVA_SMARTREADER_{part}" for part in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY")]
    token, token_id, token_key = (env.get(name, "").strip().strip("\"'") for name in names)
    if not any((token, token_id, token_key)):
        return None
    if not all((token, token_id, token_key)):
        raise RuntimeError(f"Dùng SmartReader thì phải điền đủ {', '.join(names)}.")
    # Trang của VNPT cho chép token kèm sẵn chữ Bearer.
    return SmartReaderKeys(token.removeprefix("Bearer ").strip(), token_id, token_key)


def load_settings(env: Mapping[str, str] = os.environ) -> Settings:
    """Cấu hình sai thì dừng ngay lúc khởi động, không âm thầm chuyển về mock."""
    settings = Settings(
        mode=env.get("ANTOVA_AI_MODE", "").strip().lower() or "mock",
        model=env.get("ANTOVA_LLM_MODEL", "").strip() or DEFAULT_MODEL,
        api_key=env.get("ANTOVA_LLM_API_KEY", "").strip(),
        fallback_models=tuple(
            name.strip() for name in env.get("ANTOVA_LLM_FALLBACK_MODELS", "").split(",") if name.strip()
        ),
    )
    if settings.mode not in ("mock", "api"):
        raise RuntimeError("ANTOVA_AI_MODE chỉ nhận mock hoặc api.")
    if settings.mode == "api" and not settings.api_key:
        raise RuntimeError("ANTOVA_AI_MODE=api cần có ANTOVA_LLM_API_KEY.")
    return settings


def read_env(path: Path = ENV_FILE) -> dict[str, str]:
    """Cho lệnh chạy riêng, không qua npm. Biến đã có trong môi trường thắng file .env."""
    lines = path.read_text(encoding="utf-8").splitlines() if path.exists() else []
    pairs = (line.split("=", 1) for line in lines if "=" in line and not line.lstrip().startswith("#"))
    return {key.strip(): value.strip().strip("\"'") for key, value in pairs} | dict(os.environ)
