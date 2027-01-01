"""Scanned pages through VNPT SmartReader, with a fake VNPT. What it cannot read well must reach tesseract."""

import json
import re
import time
from collections.abc import Callable
from pathlib import Path
from typing import Any

import httpx
import pypdfium2 as pdfium
import pytest
from fastapi.testclient import TestClient
from PIL import Image

from app.config import SmartReaderKeys, load_smart_reader_keys, load_smartbot_keys
from app.clients.smart_reader import UPLOAD, SmartReaderClient
from app.etl import ocr, smart_reader
from app.etl.html_table import table_rows
from app.etl.smart_reader import PLACEHOLDER
from app.main import app
from app.router.document_router import get_smart_reader
from tests.pdf import text, write_pdf

KEYS = SmartReaderKeys("secret-token", "secret-id", "secret-key")
SENTENCE = text(50, 100, "The bid stays valid for 90 days.")
SCAN = Image.new("L", (20, 20), 255)
Reply = Callable[[int], httpx.Response]


def cell(words: str, confidence: float = 0.99, **extra: Any) -> dict[str, Any]:
    return {"text": words, "confidence_score": confidence, "type": "Paragraph", **extra}


def success(result: dict[str, Any]) -> httpx.Response:
    return httpx.Response(200, json={"message": "IDG-00000000", "object": result})


def pages_of(*pages: list[dict[str, Any]]) -> httpx.Response:
    return success({"paragraphs": [{"cells": cells} for cells in pages]})


def _labels(pdf: bytes) -> list[str]:
    """The fake runs inside the reading threads, and pdfium crashes the process without the shared lock."""
    with ocr._PDF_LOCK, pdfium.PdfDocument(pdf) as document:
        return [page.get_textpage().get_text_range().strip() for page in document]


class FakeVnpt:
    """Remembers what left the machine. reply gets the number of pages in the uploaded file."""

    def __init__(self, reply: Reply) -> None:
        self.reply = reply
        self.uploads: list[int] = []
        self.labels: list[str] = []
        self.headers: list[httpx.Headers] = []
        self.bodies: list[dict[str, Any]] = []

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.headers.append(request.headers)
        if request.url.path == UPLOAD:
            pdf = re.search(rb"%PDF-.*%%EOF", request.read(), re.DOTALL)
            labels = _labels(pdf[0])
            count = len(labels)
            self.labels += labels
            self.uploads.append(count)
            return success({"hash": f"file-{count}", "fileType": "pdf"})
        self.bodies.append(json.loads(request.read()))
        return self.reply(int(self.bodies[-1]["file_hash"].removeprefix("file-")))


@pytest.fixture
def vnpt(client: TestClient):
    def install(reply: Reply) -> FakeVnpt:
        fake = FakeVnpt(reply)
        reader = SmartReaderClient(KEYS, transport=httpx.MockTransport(fake))
        app.dependency_overrides[get_smart_reader] = lambda: reader
        return fake

    return install


@pytest.fixture
def tesseract(monkeypatch: pytest.MonkeyPatch) -> list[int]:
    """Stands in for tesseract and lists the pages it was asked to read."""
    asked: list[int] = []

    def read(page: Any, _: float) -> ocr.ScanText:
        asked.append(page.page_number)
        return ocr.ScanText(rows=[], lines=[{"text": "read by tesseract", "x0": 0, "top": 0, "bottom": 10}])

    monkeypatch.setattr(ocr, "ocr_ready", lambda: True)
    monkeypatch.setattr(ocr, "read_scan", read)
    return asked


@pytest.fixture
def send(client: TestClient, tmp_path: Path):
    def post(kinds: str) -> dict[str, Any]:
        """One letter per page: t has text, s is a scan."""
        # A scan with a label stays a scan, and the label shows which page was uploaded.
        pages = [[SENTENCE if kind == "t" else text(50, 50, f"scan {n}")] for n, kind in enumerate(kinds, 1)]
        scans = {index: SCAN for index, kind in enumerate(kinds) if kind == "s"}
        content = write_pdf(tmp_path / "a.pdf", pages, scans).read_bytes()
        response = client.post("/v1/documents/pages", content=content)
        assert response.status_code == 200, response.text
        return response.json()

    return post


def test_only_scans_are_sent_and_the_layout_matches_tesseract(vnpt, tesseract, send) -> None:
    table = ("<table><tr><td rowspan='2'>STT</td><td colspan='2'>Mức độ<br>đáp ứng</td></tr>"
             "<tr><td>Đạt</td><td>Không đạt</td></tr>"
             "<tr><td>1.</td><td>key ≥ 201</td><td>số lượng key < 201.<br>- Thiếu tài liệu</td></tr></table>")
    fake = vnpt(lambda _: pages_of([
        cell("2"), cell("Mục 1. Đánh giá E-\nHSDT"), cell(PLACEHOLDER, html=table), cell(""),
    ]))
    body = send("tst")
    assert fake.labels == ["scan 2"]
    assert tesseract == []
    assert [page["scanned"] for page in body["pages"]] == [False, True, False]
    assert body["pages"][1]["text"].split("\n") == [
        "Mục 1. Đánh giá E-HSDT", "STT | Mức độ đáp ứng |", "| Đạt | Không đạt",
        "1. | key ≥ 201 | số lượng key < 201. - Thiếu tài liệu",
    ]
    assert fake.bodies[0]["details"] is True
    assert (fake.headers[0]["authorization"], fake.headers[0]["token-id"]) == ("Bearer secret-token", "secret-id")


def test_long_scans_go_in_small_batches_and_keep_their_page_numbers(vnpt, tesseract, send) -> None:
    fake = vnpt(lambda count: pages_of(*[[cell(f"batch of {count}, place {place}")] for place in range(count)]))
    body = send("t" + "s" * 12)
    assert sorted(fake.uploads) == [2, 5, 5]
    assert sorted(fake.labels) == sorted(f"scan {number}" for number in range(2, 14))
    assert body["pages"][1]["text"] == "batch of 5, place 0"
    assert body["pages"][12]["text"] == "batch of 2, place 1"
    assert tesseract == []


def refuse(_: int) -> httpx.Response:
    raise httpx.ConnectError("no network")


@pytest.mark.parametrize("reply", [
    refuse,
    lambda _: httpx.Response(401, json={"message": "IDG-00000401", "error": "No permission to access api"}),
    lambda _: httpx.Response(200, json={"message": "IDG-00000500", "object": None}),
    lambda _: httpx.Response(502, text="<html>Bad gateway</html>"),
    lambda _: httpx.Response(200, json=["not", "an", "object"]),
    lambda _: success({"paragraphs": [{"cells": [{"text": "secret words, no confidence"}]}]}),
    lambda count: pages_of(*[[cell("some words")]] * (count - 1)),
    lambda count: pages_of(*[[cell("upup uopun apisdn", 0.83)]] * count),
    lambda count: pages_of(*[[cell(PLACEHOLDER)]] * count),
    lambda count: pages_of(*[[]] * count),
], ids=["no network", "wrong key", "error code", "not JSON", "a list", "other shape", "pages missing",
        "upside down", "table missing", "nothing read"])
def test_tesseract_takes_over(vnpt, tesseract, send, reply: Reply, caplog: pytest.LogCaptureFixture) -> None:
    vnpt(reply)
    body = send("ss")
    assert [page["text"] for page in body["pages"]] == ["read by tesseract"] * 2
    assert sorted(tesseract) == [1, 2]
    assert not re.search("secret|some words|uopun", caplog.text)


def test_only_the_doubtful_page_goes_to_tesseract(vnpt, tesseract, send) -> None:
    vnpt(lambda _: pages_of([cell("clear")], [cell("unclear", 0.5)]))
    assert [page["text"] for page in send("ss")["pages"]] == ["clear", "read by tesseract"]
    assert tesseract == [2]


def test_a_broken_service_is_left_alone_after_a_few_calls(vnpt, tesseract, send) -> None:
    fake = vnpt(lambda _: httpx.Response(500, json={}))
    body = send("s" * 60)
    # 60 pages are 12 batches. Calls already running when it gives up still finish.
    assert len(fake.uploads) < 12
    assert len(body["pages"]) == len(tesseract) == 60


def test_a_slow_service_does_not_use_up_the_time_for_tesseract(
    vnpt, tesseract, send, monkeypatch: pytest.MonkeyPatch,
) -> None:
    def slow(count: int) -> httpx.Response:
        time.sleep(1)
        return pages_of(*[[cell("too late")]] * count)

    monkeypatch.setattr(smart_reader, "TOTAL_SECONDS", 0.1)
    vnpt(slow)
    started = time.monotonic()
    assert send("s")["pages"][0]["text"] == "read by tesseract"
    assert time.monotonic() - started < 0.9


def test_without_keys_nothing_leaves_the_machine(client: TestClient) -> None:
    assert app.state.smart_reader is None


def test_keys_come_together_or_not_at_all() -> None:
    env = {f"ANTOVA_SMARTREADER_{name}": value for name, value in
           (("ACCESS_TOKEN", '"Bearer secret-token"'), ("TOKEN_ID", "secret-id"), ("TOKEN_KEY", "secret-key"))}
    keys = load_smart_reader_keys(env)
    assert keys == KEYS
    assert "secret" not in repr(keys)
    assert load_smart_reader_keys({}) is None
    env["ANTOVA_SMARTREADER_TOKEN_KEY"] = ""
    with pytest.raises(RuntimeError, match="TOKEN_KEY") as error:
        load_smart_reader_keys(env)
    assert "secret" not in str(error.value)


def test_table_cells_keep_their_column_and_signs() -> None:
    assert table_rows("<table><tr><td rowspan=2>a</td><td>b</td></tr><tr><td>x<201 &amp; y>5</td></tr>"
                      "<tr><td colspan=2><Nhà thầu> ký</td></tr></table>") == [
        ["a", "b"], ["", "x<201 & y>5"], ["<Nhà thầu> ký", ""],
    ]


def test_table_row_that_starts_before_a_cell_was_closed() -> None:
    assert table_rows("<table><tr><td>a<tr><td>b</td></tr></table>") == [["a"], ["b"]]


def test_smartbot_and_smart_reader_keys_are_cleaned_the_same_way() -> None:
    env = {f"ANTOVA_VNPT_SMARTBOT_{name}": '"Bearer abc"' for name in ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY", "BOT_ID")}
    keys = load_smartbot_keys(env)
    assert (keys.access_token, keys.bot_id) == ("abc", "Bearer abc")
