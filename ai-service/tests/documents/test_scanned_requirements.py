"""Requirements from scanned pages always go to needsReview, never to the list the scorer reads."""

from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.requirements import long_document
from app.shared import Page
from tests.test_long_document import PAGES, SectionLlm, extract


def scanned(number: int) -> list[dict[str, Any]]:
    return [page | {"scanned": page["page"] == number} for page in PAGES]


def test_old_messages_keep_their_shape() -> None:
    assert Page(page=1, text="a").model_dump() == {"page": 1, "text": "a"}
    assert Page(page=1, text="a", scanned=True).model_dump()["scanned"] is True


def test_short_document(client: TestClient, use_llm) -> None:
    pages = [{"page": 1, "text": "Hiệu lực 150 ngày"}, {"page": 2, "text": "Bảo hành < 12 tháng", "scanned": True}]
    plain = {"group": "giay_to", "metric": "other", "op": None, "value": None, "unit": None, "applies_to": [],
             "documents": [], "left_blank": False}
    found = [plain | {"name": "A", "page": 1, "quote": "Hiệu lực 150 ngày"},
             plain | {"name": "B", "page": 2, "quote": "Bảo hành < 12 tháng"}]
    use_llm({"criteria": found, "fixes": []})
    body = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages}).json()
    assert [item["name"] for item in body["requirements"]] == ["A"]
    assert [(item["name"], item["page"]) for item in body["needsReview"]] == [("B", 2)]
    assert "trang 2" in body["needsReview"][0]["reason"]


@pytest.fixture
def long_client(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> TestClient:
    monkeypatch.setattr(long_document, "SECTION_CHARS", 8_000)
    monkeypatch.setattr("tests.test_long_document.PAGES", scanned(2))
    return client


def test_long_document(long_client: TestClient) -> None:
    body = extract(long_client, SectionLlm()).json()
    assert [item["page"] for item in body["requirements"]] == [1, 3]
    assert [item["page"] for item in body["needsReview"]] == [2]
    assert "scan" in body["needsReview"][0]["reason"]


def test_problem_found_by_the_gate_is_kept_next_to_the_scan_warning(long_client: TestClient) -> None:
    [item] = extract(long_client, SectionLlm({2: {"value": 99}})).json()["needsReview"]
    assert "scan" in item["reason"]
    assert "99" in item["reason"]


def test_misread_threshold_on_a_scan_does_not_change_a_text_page(long_client: TestClient) -> None:
    validity = {"metric": "bid_validity"}
    body = extract(long_client, SectionLlm({1: validity | {"op": "=="}, 2: validity})).json()
    assert (body["requirements"][0]["op"], body["requirements"][0]["severity"]) == ("==", "Gây loại")
