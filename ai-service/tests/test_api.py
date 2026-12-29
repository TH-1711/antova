from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health() -> None:
    assert client.get("/health").json() == {"status": "ok"}


def test_extraction_matches_backend_contract() -> None:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB2500123456"}).json()
    assert set(body["requirements"][0]) == {"name", "condition", "page", "quote", "severity"}
