import os
from collections.abc import Iterator
from typing import Any

# npm test hands over the .env of this machine. Its keys and its database must never be used by a test, so they are
# gone before the application is loaded. Only the variables made for tests stay.
for _name in [name for name in os.environ if name.startswith("ANTOVA_") and not name.startswith("ANTOVA_TEST_")]:
    del os.environ[_name]

import pytest
from fastapi.testclient import TestClient

from app.core.labels import Destination
from app.llm import gateway
from app.llm.deps import get_llm
from app.llm.outbound import prepare
from app.main import app


class FakeLlm:
    """Thay cho mô hình thật: trả đúng JSON được dặn trước và nhớ dữ liệu đã nhận.

    sent là chữ thật sự rời máy sau cửa gửi, data là dữ liệu trước cửa.
    """

    def __init__(self, reply: dict[str, Any]) -> None:
        self.reply = reply
        self.instructions: list[str] = []
        self.data: list[dict[str, Any]] = []
        self.sent: list[str] = []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        self.sent.append(prepare(data, Destination.VNPT))
        self.instructions.append(instructions)
        self.data.append(data.model_dump(mode="json", by_alias=True))
        return output.model_validate(self.reply)


@pytest.fixture(autouse=True)
def no_pause_between_retries(monkeypatch: pytest.MonkeyPatch) -> None:
    """The gateway still retries, but a test does not wait for it."""
    monkeypatch.setattr(gateway, "PAUSES", (0, 0))


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch) -> Iterator[TestClient]:
    monkeypatch.setenv("ANTOVA_AI_MODE", "mock")
    for name in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY"):
        # Keys on this machine must never send a test page to VNPT.
        monkeypatch.delenv(f"ANTOVA_SMARTREADER_{name}", raising=False)
    with TestClient(app) as test_client:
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
