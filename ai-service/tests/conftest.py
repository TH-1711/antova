from collections.abc import Iterator
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.internal_key import HEADER
from app.llm.deps import get_llm
from app.main import app

KEY = "khoa-noi-bo-chi-dung-cho-test"
PAGES = [{"page": 51, "text": "Có quy mô tối thiểu: 900.000.000 VND"}]
CASE = {"id": "l1", "title": "Ca A", "category": "Phần mềm", "reason": "Thiếu", "lesson": "Đủ"}


class FakeLlm:
    """Thay cho mô hình thật: trả đúng JSON được dặn trước và nhớ dữ liệu đã nhận."""

    def __init__(self, reply: dict[str, Any]) -> None:
        self.reply = reply
        self.received: list[Any] = []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        self.received.append(data)
        return output.model_validate(self.reply)


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch) -> Iterator[TestClient]:
    """Gọi như backend: dịch vụ có đặt khóa và mọi lệnh gửi kèm đúng khóa."""
    monkeypatch.setenv("ANTOVA_AI_MODE", "mock")
    monkeypatch.setenv("ANTOVA_AI_INTERNAL_KEY", KEY)
    with TestClient(app, headers={HEADER: KEY}) as test_client:
        yield test_client
    app.dependency_overrides.clear()


@pytest.fixture
def use_llm(client: TestClient):
    def install(reply: dict[str, Any]) -> FakeLlm:
        llm = FakeLlm(reply)
        app.dependency_overrides[get_llm] = lambda: llm
        return llm

    return install


@pytest.fixture
def context() -> dict[str, Any]:
    """Đúng JSON mà backend gửi, kể cả trường thừa mà dịch vụ này không dùng."""
    return {
        "tender": {
            "id": "t1", "code": "IB2500123456", "name": "Gia hạn bản quyền", "investor": "Trung tâm CNTT",
            "category": "Phần mềm", "province": "Hà Nội", "estimatedPrice": 1800000000,
            "closingAt": "2027-02-15T02:00:00Z",
        },
        "requirements": [
            {"id": "r1", "name": "Hợp đồng tương tự", "condition": ">= 900 triệu", "page": 51,
             "quote": "Có quy mô tối thiểu: 900.000.000 VND", "severity": "Gây loại"},
        ],
        "capabilities": [
            {"id": "c1", "kind": "CONTRACT", "name": "Hợp đồng A", "detail": "", "amount": 950000000,
             "expiresOn": None},
        ],
    }


@pytest.fixture
def bodies(context: dict[str, Any]) -> dict[str, dict[str, Any]]:
    """Request hợp lệ của từng lệnh, chưa có cờ."""
    return {
        "requirement-extractions": {"tenderCode": "IB1", "pages": PAGES},
        "drafts": {"kind": "TECHNICAL", "context": context},
        "answers": {"question": "Cần gì?", "context": context, "pages": PAGES},
        "risk-scans": {"context": context, "lossCases": [CASE]},
    }
