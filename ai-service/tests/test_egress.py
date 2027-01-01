"""Giá dự thầu không bao giờ tới mô hình, và mô hình nước ngoài tắt thì không có request nào đi ra."""

from typing import Annotated, ClassVar

import httpx
import pytest
from pydantic import BaseModel

from app.answers.schemas import AnswerRequest
from app.config import Settings, load_settings
from app.core.labels import Destination, Label, Purpose
from app.errors import ModelError, PriceInText
from app.llm.client import ClaudeLlm
from app.llm.json_reply import ask_for_json
from app.llm.outbound import outbound_text, prepare
from app.risks.schemas import RiskRequest
from app.shared import ApiModel, BidContext

PRICE = "1.750.000.000"
SECRET = f"Giá dự thầu của chúng tôi là {PRICE} đồng"


class Output(BaseModel):
    ok: bool


class Task(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.ANSWER

    context: BidContext
    note: Annotated[str, Label.COMPANY] = ""


def outbound(data):
    return prepare(data, Destination.VNPT)


def task(note="", capability=None, quote="Hợp đồng tối thiểu 900 triệu đồng"):
    requirement = {"name": "Hợp đồng", "condition": ">= 900 triệu", "page": 1, "quote": quote}
    tender = {"code": "IB1", "name": "Gói A", "investor": "Sở B", "category": "Phần mềm"}
    context = {"tender": tender, "requirements": [requirement], "capabilities": [capability] if capability else []}
    return Task(context=BidContext.model_validate(context), note=note)


def test_gia_du_thau_bi_cat_khoi_phan_cua_cong_ty():
    sent = outbound(task(note=SECRET))

    assert PRICE not in sent
    assert "900 triệu" in sent


def test_gia_ghi_trong_o_so_tien_cung_bi_bo():
    capability = {"kind": "FINANCE", "name": "Giá dự thầu dự kiến", "amount": 1_750_000_000}

    assert "1750000000" not in outbound(task(capability=capability))


def test_gia_goi_ten_o_mo_ta_thi_so_tien_cung_bi_bo():
    capability = {"kind": "FINANCE", "name": "Khoản A", "detail": "Giá dự thầu dự kiến", "amount": 1_750_000_000}

    assert "1750000000" not in outbound(task(capability=capability))


def test_du_lieu_ca_nhan_bi_che():
    assert "0912345678" not in outbound(task(note="Liên hệ 0912345678"))


def test_chu_dem_lap_vector_cung_bi_cat():
    assert PRICE not in outbound_text(SECRET)


def test_khong_co_gi_phai_cat_thi_giu_nguyen():
    data = task(note="Không có gì mật")

    assert outbound(data) == data.model_dump_json(by_alias=True)


def test_mo_hinh_nuoc_ngoai_mac_dinh_tat():
    assert load_settings({}).foreign_model is False
    assert load_settings({"ANTOVA_LLM_FOREIGN": " On "}).foreign_model is True


def test_tat_thi_khong_co_request_nao():
    calls = []
    transport = httpx.MockTransport(lambda request: calls.append(request) or httpx.Response(500))
    llm = ClaudeLlm(Settings(mode="api", api_key="khoa-gia"), transport)

    with pytest.raises(ModelError, match="nước ngoài đang tắt"):
        llm.ask("x", task(), Output)
    assert calls == []


def test_bat_thi_gia_du_thau_van_khong_di_ra():
    bodies = []

    def server(request):
        bodies.append(request.content.decode())
        reply = {"stop_reason": "end_turn", "content": [{"type": "text", "text": '{"ok": true}'}]}
        return httpx.Response(200, json=reply)

    settings = Settings(mode="api", api_key="khoa-gia", foreign_model=True)
    ClaudeLlm(settings, httpx.MockTransport(server)).ask("x", task(note=SECRET), Output)

    assert PRICE not in bodies[0]


def test_duong_vnpt_cung_di_qua_cong():
    sent = []

    def send(system, message):
        sent.append(message)
        return '{"ok": true}'

    ask_for_json(send, "x", task(note=SECRET), Output, Destination.VNPT)

    assert PRICE not in sent[0]


def test_cau_hoi_va_ban_soan_khi_ra_soat_khong_mang_gia_di():
    context = task().context
    case = {"id": "c1", "title": "t", "category": "Phần mềm", "reason": SECRET, "lesson": "l"}
    risk = RiskRequest(context=context, drafts=[{"kind": "TECHNICAL", "content": SECRET}], loss_cases=[case])

    assert PRICE not in outbound(risk)
    with pytest.raises(PriceInText):
        outbound(AnswerRequest(question=SECRET, context=context))
