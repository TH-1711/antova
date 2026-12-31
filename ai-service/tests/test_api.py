import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

from app.requirements.schemas import Requirement


def test_health(client: TestClient) -> None:
    assert client.get("/health").json() == {"status": "ok"}


def test_extraction_matches_backend_contract(client: TestClient) -> None:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB2500123456"}).json()
    assert body["mode"] == "MOCK"
    assert set(body["requirements"][0]) == {"name", "condition", "page", "quote", "severity", "field"}
    assert [r["field"] for r in body["requirements"]] == ["company.similar_contract_amount", "bid_security.days"]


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
    assert set(body["warnings"][0]) == {"title", "detail", "severity", "lossCaseId", "page", "quote"}


@pytest.mark.parametrize("path", ["requirement-extractions", "drafts", "answers", "risk-scans"])
def test_wrong_field_name_is_rejected(client: TestClient, path: str) -> None:
    assert client.post(f"/v1/{path}", json={"code": "IB2500123456"}).status_code == 422


@pytest.mark.parametrize(("field", "limit"), [("name", 300), ("condition", 1000), ("quote", 2000), ("severity", 50)])
def test_requirement_fits_database_columns(field: str, limit: int) -> None:
    valid = {"name": "a", "condition": "a", "page": 1, "quote": "a", "severity": "a"}
    Requirement(**valid | {field: "a" * limit})
    with pytest.raises(ValidationError):
        Requirement(**valid | {field: "a" * (limit + 1)})
