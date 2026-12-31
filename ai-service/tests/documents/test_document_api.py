"""POST /v1/documents/pages over HTTP: what is read, what is reported as unread, what is refused."""

import subprocess
import time
from pathlib import Path
from typing import Any

import pytest
from fastapi.testclient import TestClient
from PIL import Image

from app.etl import ocr
from app.router import document_router
from app.service import document_service
from tests.documents.scan_page import blank, scanned_table, write
from tests.pdf import text, write_pdf

needs_ocr = pytest.mark.skipif(not ocr.ocr_ready(), reason="tesseract with Vietnamese data is not installed")
SENTENCE = text(50, 100, "The bid stays valid for 90 days.")
LOCKED = f"/ID [<00> <00>] /Encrypt << /Filter /Standard /V 1 /R 2 /P -4 /O <{'11' * 32}> /U <{'22' * 32}> >> "


@pytest.fixture
def send(client: TestClient, tmp_path: Path):
    def post(pages: list[list[str]], pictures: dict[int, Image.Image] | None = None, trailer: str = "") -> Any:
        content = write_pdf(tmp_path / "a.pdf", pages, pictures, trailer).read_bytes()
        return client.post("/v1/documents/pages", content=content, headers={"Content-Type": "application/pdf"})

    return post


def test_text_pages_match_the_contract(send) -> None:
    body = send([[SENTENCE], []]).json()
    assert body == {
        "pageCount": 2,
        "pages": [{"page": 1, "text": "The bid stays valid for 90 days.", "scanned": False},
                  {"page": 2, "text": "", "scanned": False}],
        "unreadPages": [],
    }


def test_pages_can_be_sent_on_to_the_extraction(client: TestClient, send) -> None:
    pages = send([[SENTENCE]]).json()["pages"]
    assert client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages}).status_code == 200


@needs_ocr
def test_scanned_table_is_read_cell_by_cell_with_the_right_signs(send) -> None:
    body = send([[SENTENCE], []], {1: scanned_table()}).json()
    assert [page["scanned"] for page in body["pages"]] == [False, True]
    # Spaces depend on the font of the machine, so only the order and the signs are compared.
    assert body["pages"][1]["text"].replace(" ", "").split("\n") == [
        "Evaluationcriteriaforthistenderpackage",
        "Deliverytimeofthegoods|Finishedwithin≤60daysaftersigning",
        "Numberofkeys|Notenoughif<201keys",
    ]


def test_without_tesseract_scans_are_listed_as_unread(send, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(ocr.shutil, "which", lambda _: None)
    body = send([[SENTENCE], []], {1: scanned_table()}).json()
    assert [page["page"] for page in body["pages"]] == [1]
    assert [(page["page"], page["reason"]) for page in body["unreadPages"]] == [(2, "OCR_NOT_INSTALLED")]
    refused = send([[]], {0: scanned_table()})
    assert (refused.status_code, refused.json()["code"]) == (422, "NO_READABLE_PAGE")
    assert "chưa cài" in refused.json()["detail"]


@needs_ocr
def test_sideways_and_empty_scans_are_not_reported_as_read(send) -> None:
    page = blank()
    for line in range(20):
        write(page, 200, 200 + 60 * line, "The contractor must deliver every item on this list in time")
    sideways = page.rotate(90, expand=True).resize(page.size)
    body = send([[SENTENCE], [], []], {1: sideways, 2: blank()}).json()
    assert [page["page"] for page in body["pages"]] == [1]
    assert {page["reason"] for page in body["unreadPages"]} == {"NOT_LEGIBLE"}


def test_scan_with_a_hidden_text_layer_still_counts_as_a_scan(send) -> None:
    lines = [text(50, 100 + 20 * n, "Text written by another OCR tool, not by the author.") for n in range(5)]
    [page] = send([lines], {0: blank()}).json()["pages"]
    assert page["scanned"] is True
    assert "another OCR tool" in page["text"]


def test_scans_not_finished_in_time_are_listed(send, monkeypatch: pytest.MonkeyPatch) -> None:
    def too_slow(*_: Any) -> None:
        raise TimeoutError

    monkeypatch.setattr(ocr, "ocr_ready", lambda: True)
    monkeypatch.setattr(ocr, "read_scan", too_slow)
    body = send([[SENTENCE], []], {1: blank()}).json()
    assert body["unreadPages"][0]["reason"] == "TIME_LIMIT"
    assert send([[]], {0: blank()}).status_code == 504


def test_one_heavy_page_cannot_hold_the_answer(send, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(document_service, "ANSWER_SECONDS", 0.05)
    monkeypatch.setattr(document_service, "read_document", lambda *_: time.sleep(0.3))
    response = send([[SENTENCE]])
    assert (response.status_code, response.json()["code"]) == (504, "READING_TIMEOUT")


@pytest.mark.parametrize("content", [b"", b"hello", b'{"page": 1}', b"%PDF-1.4 cut off"])
def test_other_files_are_refused(client: TestClient, content: bytes) -> None:
    response = client.post("/v1/documents/pages", content=content)
    assert (response.status_code, response.json()["code"]) == (422, "NOT_A_PDF")


def test_locked_file_is_refused(send) -> None:
    response = send([[SENTENCE]], trailer=LOCKED)
    assert (response.status_code, response.json()["code"]) == (422, "PASSWORD_REQUIRED")


def test_file_without_any_text_is_an_error(send) -> None:
    assert send([[]]).json()["code"] == "NO_READABLE_PAGE"


def test_limits(send, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(document_service, "MAX_PAGES", 1)
    response = send([[SENTENCE], [SENTENCE]])
    assert (response.status_code, response.json()["code"]) == (422, "TOO_MANY_PAGES")
    for module in (document_router, document_service):
        monkeypatch.setattr(module, "MAX_BYTES", 100)
    response = send([[SENTENCE]])
    assert (response.status_code, response.json()["code"]) == (413, "FILE_TOO_LARGE")


def test_file_with_a_damaged_page_list_is_refused(client: TestClient, tmp_path: Path) -> None:
    damaged = write_pdf(tmp_path / "a.pdf", [[SENTENCE]]).read_bytes().replace(b"[0 0 595 842]", b"[0 0        ]")
    response = client.post("/v1/documents/pages", content=damaged)
    assert (response.status_code, response.json()["code"]) == (422, "NOT_A_PDF")


def test_slow_tesseract_counts_as_not_installed(monkeypatch: pytest.MonkeyPatch) -> None:
    def too_slow(command: list[str], **_: Any) -> None:
        raise subprocess.TimeoutExpired(command, 10)

    monkeypatch.setattr(ocr.shutil, "which", lambda _: "/usr/bin/tesseract")
    monkeypatch.setattr(ocr.subprocess, "run", too_slow)
    assert ocr.ocr_ready() is False
