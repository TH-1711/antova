"""/v1/agent-runs as the backend calls it: camelCase JSON, clear codes."""

import time
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.main import app
from tests.agents.helpers import closing, sample

URL = "/v1/agent-runs"


@pytest.fixture(autouse=True)
def no_database(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv("ANTOVA_AI_DATABASE_URL", raising=False)


def body(**changes) -> dict:
    ids = {"companyId": str(uuid4()), "bidId": str(uuid4()), "closingAt": closing()}
    return sample() | ids | {"agents": ["finance", "legal"]} | changes


def begin(client: TestClient, wanted: dict) -> dict:
    created = client.post(URL, json=wanted)
    assert created.status_code == 202, created.text
    assert created.headers["Location"] == f"{URL}/{created.json()['id']}"
    return wait(client, created.json()["id"], wanted["companyId"])


def wait(client: TestClient, run_id: str, company: str) -> dict:
    for _ in range(500):
        run = client.get(f"{URL}/{run_id}", params={"companyId": company}).json()
        if not run["busy"]:
            return run
        time.sleep(0.01)
    raise AssertionError("the run is still busy")


def reply(client: TestClient, run: dict, company: str, agent: str = "finance", **sent):
    return client.post(f"{URL}/{run['id']}/tasks/{agent}/replies", params={"companyId": company}, json=sent)


def test_run_matches_the_contract(client: TestClient) -> None:
    wanted = body()
    run = begin(client, wanted)
    assert set(run) == {"id", "bidId", "mode", "busy", "tasks", "interaction", "plan", "summary"}
    assert run["mode"] == "MOCK"
    task = run["tasks"][0]
    assert set(task) == {"agent", "section", "status", "version", "draft", "citations", "problems", "questions",
                         "error", "errorText", "interaction", "actions", "step", "consults"}
    # The names the backend and the interface read: what the agent waits for, and what may be sent.
    assert (run["interaction"], task["interaction"], task["actions"], task["step"]) == (
        "DECISION", "DECISION", ["APPROVE", "RETURN"], None,
    )
    assert task["citations"][0]["page"] == 20
    assert reply(client, run, wanted["companyId"], action="APPROVE", version=1).status_code == 202
    assert wait(client, run["id"], wanted["companyId"])["tasks"][0]["status"] == "DONE"


def test_question_and_answer(client: TestClient) -> None:
    wanted = body(facts=[])
    run = begin(client, wanted)
    assert set(run["tasks"][0]["questions"][0]) == {"capabilityKind", "question", "page"}
    assert (run["tasks"][0]["interaction"], run["tasks"][0]["actions"]) == ("ANSWER", ["ANSWER", "RETURN"])
    refused = reply(client, run, wanted["companyId"], action="APPROVE", version=1)
    assert (refused.status_code, refused.json()["detail"]["code"]) == (409, "QUESTIONS_OPEN")
    assert reply(client, run, wanted["companyId"], action="ANSWER", version=1, text="Yes").status_code == 202
    assert wait(client, run["id"], wanted["companyId"])["tasks"][0]["questions"] == []


def test_errors_have_a_code_and_words(client: TestClient) -> None:
    wanted = body()
    run = begin(client, wanted)
    company = wanted["companyId"]
    for response, status, code in (
        (client.get(f"{URL}/{run['id']}", params={"companyId": str(uuid4())}), 404, "RUN_NOT_FOUND"),
        (reply(client, run, company, agent="people", action="APPROVE", version=1), 404, "AGENT_NOT_FOUND"),
        (reply(client, run, company, action="APPROVE", version=7), 409, "DRAFT_CHANGED"),
        (client.post(URL, json=body(agents=["nobody"])), 404, "AGENT_NOT_FOUND"),
    ):
        detail = response.json()["detail"]
        assert (response.status_code, detail["code"]) == (status, code)
        assert detail["message"]


@pytest.mark.parametrize("change", [
    {"companyId": "x"}, {"agents": []}, {"requirements": []}, {"notes": ["a" * 301]},
    {"requirements": [{"name": "a", "condition": "a", "page": 1, "quote": "a"}]},
    {"closingAt": None}, {"closingAt": "2026-12-31T09:00:00"}, {"closingAt": "9999-12-31T23:59:59Z"},
])
def test_wrong_input_is_rejected(client: TestClient, change: dict) -> None:
    assert client.post(URL, json=body(**change)).status_code == 422


def test_return_needs_a_note(client: TestClient) -> None:
    wanted = body()
    assert reply(client, begin(client, wanted), wanted["companyId"], action="RETURN", version=1).status_code == 422


def test_api_mode_needs_a_database(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ANTOVA_AI_MODE", "api")
    monkeypatch.setenv("ANTOVA_LLM_API_KEY", "not-a-key")
    monkeypatch.setenv("ANTOVA_LLM_AGENTS", "claude")
    with TestClient(app) as client:
        response = client.post(URL, json=body())
    assert (response.status_code, response.json()["detail"]["code"]) == (503, "DATABASE_REQUIRED")


def test_the_run_the_backend_opens_is_taken_as_it_is_sent(client: TestClient) -> None:
    """The JSON of AgentRunStart and AgentReply in the backend, with the fields this service does not use."""
    run_id, company = str(uuid4()), str(uuid4())
    sent = {
        "runId": run_id, "companyId": company, "bidId": str(uuid4()), "closingAt": "2099-02-15T02:00:00Z",
        "agents": ["finance"],
        "tender": {"id": str(uuid4()), "code": "IB2500123456", "name": "Gia hạn bản quyền", "investor": "Trung tâm",
                   "category": "Phần mềm", "province": "Hà Nội", "estimatedPrice": 1800000000,
                   "closingAt": "2099-02-15T02:00:00Z"},
        "requirements": [{"group": "tai_chinh", "name": "Doanh thu", "condition": ">= 5 tỷ", "page": 1,
                          "quote": "Doanh thu tối thiểu"}],
        "facts": [{"id": str(uuid4()), "kind": "FINANCE", "name": "Doanh thu 2025", "detail": "",
                   "amount": 6200000000.00, "expiresOn": None}],
    }

    opened = client.post(URL, json=sent)
    again = client.post(URL, json=sent)

    assert (opened.status_code, again.status_code) == (202, 202)
    assert opened.json()["id"] == again.json()["id"] == run_id
    run = wait(client, run_id, company)
    assert run["tasks"][0]["agent"] == "finance" and run["tasks"][0]["interaction"] in ("ANSWER", "DECISION")
    version = run["tasks"][0]["version"]
    reply = {"action": "RETURN", "version": version, "text": "Nêu rõ năm", "acceptProblems": False,
             "closingAt": "2099-03-01T02:00:00Z"}
    returned = client.post(f"{URL}/{run_id}/tasks/finance/replies", params={"companyId": company}, json=reply)
    assert returned.status_code == 202
    assert wait(client, run_id, company)["tasks"][0]["version"] == version + 1


def test_the_orchestrator_leaves_out_departments_with_no_requirement_and_sums_up(client: TestClient) -> None:
    revenue = {"group": "tai_chinh", "name": "Doanh thu bình quân", "page": 50, "condition": "Từ 5 tỷ đồng trở lên",
               "quote": "Doanh thu bình quân tối thiểu 5 tỷ đồng"}
    wanted = body(agents=["finance", "technical", "people", "legal"], requirements=[revenue])

    run = begin(client, wanted)

    assert [task["agent"] for task in run["tasks"]] == ["finance"]
    assert [item["agent"] for item in run["plan"]["assigned"]] == ["finance"] and run["plan"]["fallback"] is False
    assert [item["agent"] for item in run["plan"]["skipped"]] == ["technical", "people", "legal"]
    assert all(item["reason"] for item in run["plan"]["skipped"])
    assert run["summary"]["text"] and run["summary"]["nextSteps"] and run["summary"]["fallback"] is False
    log = client.get(f"{URL}/{run['id']}/events", params={"companyId": wanted["companyId"]}).json()["events"]
    kinds = [line["kind"] for line in log]
    assert kinds[:2] == ["PLAN", "RUN_STARTED"] and kinds[-1] == "SUMMARY"
