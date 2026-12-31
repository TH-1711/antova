"""Chỉ backend có khóa nội bộ mới gọi được. Các test khác dùng fixture client, vốn luôn gửi đúng khóa."""

import logging

import pytest
from fastapi.testclient import TestClient

from app.config import load_settings
from app.main import app
from tests.conftest import KEY

# Viết thẳng tên header, vì đây là hợp đồng với AiClient. AiClientTest của backend giữ cùng tên này.
HEADER = "X-Antova-Ai-Key"
COMMANDS = ["requirement-extractions", "drafts", "answers", "risk-scans"]
WRONG_KEYS = [None, "", "khoa-sai", KEY + "x", KEY[:-1], "khóa"]
API = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "khoa-llm-gia"}


def set_key(client: TestClient, key: str | None) -> None:
    client.headers.encoding = "utf-8"
    client.headers.pop(HEADER, None)
    if key is not None:
        client.headers[HEADER] = key


@pytest.mark.parametrize("command", COMMANDS)
@pytest.mark.parametrize("key", WRONG_KEYS)
def test_command_without_right_key_never_reaches_model(
    client: TestClient, use_llm, bodies: dict, command: str, key: str | None
) -> None:
    llm = use_llm({})
    set_key(client, key)
    response = client.post(f"/v1/{command}", json=bodies[command] | {"realAiAllowed": True})
    assert response.status_code == 401
    assert llm.received == []


@pytest.mark.parametrize("command", COMMANDS)
def test_mock_mode_checks_key_once_it_is_set(client: TestClient, bodies: dict, command: str) -> None:
    set_key(client, None)
    assert client.post(f"/v1/{command}", json=bodies[command]).status_code == 401
    set_key(client, KEY)
    assert client.post(f"/v1/{command}", json=bodies[command]).json()["mode"] == "MOCK"


def test_every_path_except_health_needs_key(client: TestClient) -> None:
    set_key(client, None)
    paths = app.openapi()["paths"]
    assert "/v1/mode" in paths
    for path, methods in paths.items():
        for method in methods:
            expected = 200 if path == "/health" else 401
            assert client.request(method, path).status_code == expected, path
    for path in ("/docs", "/openapi.json", "/khong-co"):
        assert client.get(path).status_code == 401, path
    assert client.get("/health").json() == {"status": "ok"}


def test_mock_without_key_needs_no_setup(monkeypatch: pytest.MonkeyPatch, bodies: dict) -> None:
    monkeypatch.setenv("ANTOVA_AI_MODE", "mock")
    monkeypatch.setenv("ANTOVA_AI_INTERNAL_KEY", "")
    with TestClient(app) as client:
        for command in COMMANDS:
            assert client.post(f"/v1/{command}", json=bodies[command]).status_code == 200


@pytest.mark.parametrize("key", [{}, {"ANTOVA_AI_INTERNAL_KEY": "  "}])
def test_api_mode_without_key_stops_at_startup(monkeypatch: pytest.MonkeyPatch, key: dict) -> None:
    monkeypatch.delenv("ANTOVA_AI_INTERNAL_KEY", raising=False)
    for name, value in (API | key).items():
        monkeypatch.setenv(name, value)
    with pytest.raises(RuntimeError, match="ANTOVA_AI_INTERNAL_KEY"), TestClient(app):
        pass


def test_key_stays_out_of_logs_and_errors(client: TestClient, caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level(logging.DEBUG)
    assert client.get("/v1/mode").status_code == 200
    set_key(client, "khoa-sai")
    refused = client.get("/v1/mode")
    assert "ANTOVA_AI_INTERNAL_KEY" in caplog.text
    for text in (caplog.text, refused.text):
        assert KEY not in text
        assert "khoa-sai" not in text


def test_bad_key_is_reported_without_its_value() -> None:
    assert "bi-mat" not in repr(load_settings(API | {"ANTOVA_AI_INTERNAL_KEY": "bi-mat"}))
    with pytest.raises(RuntimeError, match="ANTOVA_AI_INTERNAL_KEY") as error:
        load_settings(API | {"ANTOVA_AI_INTERNAL_KEY": "bí-mật"})
    assert "bí-mật" not in str(error.value)
