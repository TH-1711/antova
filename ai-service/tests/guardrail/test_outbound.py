"""What leaves for a model: nothing without a label, no bid price, no unit price, and only what the task needs."""

import importlib
import json
import logging
import pkgutil
import unicodedata
from typing import Annotated, Any, ClassVar, get_args
from uuid import uuid4

import httpx
import pytest
from fastapi.testclient import TestClient

import app as app_package
from app.agents.worker import ReviewWithAnswers, WriteTask
from app.answers.schemas import AnswerRequest
from app.config import Settings
from app.core.labels import Destination, Label, Purpose, unlabeled
from app.drafts.agent import numbered
from app.drafts.schemas import Brief, CapabilityKind, PreviousDraft
from app.embedding.deps import get_search
from app.embedding.search import ClauseSearch
from app.embedding.store import MemoryIndex
from app.errors import PriceInText
from app.facts.schemas import FactsRequest
from app.llm.client import ClaudeLlm
from app.llm.deps import get_llm, get_rewriter
from app.llm.masking import MASK
from app.llm.outbound import RULES, prepare
from app.main import app as service
from app.model.run import Answered
from app.shared import ApiModel, BidContext, DraftKind, Page

QUOTE = "Có quy mô tối thiểu: 900.000.000 VND"
SECRETS = ("4800000000", "4.800.000.000", "185000000", "001099012345")
CAPABILITIES = [
    {"kind": "PERSONNEL", "name": "Kỹ sư A", "detail": "CCCD 001099012345"},
    {"kind": "FINANCE", "name": "Doanh thu 2026", "detail": "", "amount": 6200000000},
    {"kind": "FINANCE", "name": "Giá dự thầu", "detail": "", "amount": 4800000000},
    {"kind": "CONTRACT", "name": "Hợp đồng A", "detail": "Giá dự thầu lần này là 4.800.000.000 đồng", "amount": 950000000},
    {"kind": "PRODUCT", "name": "Máy chủ", "detail": "Chính hãng", "amount": 185000000},
    {"kind": "DOCUMENT", "name": "Giấy phép kinh doanh", "detail": ""},
]
LOSS = {"id": "l1", "title": "Trượt thầu", "category": "Phần mềm", "reason": "Giá dự thầu 4.800.000.000 đồng", "lesson": "x"}
CITATION = {"page": 51, "quote": QUOTE}


@pytest.fixture
def full(context: dict[str, Any]) -> dict[str, Any]:
    return context | {"capabilities": CAPABILITIES}


def kinds_in(sent: str) -> set[str]:
    return {item["kind"] for item in json.loads(sent)["context"]["capabilities"]}


@pytest.mark.parametrize(("path", "body", "reply"), [
    ("/v1/answers", {"question": "Bảo hành bao lâu?", "pages": [CITATION | {"text": QUOTE}]},
     {"found": True, "answer": "x", "citations": [CITATION]}),
    ("/v1/risk-scans", {"lossCases": [LOSS], "drafts": [{"kind": "TECHNICAL", "content": "Chào giá 4.800.000.000 đồng"}]},
     {"warnings": []}),
    *(("/v1/drafts", {"kind": kind}, {"content": "x", "citations": [CITATION]}) for kind in get_args(DraftKind)),
])
def test_no_feature_sends_a_secret(
    client: TestClient, use_llm: Any, full: dict[str, Any], path: str, body: dict[str, Any], reply: dict[str, Any],
) -> None:
    llm = use_llm(reply)
    assert client.post(path, json={"context": full} | body).status_code == 200
    assert [secret for secret in SECRETS if secret in llm.sent[0]] == []
    assert QUOTE in llm.sent[0]


@pytest.mark.parametrize("kind", get_args(DraftKind))
def test_a_draft_gets_every_kind_of_capability(
    client: TestClient, use_llm: Any, full: dict[str, Any], kind: DraftKind,
) -> None:
    """With a kind left out, the model wrote that the company meets what the tender asks for, true or not."""
    llm = use_llm({"content": "x", "citations": [CITATION]})
    client.post("/v1/drafts", json={"kind": kind, "context": full})
    assert kinds_in(llm.sent[0]) == set(get_args(CapabilityKind))


def test_a_kind_that_the_rules_leave_out_is_not_sent(full: dict[str, Any], monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setitem(RULES.needs, "ANSWER", frozenset({"CONTRACT"}))
    assert kinds_in(prepare(AnswerRequest(question="Bảo hành?", context=full), Destination.VNPT)) == {"CONTRACT"}


def test_other_amounts_still_reach_the_model(full: dict[str, Any]) -> None:
    sent = prepare(AnswerRequest(question="Đủ doanh thu không?", context=full), Destination.VNPT)
    amounts = {item["name"]: item["amount"] for item in json.loads(sent)["context"]["capabilities"]}
    assert amounts == {
        "Kỹ sư A": None, "Doanh thu 2026": 6200000000, "Giá dự thầu": None, "Hợp đồng A": 950000000, "Máy chủ": None,
        "Giấy phép kinh doanh": None,
    }


def test_the_price_is_found_when_the_name_and_the_detail_share_it(context: dict[str, Any]) -> None:
    """Each text alone looks harmless. The name is written in separate accents, the way some machines type it."""
    fact = {"kind": "FINANCE", "name": unicodedata.normalize("NFD", "Giá dự thầu"), "detail": "4,8 tỷ đồng, đã duyệt"}
    data = AnswerRequest(question="Ổn không?", context=context | {"capabilities": [fact]})
    [capability] = json.loads(prepare(data, Destination.VNPT))["context"]["capabilities"]
    assert capability["detail"] == f"{MASK}, đã duyệt"


@pytest.mark.parametrize("search", [None, ClauseSearch(MemoryIndex())])
def test_a_question_with_the_bid_price_never_leaves(
    client: TestClient, full: dict[str, Any], search: ClauseSearch | None,
) -> None:
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return httpx.Response(500)

    llm = ClaudeLlm(Settings(mode="api", api_key="khoa-gia", foreign_model=True), httpx.MockTransport(handler))
    service.dependency_overrides[get_llm] = lambda: llm
    # The question is rewritten before it is answered, so both ways out are closed here.
    service.dependency_overrides[get_rewriter] = lambda: llm
    service.dependency_overrides[get_search] = lambda: search
    pages = [{"page": number, "text": "Bảo đảm dự thầu. " * 200} for number in range(1, 20)]
    response = client.post("/v1/answers", json={
        "question": "Giá dự thầu của công ty là 4,8 tỷ đồng, ổn không?", "context": full, "pages": pages,
    })
    assert response.status_code == 422
    assert "giá dự thầu" in response.json()["detail"]
    assert "4,8" not in response.json()["detail"]
    assert seen == []


def test_company_papers_are_not_public_even_though_they_travel_as_pages() -> None:
    page = Page(page=1, text="Giá dự thầu: 4.800.000.000 đồng. Doanh thu bình quân 6.200.000.000 đồng.")
    sent = prepare(FactsRequest(pages=[page]), Destination.VNPT)
    assert "4.800.000.000" not in sent
    assert "6.200.000.000" in sent


def test_whose_question_it_is_stays_here(full: dict[str, Any]) -> None:
    company, tender = uuid4(), uuid4()
    data = AnswerRequest(question="Ổn không?", context=full, company_id=company, tender_id=tender, loss_cases=[LOSS])
    sent = prepare(data, Destination.VNPT)
    assert str(company) not in sent and str(tender) not in sent
    assert json.loads(sent)["lossCases"][0]["reason"] == f"Giá dự thầu {MASK}"


def test_an_amount_of_the_tender_is_not_a_secret(full: dict[str, Any]) -> None:
    question = "Giá dự thầu 900.000.000 đồng có phải mức tối thiểu không?"
    assert question in prepare(AnswerRequest(question=question, context=full), Destination.VNPT)


def test_the_writer_can_still_fix_a_draft_that_shows_the_price(full: dict[str, Any]) -> None:
    """Refusing it would leave the agent stuck on the very draft it has to repair."""
    previous = PreviousDraft(content="Chúng tôi chào 4.800.000.000 đồng.")
    task = WriteTask(
        kind="CAPABILITY", context=numbered(BidContext.model_validate(full)), brief=Brief(previous=previous),
        tool_results={"rank_contracts": ["Giá dự thầu 4.800.000.000 đồng"]},
        answers=[Answered(questions=["Có mấy kỹ sư?"], answer="7")],
    )
    sent = json.loads(prepare(task, Destination.CLAUDE))
    assert sent["brief"]["previous"]["content"] == f"Chúng tôi chào {MASK}."
    assert sent["toolResults"] == {"rank_contracts": [f"Giá dự thầu {MASK}"]}
    assert sent["answers"] == [{"questions": ["Có mấy kỹ sư?"], "answer": "7"}]
    # The agent keeps working with what the company gave it.
    assert previous.content == "Chúng tôi chào 4.800.000.000 đồng."


def test_a_note_with_the_bid_price_is_refused(full: dict[str, Any]) -> None:
    brief = Brief(preferences=["Nhấn mạnh giá dự thầu 4,8 tỷ đồng"])
    task = WriteTask(
        kind="CAPABILITY", context=numbered(BidContext.model_validate(full)), brief=brief, tool_results={}, answers=[],
    )
    with pytest.raises(PriceInText):
        prepare(task, Destination.VNPT)


def test_our_own_machine_gets_everything(full: dict[str, Any]) -> None:
    data = AnswerRequest(question="Giá dự thầu 4,8 tỷ đồng ổn không?", context=full)
    assert prepare(data, Destination.LOCAL) == data.model_dump_json(by_alias=True)


def test_the_log_has_counts_and_no_data(full: dict[str, Any], caplog: pytest.LogCaptureFixture) -> None:
    with caplog.at_level(logging.INFO, logger="app.llm.outbound"):
        prepare(AnswerRequest(question="Bảo hành?", context=full), Destination.VNPT)
    assert caplog.messages == ["Data sent: purpose=ANSWER destination=VNPT dropped=2 masked=1 price=1"]


def packets(model: type[ApiModel] = ApiModel) -> list[type[ApiModel]]:
    """Every type of the service that is sent to a model."""
    found = [model] if model.sent_for and model.__module__.startswith("app.") else []
    return [*found, *(packet for child in model.__subclasses__() for packet in packets(child))]


def test_every_packet_is_labeled_and_every_purpose_is_used() -> None:
    for module in pkgutil.walk_packages(app_package.__path__, "app."):
        importlib.import_module(module.name)
    assert ReviewWithAnswers in packets()
    assert {packet.__name__: unlabeled(packet) for packet in packets() if unlabeled(packet)} == {}
    assert {packet.sent_for for packet in packets()} == set(Purpose)


class Undeclared(ApiModel):
    text: Annotated[str, Label.PUBLIC]


class Forgotten(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.ANSWER

    text: Annotated[str, Label.PUBLIC]
    unit_price: int


@pytest.mark.parametrize(("data", "message"), [
    (Undeclared(text="x"), "Undeclared"), (Forgotten(text="x", unit_price=5), "Forgotten.unit_price"),
])
@pytest.mark.parametrize("destination", list(Destination))
def test_data_nobody_thought_about_is_not_sent(data: ApiModel, message: str, destination: Destination) -> None:
    with pytest.raises(TypeError, match=message):
        prepare(data, destination)
