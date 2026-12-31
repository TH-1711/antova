"""Client VNPT chạy trên máy chủ giả, không ra mạng."""

import json
from collections.abc import Callable

import httpx
import pytest

from app.config import IdgKeys, SmartBotKeys, VnSocialLogin, VnptSettings, load_settings
from app.errors import ExternalError, ExternalTimeout
from app.vnpt.clients import VnptClients, create_vnpt_clients
from app.vnpt.smartreader import DocumentKind

KEYS = ("tok", "id", "key")
SETTINGS = VnptSettings(IdgKeys(*KEYS), SmartBotKeys(*KEYS, "bot"), VnSocialLogin("user", "pass"))
API_ENV = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "khoa-gia"}


def clients(handler: Callable[[httpx.Request], httpx.Response]) -> VnptClients:
    return create_vnpt_clients(SETTINGS, httpx.MockTransport(handler))


def ok(result: object) -> httpx.Response:
    return httpx.Response(200, json={"message": "IDG-00000000", "object": result})


def test_smartreader_uploads_then_extracts() -> None:
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        upload = request.url.path.endswith("addFile")
        return ok({"hash": "h1", "fileType": "pdf"} if upload else {"num_of_pages": 1})

    reader = clients(handler).smartreader
    result = reader.extract(DocumentKind.VAT_INVOICE, reader.upload("a.pdf", b"%PDF"))

    assert result == {"num_of_pages": 1}
    assert seen[1].url == "https://api.idg.vnpt.vn/rpa-service/aidigdoc/v1/ocr/hoa-don-gtgt"
    assert seen[1].headers["Authorization"] == "Bearer tok"
    assert seen[1].headers["Token-id"] == "id"
    assert json.loads(seen[1].content)["file_hash"] == "h1"


def test_smartbot_returns_last_complete_message_of_stream() -> None:
    def chunk(text: str, status: int) -> str:
        sb = {"card_data": [{"text": text}], "card_data_info": {"status": status}}
        return f"data: {json.dumps({'object': {'sb': sb}})}\n\n"

    def handler(request: httpx.Request) -> httpx.Response:
        assert json.loads(request.content)["text"] == "Gọi [đã che]"
        return httpx.Response(200, text=chunk("một", 1) + chunk("một hai", 2))

    assert clients(handler).smartbot.converse("Gọi 0912345678", "u1", "s1").cards == [{"text": "một hai"}]


def test_vnsocial_signs_in_again_when_token_expires() -> None:
    tokens = iter(["cu", "moi"])

    def handler(request: httpx.Request) -> httpx.Response:
        if request.url.path.endswith("/login"):
            return httpx.Response(200, json={"object": {"token": next(tokens)}})
        if request.headers["x-access-token"] == "cu":
            return httpx.Response(401)
        return httpx.Response(200, json={"success": True, "object": {"total": 0}})

    assert clients(handler).vnsocial.projects() == {"total": 0}


@pytest.mark.parametrize("response", [
    httpx.Response(500, text="chi tiết nội bộ"),
    httpx.Response(200, text="<html>"),
    httpx.Response(200, json={"message": "IDG-00000400"}),
])
def test_bad_replies_become_named_errors(response: httpx.Response) -> None:
    with pytest.raises(ExternalError) as error:
        clients(lambda _: response).smartreader.table_ocr_result("s1")
    assert "nội bộ" not in error.value.message


def test_timeout_has_its_own_error() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ReadTimeout("chậm", request=request)

    with pytest.raises(ExternalTimeout):
        clients(handler).smartreader.table_ocr_result("s1")


def test_keys_are_read_only_in_api_mode() -> None:
    env = {f"ANTOVA_VNPT_VNSOCIAL_{name}": "x" for name in ("USERNAME", "PASSWORD")}

    assert load_settings(env).vnpt == VnptSettings()
    assert load_settings(env | API_ENV).vnpt.vnsocial == VnSocialLogin("x", "x")


def test_half_filled_keys_stop_startup_without_echoing_values() -> None:
    with pytest.raises(RuntimeError) as error:
        load_settings(API_ENV | {"ANTOVA_VNPT_SMARTBOT_TOKEN_ID": "bi-mat"})

    assert "ANTOVA_VNPT_SMARTBOT_BOT_ID" in str(error.value)
    assert "bi-mat" not in str(error.value)
