"""/v1/work-packages: gói việc mà agent của phòng chuẩn bị cho một task."""

import pytest
from fastapi.testclient import TestClient

URL = "/v1/work-packages"
AGENT = {
    "department": "Pháp chế", "name": "Agent Pháp chế", "rules": "Không bịa giấy tờ.",
    "steps": ["READ_REQUIREMENTS", "USE_TOOLS", "ASK_IF_MISSING", "PROPOSE_DELEGATION", "DRAFT"],
    "tools": ["CHECK_EXPIRY", "RANK_CONTRACTS", "PROPOSE_TASK"],
}
TASK = {"title": "Chuẩn bị hồ sơ pháp lý", "detail": "Đăng ký doanh nghiệp còn hiệu lực.", "actionCode": "A02"}
FINANCE = {"code": "FINANCE", "name": "Tài chính"}


@pytest.fixture
def request_body(context: dict) -> dict:
    return {"agent": dict(AGENT), "task": dict(TASK), "context": context, "departments": [FINANCE]}


def ask(client: TestClient, body: dict) -> dict:
    response = client.post(URL, json=body)
    assert response.status_code == 200, response.text
    return response.json()


def test_mock_result_matches_contract(client: TestClient, request_body: dict) -> None:
    body = ask(client, request_body)
    assert set(body) == {"mode", "content", "checklist", "citations", "missing", "proposals", "notes"}
    assert body["mode"] == "MOCK"
    assert set(body["checklist"][0]) == {"text", "done", "page"}
    assert body["proposals"][0]["departmentCode"] == "FINANCE"


def test_tools_run_by_code_only_when_enabled(client: TestClient, request_body: dict) -> None:
    request_body["closingOn"] = "2027-02-15"
    request_body["context"]["capabilities"][0]["expiresOn"] = "2027-02-01"
    assert ask(client, request_body)["notes"] == [
        "Hết hạn trước ngày đóng thầu: Hợp đồng A (01/02/2027).",
        "Hợp đồng lớn nhất thứ 1: Hợp đồng A.",
    ]
    request_body["agent"]["tools"] = []
    body = ask(client, request_body)
    assert body["notes"] == [] and body["proposals"] == []


def test_asks_only_when_data_is_missing(client: TestClient, request_body: dict) -> None:
    assert ask(client, request_body)["missing"] == []
    request_body["context"]["capabilities"] = []
    assert ask(client, request_body)["missing"]
    request_body["agent"]["steps"] = ["DRAFT"]
    assert ask(client, request_body)["missing"] == []


def test_rejects_unknown_tool(client: TestClient, request_body: dict) -> None:
    request_body["agent"]["tools"] = ["DELETE_ALL"]
    assert client.post(URL, json=request_body).status_code == 422
