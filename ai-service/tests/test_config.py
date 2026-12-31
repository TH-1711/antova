"""Cấu hình sai phải dừng lúc khởi động, nêu đúng biến sai và không in khóa."""

import pytest
from fastapi.testclient import TestClient

from app.config import load_settings
from app.main import app

API = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "bi-mat"}
VNPT = API | {"ANTOVA_LLM_MODEL": "openai/nha-cung-cap/v-pro"}


def test_settings_default_to_mock_and_hide_key() -> None:
    assert load_settings({}).mode == "mock"
    assert "bi-mat" not in repr(load_settings(API))


@pytest.mark.parametrize(("value", "model"), [
    ("", "anthropic/claude-opus-5-6"),
    ("claude-opus-5-6", "anthropic/claude-opus-5-6"),
    ("anthropic/claude-sonnet-5-6", "anthropic/claude-sonnet-5-6"),
])
def test_old_model_names_still_mean_claude(value: str, model: str) -> None:
    settings = load_settings(API | {"ANTOVA_LLM_MODEL": value})
    assert (settings.model, settings.provider) == (model, "anthropic")


@pytest.mark.parametrize("url", [
    "https://ai.example.vn/llm/v1", "http://localhost:9000/v1", "http://127.0.0.1:9000/v1",
])
def test_openai_model_accepts_safe_address(url: str) -> None:
    settings = load_settings(VNPT | {"ANTOVA_LLM_BASE_URL": url})
    assert (settings.provider, settings.base_url) == ("openai", url)


@pytest.mark.parametrize(("env", "name"), [
    ({"ANTOVA_AI_MODE": "that"}, "ANTOVA_AI_MODE"),
    ({"ANTOVA_AI_MODE": "api"}, "ANTOVA_LLM_API_KEY"),
    (API | {"ANTOVA_LLM_MODEL": "gemini/bi-mat"}, "ANTOVA_LLM_MODEL"),
    (API | {"ANTOVA_LLM_MODEL": "nha-cung-cap/v-pro"}, "ANTOVA_LLM_MODEL"),
    (API | {"ANTOVA_LLM_MODEL": "openai/"}, "ANTOVA_LLM_MODEL"),
    (VNPT, "ANTOVA_LLM_BASE_URL"),
    *[(VNPT | {"ANTOVA_LLM_BASE_URL": url}, "ANTOVA_LLM_BASE_URL") for url in (
        "http://ai.example.vn/v1", "http://localhost.example.vn/v1", "http://localhost@example.vn/v1",
        "https://ten:bi-mat@example.vn/v1", "ai.example.vn/v1", "https://", "https://example.vn:bi-mat/v1",
    )],
])
def test_bad_settings_stop_startup(monkeypatch: pytest.MonkeyPatch, env: dict[str, str], name: str) -> None:
    for key in ("ANTOVA_AI_MODE", "ANTOVA_LLM_MODEL", "ANTOVA_LLM_API_KEY", "ANTOVA_LLM_BASE_URL"):
        monkeypatch.delenv(key, raising=False)
    for key, value in env.items():
        monkeypatch.setenv(key, value)
    with pytest.raises(RuntimeError, match=name) as caught, TestClient(app):
        pass
    assert "bi-mat" not in str(caught.value)
