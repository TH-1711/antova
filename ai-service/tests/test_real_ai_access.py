"""Lớp chặn thứ hai: ở chế độ api, thiếu cờ realAiAllowed của backend thì không gọi mô hình."""

import pytest
from fastapi.testclient import TestClient

CITATION = {"page": 51, "quote": "quy mô tối thiểu"}
COMMANDS = ["requirement-extractions", "drafts", "answers", "risk-scans"]


REPLIES = {
    "requirement-extractions": {"requirements": [
        {"name": "Hợp đồng", "condition": "900 triệu", "severity": "Gây loại"} | CITATION]},
    "drafts": {"content": "Nội dung", "citations": [CITATION]},
    "answers": {"found": True, "answer": "Có", "citations": [CITATION]},
    "risk-scans": {"warnings": []},
}


@pytest.mark.parametrize("command", COMMANDS)
@pytest.mark.parametrize("flag", [{}, {"realAiAllowed": False}])
def test_api_mode_refuses_without_flag(client: TestClient, use_llm, bodies: dict, command: str, flag: dict) -> None:
    llm = use_llm(REPLIES[command])
    response = client.post(f"/v1/{command}", json=bodies[command] | flag)
    assert response.status_code == 403
    assert "chưa được bật" in response.json()["detail"]
    assert llm.received == []


@pytest.mark.parametrize("command", COMMANDS)
def test_api_mode_runs_with_flag_and_hides_it_from_model(
    client: TestClient, use_llm, bodies: dict, command: str
) -> None:
    llm = use_llm(REPLIES[command])
    response = client.post(f"/v1/{command}", json=bodies[command] | {"realAiAllowed": True})
    assert response.status_code == 200
    assert response.json()["mode"] == "API"
    assert "realAiAllowed" not in llm.received[0].model_dump_json(by_alias=True)


@pytest.mark.parametrize("command", COMMANDS)
@pytest.mark.parametrize("flag", [{}, {"realAiAllowed": False}, {"realAiAllowed": True}])
def test_mock_mode_ignores_flag(client: TestClient, bodies: dict, command: str, flag: dict) -> None:
    response = client.post(f"/v1/{command}", json=bodies[command] | flag)
    assert response.status_code == 200
    assert response.json()["mode"] == "MOCK"


def test_mode_matches_backend_contract(client: TestClient, use_llm) -> None:
    assert client.get("/v1/mode").json() == {"mode": "MOCK"}
    use_llm({})
    assert client.get("/v1/mode").json() == {"mode": "API"}
