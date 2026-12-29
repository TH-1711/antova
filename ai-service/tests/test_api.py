import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

from app.main import app
from app.requirements.schemas import Requirement

client = TestClient(app)


def test_health() -> None:
    assert client.get("/health").json() == {"status": "ok"}


def test_extraction_matches_backend_contract() -> None:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB2500123456"}).json()
    assert set(body["requirements"][0]) == {"name", "condition", "page", "quote", "severity"}


def test_wrong_field_name_is_rejected() -> None:
    response = client.post("/v1/requirement-extractions", json={"code": "IB2500123456"})
    assert response.status_code == 422


@pytest.mark.parametrize(("field", "limit"), [("name", 300), ("condition", 1000), ("quote", 2000), ("severity", 50)])
def test_requirement_fits_database_columns(field: str, limit: int) -> None:
    valid = {"name": "a", "condition": "a", "page": 1, "quote": "a", "severity": "a"}
    Requirement(**valid | {field: "a" * limit})
    with pytest.raises(ValidationError):
        Requirement(**valid | {field: "a" * (limit + 1)})
