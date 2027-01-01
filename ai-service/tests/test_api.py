import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

from app.requirements.schemas import Requirement


def test_health(client: TestClient) -> None:
    assert client.get("/health").json() == {"status": "ok"}


def test_extraction_matches_backend_contract(client: TestClient) -> None:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB2500123456"}).json()
    assert body["mode"] == "MOCK"
    # REL-02: the first sample requirement also carries a threshold for the scorer, plus the gate fields.
    assert set(body["requirements"][0]) >= {"name", "condition", "page", "quote", "severity", "metric", "op",
                                            "value", "unit"}


def test_draft_matches_backend_contract(client: TestClient, context: dict) -> None:
    body = client.post("/v1/drafts", json={"kind": "TECHNICAL", "context": context}).json()
    assert set(body) == {"mode", "content", "citations"}
    assert body["citations"] == [{"page": 51, "quote": "Có quy mô tối thiểu: 900.000.000 VND"}]


def test_answer_matches_backend_contract(client: TestClient, context: dict) -> None:
    body = client.post("/v1/answers", json={"question": "Cần gì?", "context": context, "pages": []}).json()
    assert set(body) == {"mode", "found", "answer", "citations"}
    assert body["found"] is True


def test_risk_scan_matches_backend_contract(client: TestClient, context: dict) -> None:
    case = {"id": "l1", "title": "Ca A", "category": "Phần mềm", "reason": "Thiếu", "lesson": "Đủ", "shared": True}
    body = client.post("/v1/risk-scans", json={"context": context, "drafts": [], "lossCases": [case]}).json()
    assert set(body) == {"mode", "warnings"}
    warning = body["warnings"][0]
    assert set(warning) == {"title", "detail", "severity", "lossCaseId", "page", "quote", "explanation"}
    assert set(warning["explanation"]) == {"lossCase", "requirement", "sameCategory", "checks"}
    assert warning["explanation"]["lossCase"] == {k: v for k, v in case.items() if k != "shared"}
    assert warning["explanation"]["requirement"] == {
        "name": "Hợp đồng tương tự", "condition": ">= 900 triệu", "page": 51,
        "quote": "Có quy mô tối thiểu: 900.000.000 VND",
    }
    assert warning["explanation"]["checks"] == ["LOSS_CASE_EXISTS", "QUOTE_IN_REQUIREMENT"]
    assert warning["explanation"]["sameCategory"] is True


@pytest.mark.parametrize("path", ["requirement-extractions", "drafts", "draft-reviews", "answers", "risk-scans"])
def test_wrong_field_name_is_rejected(client: TestClient, path: str) -> None:
    assert client.post(f"/v1/{path}", json={"code": "IB2500123456"}).status_code == 422


@pytest.mark.parametrize(("field", "limit"), [("name", 300), ("condition", 1000), ("quote", 2000), ("severity", 50)])
def test_requirement_fits_database_columns(field: str, limit: int) -> None:
    valid = {"name": "a", "condition": "a", "page": 1, "quote": "a", "severity": "a"}
    Requirement(**valid | {field: "a" * limit})
    with pytest.raises(ValidationError):
        Requirement(**valid | {field: "a" * (limit + 1)})
