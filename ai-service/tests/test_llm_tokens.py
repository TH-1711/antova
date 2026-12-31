"""Chặn nội dung quá dài trước khi gửi ra ngoài."""

import json

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.errors import DocumentTooLong
from app.llm import tokens
from app.llm.client import GUARD
from app.llm.deps import get_llm
from app.main import app
from app.requirements.schemas import ExtractionOutput
from test_llm import BOTH, DATA, VNPT, CLAUDE, choice, llm, no_network, reply  # noqa: F401 - no_network tự chạy


def counting(monkeypatch: pytest.MonkeyPatch, total: int) -> list[str]:
    """Thay hàm đếm bằng số cố định, trả về danh sách nội dung đã được đếm."""
    counted: list[str] = []

    def count(text: str) -> int:
        counted.append(text)
        return total

    monkeypatch.setattr(tokens, "count_tokens", count)
    return counted


def answering(settings: Settings, seen: list[httpx.Request]):
    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return reply("end_turn") if settings is CLAUDE else choice("stop")

    return llm(handler, settings)


@BOTH
def test_too_long_input_is_never_sent(settings: Settings, monkeypatch: pytest.MonkeyPatch) -> None:
    counting(monkeypatch, 44_001)
    seen: list[httpx.Request] = []
    with pytest.raises(DocumentTooLong):
        answering(settings, seen).ask("Trích", DATA, ExtractionOutput)
    assert seen == []


@BOTH
def test_input_at_the_limit_is_sent_with_capped_answer(settings: Settings, monkeypatch: pytest.MonkeyPatch) -> None:
    counting(monkeypatch, 44_000)
    seen: list[httpx.Request] = []
    answering(settings, seen).ask("Trích", DATA, ExtractionOutput)
    assert len(seen) == 1
    body = json.loads(seen[0].content)
    assert {name: value for name, value in body.items() if name.startswith("max_")} == {"max_tokens": 16_000}


def test_counts_masked_data_instructions_and_schema(monkeypatch: pytest.MonkeyPatch) -> None:
    counted = counting(monkeypatch, 1)
    answering(VNPT, []).ask("Trích yêu cầu", DATA, ExtractionOutput)
    assert len(counted) == 1
    assert "0912" not in counted[0]
    for part in (GUARD, "Trích yêu cầu", "[đã che]", '"requirements"', '"additionalProperties"'):
        assert part in counted[0]


@pytest.mark.parametrize(("text", "expected"), [("", 0), ("a", 1), ("ab", 1), ("hồ sơ", 3), ("ệ" * 88_000, 44_000)])
def test_estimate_is_half_of_the_characters_rounded_up(text: str, expected: int) -> None:
    assert tokens.count_tokens(text) == expected


def test_user_is_told_what_to_do(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    counting(monkeypatch, 44_001)
    seen: list[httpx.Request] = []
    model = answering(CLAUDE, seen)
    app.dependency_overrides[get_llm] = lambda: model
    pages = [{"page": 1, "text": "Bảo lãnh dự thầu"}]
    response = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages})
    assert response.status_code == 422
    detail = response.json()["detail"]
    assert "quá dài" in detail and "Nạp ít trang hơn" in detail
    # AiClient của backend chỉ chuyển câu báo không quá 300 ký tự tới người dùng.
    assert len(detail) <= 300
    assert seen == []


def test_mock_mode_does_not_count(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    counted = counting(monkeypatch, 44_001)
    pages = [{"page": 1, "text": "Bảo lãnh dự thầu"}]
    response = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages})
    assert response.status_code == 200
    assert response.json()["mode"] == "MOCK"
    assert counted == []
