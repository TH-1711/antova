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


OUTPUT = {
    "content": "Bản nháp", "usedRequirements": [1, 9],
    "checklist": [{"text": "Hợp đồng tương tự", "done": True, "requirement": 1},
                  {"text": "Việc khác", "done": False, "requirement": 7}],
    "missing": [{"question": "Cần biên bản nghiệm thu", "requirement": 1},
                {"question": "Giá dự thầu là bao nhiêu?", "requirement": None}],
    "proposals": [{"departmentCode": "FINANCE", "title": "Bảo lãnh", "detail": "Xin bảo lãnh dự thầu."},
                  {"departmentCode": "UNKNOWN", "title": "Việc lạ", "detail": "Phòng không có."}],
}


def test_api_mode_keeps_only_what_code_can_trust(client: TestClient, use_llm, request_body: dict) -> None:
    llm = use_llm(OUTPUT)
    body = ask(client, request_body)
    assert body["mode"] == "API"
    assert body["citations"] == [{"page": 51, "quote": "Có quy mô tối thiểu: 900.000.000 VND"}]
    assert [item["page"] for item in body["checklist"]] == [51, None]
    assert [q["question"] for q in body["missing"]] == ["Cần biên bản nghiệm thu"]
    assert [p["departmentCode"] for p in body["proposals"]] == ["FINANCE"]
    assert "proposals là việc phải nhờ phòng khác" in llm.instructions[0]


def test_disabled_steps_drop_questions_and_proposals(client: TestClient, use_llm, request_body: dict) -> None:
    request_body["agent"]["steps"] = ["DRAFT"]
    llm = use_llm(OUTPUT)
    body = ask(client, request_body)
    assert body["missing"] == [] and body["proposals"] == []
    assert "Để proposals rỗng" in llm.instructions[0]


def test_price_typed_in_the_task_is_never_sent(client: TestClient, use_llm, request_body: dict) -> None:
    request_body["task"]["detail"] = "Giá dự thầu của công ty là 1.250.000.000 VND."
    llm = use_llm(OUTPUT)
    assert client.post(URL, json=request_body).status_code == 422
    assert llm.sent == []


def test_price_written_by_the_model_rejects_the_run(client: TestClient, use_llm, request_body: dict) -> None:
    use_llm(OUTPUT | {"content": "Giá dự thầu của chúng tôi là 1.250.000.000 VND."})
    assert client.post(URL, json=request_body).status_code == 502


def test_number_without_source_is_reported(client: TestClient, use_llm, request_body: dict) -> None:
    use_llm(OUTPUT | {"content": "Công ty có 47 kỹ sư."})
    assert any("47" in note for note in ask(client, request_body)["notes"])