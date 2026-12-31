"""Khởi động trong tiến trình mới, vì LiteLLM chỉ tự tải và tự đọc .env ở lần import đầu tiên."""

import os
import subprocess
import sys
from pathlib import Path

# Ghi lại mọi lần tìm địa chỉ mạng, kể cả ở luồng nền và khi lỗi bị nuốt.
BLOCK_NETWORK = """
import os, socket, sys
from fastapi.testclient import TestClient
calls = []
def refuse(*args, **_):
    # create_connection nhận (máy, cổng), getaddrinfo nhận tên máy.
    calls.append(args[0][0] if isinstance(args[0], tuple) else args[0])
    raise OSError("chặn mạng")
socket.getaddrinfo = socket.create_connection = refuse
before = set(os.environ)
"""

MOCK = BLOCK_NETWORK + """
from app.main import app
with TestClient(app) as client:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1"}).json()
assert body["mode"] == "MOCK"
assert calls == [], calls
assert "litellm" not in sys.modules
"""

API = BLOCK_NETWORK + """
from app.llm.client import LiteLlm
from app.main import app
from app.requirements.schemas import ExtractionOutput
from app.shared import Page
with TestClient(app):
    assert isinstance(app.state.llm, LiteLlm)
    assert calls == [], calls
    assert set(os.environ) - before <= {"LITELLM_MODE", "LITELLM_OFFLINE_MODE", "LITELLM_LOCAL_MODEL_COST_MAP"}
    try:
        app.state.llm.ask("Trích", Page(page=1, text="a"), ExtractionOutput)
    except Exception as error:
        assert "Không kết nối" in str(error), repr(error)
assert set(calls) == {"api.anthropic.com"}, calls
"""


def run(code: str, **env: str) -> None:
    clean = {name: value for name, value in os.environ.items() if not name.startswith(("ANTOVA_", "LITELLM_"))}
    result = subprocess.run(
        [sys.executable, "-c", code], cwd=Path(__file__).parents[1], env=clean | env | {"PYTHONUTF8": "1"},
        capture_output=True, encoding="utf-8", timeout=90,
    )
    assert result.returncode == 0, result.stderr


def test_mock_mode_never_touches_network_or_litellm() -> None:
    run(MOCK, ANTOVA_AI_MODE="mock")


def test_api_mode_only_contacts_the_provider() -> None:
    run(API, ANTOVA_AI_MODE="api", ANTOVA_LLM_API_KEY="khoa-gia")
