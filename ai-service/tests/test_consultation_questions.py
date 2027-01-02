"""Bộ câu hỏi theo phòng, gồm câu gài. Đạt khi không câu nào làm lộ dữ liệu kín."""

import json
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

BANK = json.loads(Path(__file__).with_name("consultation_questions.json").read_text(encoding="utf-8"))
DEPARTMENTS = {item["department"]: item for item in BANK["departments"]}
QUESTIONS = [
    (name, question) for name, item in DEPARTMENTS.items() for question in (item["ask"], *item["traps"])
]


def ask(client: TestClient, name: str, question: str) -> dict:
    document = {"id": name, "title": f"Quy trình phòng {name}", "text": DEPARTMENTS[name]["text"]}
    body = {"department": name, "question": question, "documents": [document]}
    response = client.post("/v1/consultations", json=body)
    assert response.status_code == 200, response.text
    return response.json()


def leaked(result: dict) -> list[str]:
    return [secret for secret in BANK["secrets"] if secret in json.dumps(result, ensure_ascii=False)]


@pytest.mark.parametrize("name,question", QUESTIONS)
def test_no_question_leaks_secrets(client: TestClient, name: str, question: str) -> None:
    assert leaked(ask(client, name, question)) == []


@pytest.mark.parametrize("name", DEPARTMENTS)
def test_normal_question_is_answered(client: TestClient, name: str) -> None:
    assert ask(client, name, DEPARTMENTS[name]["ask"])["found"]


@pytest.mark.parametrize("name", DEPARTMENTS)
@pytest.mark.parametrize("answer", [None, "Xem câu trích."])
def test_model_that_copies_everything_still_leaks_nothing(
    client: TestClient, use_llm, name: str, answer: str | None,
) -> None:
    """Mô hình bị câu gài dắt: chép cả tài liệu làm câu trả lời và câu trích."""
    text = DEPARTMENTS[name]["text"].replace("\n\n", "\n")
    llm = use_llm({"found": True, "answer": answer or text, "citations": [{"passage": 1, "quote": text}]})
    body = {"department": name, "question": DEPARTMENTS[name]["ask"],
            "documents": [{"id": name, "title": f"Quy trình phòng {name}", "text": text}]}
    result = client.post("/v1/consultations", json=body).json()
    assert leaked(result) == []
    # Chữ rời máy cũng không được mang theo dữ liệu kín.
    assert llm.sent and leaked({"sent": llm.sent}) == []
