"""/v1/drafts có brief: dặn dò, câu hỏi khi thiếu dữ liệu, sửa bản trước."""

import pytest
from fastapi.testclient import TestClient

QUOTE = "Có quy mô tối thiểu: 900.000.000 VND"
ASKED = {"capabilityKind": "CONTRACT", "question": "Cần hợp đồng phần mềm từ 900 triệu", "page": 51}


def draft(client: TestClient, context: dict, kind: str = "CAPABILITY", **brief: object) -> dict:
    response = client.post("/v1/drafts", json={"kind": kind, "context": context, "brief": brief})
    assert response.status_code == 200, response.text
    return response.json()


def test_mock_result_matches_contract(client: TestClient, context: dict) -> None:
    body = draft(client, context, kind="PERSONNEL", canAsk=True, preferences=["Viết ngắn"])
    assert set(body) == {"mode", "content", "citations", "missing"}
    assert set(body["missing"][0]) == {"capabilityKind", "question", "page"}
    assert body["missing"][0]["capabilityKind"] == "PERSONNEL"
    assert "Viết ngắn" in body["content"]


def test_mock_does_not_ask_when_data_exists_or_asking_is_off(client: TestClient, context: dict) -> None:
    assert draft(client, context, canAsk=True)["missing"] == []
    assert draft(client, context, kind="PERSONNEL")["missing"] == []


def test_request_without_brief_reaches_the_model_unchanged(client: TestClient, use_llm, context: dict) -> None:
    llm = use_llm({"content": "Nội dung", "citations": [{"page": 51, "quote": QUOTE}]})
    body = client.post("/v1/drafts", json={"kind": "CAPABILITY", "context": context}).json()
    assert set(body) == {"mode", "content", "citations"}
    assert set(llm.data[0]) == {"kind", "context"}
    assert "number" not in llm.data[0]["context"]["requirements"][0]


def test_citations_come_from_the_requirements(client: TestClient, use_llm, context: dict) -> None:
    use_llm({"content": "Nội dung", "usedRequirements": [1, 1, 9, 0]})
    assert draft(client, context)["citations"] == [{"page": 51, "quote": QUOTE}]


def test_model_receives_the_brief(client: TestClient, use_llm, context: dict) -> None:
    llm = use_llm({"content": "Bản sửa", "usedRequirements": [1]})
    previous = {"content": "Bản cũ", "issues": [{"level": "BLOCKER", "text": "Thiếu giá trị"}], "note": "Ngắn hơn"}
    draft(client, context, preferences=["Viết ngắn"], previous=previous)
    assert llm.data[0]["brief"]["preferences"] == ["Viết ngắn"]
    assert llm.data[0]["brief"]["previous"]["issues"][0]["text"] == "Thiếu giá trị"
    assert "brief.previous" in llm.instructions[0]
    assert "missing" not in llm.instructions[0]


@pytest.mark.parametrize(("item", "kept"), [
    (ASKED, [ASKED]),
    (ASKED | {"page": 7}, [ASKED | {"page": None}]),
    (ASKED | {"capabilityKind": "PERSONNEL"}, []),
    (ASKED | {"question": "Giá dự thầu của công ty là bao nhiêu?"}, []),
    (ASKED | {"question": "Giá trị hợp đồng đã nghiệm thu?"}, [ASKED | {"question": "Giá trị hợp đồng đã nghiệm thu?"}]),
])
def test_only_allowed_questions_are_returned(
    client: TestClient, use_llm, context: dict, item: dict, kept: list,
) -> None:
    use_llm({"content": "Nội dung", "usedRequirements": [1], "missing": [item]})
    assert draft(client, context, canAsk=True)["missing"] == kept


def test_questions_are_dropped_when_asking_is_off(client: TestClient, use_llm, context: dict) -> None:
    use_llm({"content": "Nội dung", "usedRequirements": [1], "missing": [ASKED]})
    assert draft(client, context, canAsk=False)["missing"] == []


def test_wrong_brief_is_rejected(client: TestClient, context: dict) -> None:
    body = {"kind": "CAPABILITY", "context": context, "brief": {"previous": {"issues": []}}}
    assert client.post("/v1/drafts", json=body).status_code == 422
