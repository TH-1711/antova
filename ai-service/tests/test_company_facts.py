"""Trích chỉ số năng lực: chỉ đề xuất nào có câu trích và con số đúng trong giấy tờ mới được trả."""

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.errors import DocumentTooLong
from app.facts import service
from app.facts.router import router
from app.facts.schemas import FactsOutput, FactsRequest
from app.llm.deps import get_llm
from app.shared import Page

CONTRACT = "Hợp đồng số 12/2025. Giá trị hợp đồng: 1,2 tỷ đồng. Thời gian thực hiện: 90 ngày."


class Reply:
    def __init__(self, *facts: dict) -> None:
        self.facts = list(facts)
        self.sent = ""

    def ask(self, instructions, data, output):
        self.sent = data.model_dump_json()
        return FactsOutput.model_validate({"facts": self.facts})


def fact(**changes) -> dict:
    base = {"field": "contract.similar_value", "name": "HĐ 12/2025", "value": 1_200_000_000, "page": 1,
            "quote": "Giá trị hợp đồng: 1,2 tỷ đồng"}
    return base | changes


def run(llm: Reply, text: str = CONTRACT):
    return service.extract_facts(FactsRequest(pages=[Page(page=1, text=text)]), llm)


@pytest.mark.parametrize("value", [1_200_000_000, 1.2])
def test_takes_the_value_as_written_in_the_document(value):
    result = run(Reply(fact(value=value)))

    assert [(f.value, f.unit, f.page) for f in result.facts] == [(1_200_000_000, "VND", 1)]
    assert result.dropped == 0


@pytest.mark.parametrize("changes", [
    {"quote": "Giá trị hợp đồng: 9 tỷ đồng", "value": 9_000_000_000},
    {"value": 5_000_000_000},
    {"page": 2},
    {"field": "personnel.key_count", "value": 90, "quote": "Thời gian thực hiện: 90 ngày"},
])
def test_drops_what_the_document_does_not_show(changes):
    result = run(Reply(fact(**changes)))

    assert result.facts == []
    assert result.dropped == 1


def test_the_same_figure_twice_is_proposed_once():
    assert len(run(Reply(fact(), fact())).facts) == 1


def test_the_bid_price_never_reaches_the_model():
    llm = Reply()

    run(llm, "Giá dự thầu của chúng tôi: 987.654.321 VND.")

    assert "987.654.321" not in llm.sent


def test_a_document_too_long_for_one_call_is_refused(monkeypatch):
    monkeypatch.setattr(service, "MAX_CHARS", 10)

    with pytest.raises(DocumentTooLong):
        run(Reply())


def test_mock_mode_is_marked_as_sample():
    result = service.extract_facts(FactsRequest(pages=[Page(page=1, text="x")]), None)

    assert result.mode == "MOCK"
    assert all(f.name.startswith("[Mẫu]") for f in result.facts)


def test_the_contract_with_the_backend():
    app = FastAPI()
    app.include_router(router)
    app.dependency_overrides[get_llm] = lambda: None
    client = TestClient(app)

    body = client.post("/v1/company-facts", json={"pages": [{"page": 1, "text": "x", "scanned": True}]}).json()

    assert set(body) == {"mode", "facts", "dropped"}
    assert set(body["facts"][0]) == {"field", "name", "value", "unit", "page", "quote", "scanned"}
    assert client.post("/v1/company-facts", json={"pages": []}).status_code == 422
