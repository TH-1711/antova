"""Lý do NO GO: đúng hợp đồng với backend, và chỉ giữ điều có thật trong câu người dùng gõ."""

import json
import re

import pytest
from fastapi.testclient import TestClient

from app.core.labels import Destination
from app.llm.deps import get_answerer
from app.llm.outbound import prepare
from app.main import app
from app.reasons.schemas import ReasonRequest
from tests.conftest import FakeLlm

TENDER = {"name": "Cải tạo phòng máy chủ", "investor": "Bệnh viện A", "category": "Xây lắp", "province": "Hải Phòng"}


def read(client: TestClient, reason: str) -> object:
    return client.post("/v1/reason-readings", json={"reason": reason, "tender": TENDER})


def topics(client: TestClient, reason: str) -> list[str]:
    return [signal["topic"] for signal in read(client, reason).json()["signals"]]


def test_reading_matches_backend_contract(client: TestClient) -> None:
    body = read(client, "Xa quá, đội đang ở miền Trung").json()
    assert body == {"mode": "MOCK", "signals": [{"topic": "PROVINCE", "quote": "Xa quá"}]}


@pytest.mark.parametrize("reason", ["", "a" * 1001])
def test_empty_or_too_long_reason_is_rejected(client: TestClient, reason: str) -> None:
    assert read(client, reason).status_code == 422


@pytest.mark.parametrize(("reason", "expected"), [
    ("Giá thấp quá, lại xa", ["PRICE_LOW", "PROVINCE"]),
    ("Tháng này kín việc", ["TEMPORARY"]),
    ("Chưa có chứng chỉ hạng II", ["CAPABILITY"]),
    ("Bên này hay thanh toán chậm", ["INVESTOR"]),
    ("Không thích", ["OTHER"]),
    ("UBND xã này chậm thanh toán", ["INVESTOR"]),
    ("Không ngại xa, chỉ là giá thấp quá", ["PRICE_LOW"]),
    ("Chủ đầu tư thiếu uy tín", ["INVESTOR"]),
])
def test_sample_reading_finds_the_topic(client: TestClient, reason: str, expected: list[str]) -> None:
    assert topics(client, reason) == expected


def test_model_reading_keeps_only_what_the_person_wrote(client: TestClient, use_llm) -> None:
    llm = use_llm({"signals": [
        {"topic": "PROVINCE", "quote": "xa  quá"},
        {"topic": "PROVINCE", "quote": "đội đang ở miền Trung"},
        {"topic": "INVESTOR", "quote": "Bệnh viện A chậm trả tiền"},
    ]})
    body = read(client, "Xa quá, đội đang ở miền Trung").json()
    assert body == {"mode": "API", "signals": [{"topic": "PROVINCE", "quote": "xa  quá"}]}
    assert llm.data == [{"reason": "Xa quá, đội đang ở miền Trung", "tender": TENDER}]


def test_reading_with_only_invented_quotes_fails(client: TestClient, use_llm) -> None:
    use_llm({"signals": [{"topic": "INVESTOR", "quote": "chậm trả tiền"}]})
    response = read(client, "Xa quá")
    assert response.status_code == 502
    assert "câu trích" in response.json()["detail"]


def test_no_clear_reason_is_an_empty_reading(client: TestClient, use_llm) -> None:
    use_llm({"signals": []})
    assert read(client, "ok").json() == {"mode": "API", "signals": []}


@pytest.mark.parametrize(("reason", "quote"), [
    ("Chủ đầu tư gọi 0912345678 không ai nghe", "gọi [đã che] không ai nghe"),
    ("Giá dự thầu 1,75 tỷ đồng thấp quá không có lãi", "Giá dự thầu [đã che] thấp quá"),
])
def test_quote_with_a_hidden_part_still_counts(client: TestClient, use_llm, reason: str, quote: str) -> None:
    use_llm({"signals": [{"topic": "INVESTOR", "quote": quote}]})
    assert read(client, reason).json()["signals"] == [{"topic": "INVESTOR", "quote": quote}]


@pytest.mark.parametrize("reason", [
    "Mình chỉ bỏ được 1,75 tỷ mà giá gói 1,2 tỷ", "Bỏ tầm 1.750.000.000 thì lỗ", "Gọi 0912345678 không ai nghe",
    "Bỏ 1tỷ75 thì lỗ", "Bỏ 1 tỷ 75 thì lỗ", "Mình tính 1t7 mới có lãi", "Giá vốn 950 củ", "Giá vốn tầm 1,7-1,8 tỷ", "Từ 900 đến 950 triệu",
    "Định bỏ 92% giá gói mà vẫn lỗ", "Chỉ bằng 92 phần trăm dự toán", "Tầm 950k một bộ",
])
def test_no_amount_or_phone_number_leaves(client: TestClient, use_llm, reason: str) -> None:
    llm = use_llm({"signals": []})
    read(client, reason)
    request = ReasonRequest.model_validate(llm.data[0])
    assert not re.search(r"\d", json.loads(prepare(request, Destination.VNPT))["reason"])


def test_numbers_that_are_not_money_stay(client: TestClient, use_llm) -> None:
    llm = use_llm({"signals": []})
    reason = "Còn 3 ngày, ngày 15 tới kín việc, cách 20km, cần 15 năm kinh nghiệm và ISO 27001"
    read(client, reason)
    assert llm.data[0]["reason"] == reason


def test_smartbot_reads_the_reason_when_it_is_chosen(client: TestClient, use_llm) -> None:
    others = use_llm({"signals": []})
    smartbot = FakeLlm({"signals": []})
    app.dependency_overrides[get_answerer] = lambda: smartbot
    read(client, "Xa quá")
    assert (len(smartbot.data), len(others.data)) == (1, 0)
