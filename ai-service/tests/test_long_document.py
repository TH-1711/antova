"""HSMT dài qua /v1/requirement-extractions: cắt phần, hỏi song song, câu bị chặn không biến mất."""

import threading
import time
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.errors import ModelError
from app.etl.evidence import Evidence
from app.llm.deps import get_llm
from app.main import app
from app.requirements import long_document
from app.requirements.criteria import number_text
from app.shared import Page

FILLER = "\n".join(f"Nội dung chung số {n} của chương này." for n in range(150))
# Thụt đầu dòng và nhiều khoảng trắng, như file chữ xuất từ PDF có canh cột.
PAGES = [{"page": n, "text": f"      Chương {name}.   TIÊU ĐỀ LỚN\nBảo hành    tối thiểu {n * 10} tháng.\n{FILLER}"}
         for n, name in enumerate(("II", "III", "V"), 1)]


@pytest.fixture(autouse=True)
def one_section_per_page(monkeypatch: pytest.MonkeyPatch) -> None:
    """Cỡ phần còn được chỉnh theo tốc độ mô hình, test không nên phụ thuộc vào nó."""
    monkeypatch.setattr(long_document, "SECTION_CHARS", 8_000)


def criterion(page: int, **changes: Any) -> dict:
    return {"name": f"Bảo hành {page}", "group": "bao_hanh", "metric": "warranty_period", "op": ">=",
            "value": page * 10, "unit": "thang", "applies_to": [], "documents": ["Mẫu số 08"], "left_blank": False,
            "page": page, "quote": f"Bảo hành tối thiểu {page * 10} tháng"} | changes


class SectionLlm:
    """Mỗi phần trả tiêu chí của đúng trang đó. changes là chỗ làm sai theo trang. Hỏi lại thì không sửa được gì."""

    def __init__(self, changes: dict[int, dict] | None = None, broken: int = 0, slow: float = 0) -> None:
        self.changes, self.broken, self.slow = changes or {}, broken, slow
        self.first, self.retries, self.lock = [], 0, threading.Lock()

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        if "fixes" in output.model_fields:
            with self.lock:
                self.retries += 1
            return output.model_validate({"fixes": []})
        page = data.pages[0].page
        with self.lock:
            self.first.append(page)
        time.sleep(self.slow)
        if page == self.broken:
            raise ModelError("Dịch vụ AI đang gặp lỗi.")
        return output.model_validate({"criteria": [criterion(page, **self.changes.get(page, {}))]})


def extract(client: TestClient, llm: SectionLlm) -> Any:
    app.dependency_overrides[get_llm] = lambda: llm
    return client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": PAGES})


def test_every_section_is_read_and_fields_for_scoring_are_added(client: TestClient) -> None:
    llm = SectionLlm()
    body = extract(client, llm).json()
    assert sorted(llm.first) == [1, 2, 3]
    assert set(body) == {"mode", "requirements", "needsReview", "notFound"}
    first = body["requirements"][0]
    assert (first["condition"], first["severity"], first["page"]) == (">= 10 tháng", "Gây loại", 1)
    assert (first["group"], first["metric"], first["op"], first["value"]) == ("bao_hanh", "warranty_period", ">=", 10)
    assert body["needsReview"] == []


def test_invented_quote_is_reported_but_never_returned_as_a_requirement(client: TestClient) -> None:
    body = extract(client, SectionLlm({2: {"quote": "Bảo hành tối thiểu 99 tháng"}})).json()
    assert [r["page"] for r in body["requirements"]] == [1, 3]
    assert [(r["page"], r["name"]) for r in body["needsReview"]] == [(2, "Bảo hành 2")]
    assert "Không thấy câu trích" in body["needsReview"][0]["reason"]


def test_wrong_threshold_with_a_real_quote_asks_the_user_to_read_again(client: TestClient) -> None:
    body = extract(client, SectionLlm({2: {"value": 99}})).json()
    doubtful = body["requirements"][1]
    assert doubtful["severity"] == "Cần làm rõ"
    assert doubtful["condition"].startswith("Cần đọc lại trang gốc")
    assert "value" not in doubtful
    assert doubtful["guardPassed"] is False
    assert "99" in doubtful["guardReason"]
    assert [r["guardPassed"] for r in body["requirements"]] == [True, False, True]


def test_one_broken_section_fails_the_whole_run(client: TestClient) -> None:
    response = extract(client, SectionLlm(broken=2))
    assert response.status_code == 502
    assert response.json()["detail"] == "Dịch vụ AI đang gặp lỗi."


def test_run_stops_before_the_backend_gives_up(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(long_document, "DEADLINE_SECONDS", 0.05)
    assert extract(client, SectionLlm(slow=0.3)).status_code == 504


def test_no_retry_when_time_is_short(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    wrong = {2: {"value": 99}}
    llm = SectionLlm(wrong)
    extract(client, llm)
    assert llm.retries == 1
    monkeypatch.setattr(long_document, "RETRY_UNTIL_SECONDS", -1)
    llm = SectionLlm(wrong)
    assert len(extract(client, llm).json()["requirements"]) == 3
    assert llm.retries == 0


def test_long_document_without_chapters_is_explained(client: TestClient, use_llm) -> None:
    use_llm({"requirements": []})
    body = {"tenderCode": "IB1", "pages": [{"page": 1, "text": "Chữ không có chương. " * 1000}]}
    response = client.post("/v1/requirement-extractions", json=body)
    assert response.status_code == 422
    assert "Chương" in response.json()["detail"]


@pytest.mark.parametrize(("value", "text"), [
    (25_000_000_000, "25.000.000.000"), (1_900_000_000, "1.900.000.000"), (12.5, "12,5"), (100, "100"), (0, "0"),
])
def test_numbers_are_written_in_full(value: float, text: str) -> None:
    assert number_text(value) == text


def test_quote_across_blank_lines_is_found() -> None:
    evidence = Evidence([Page(page=63, text="03\n\nNHÂN VIÊN\n \nKỸ THUẬT")])
    assert evidence.problem(63, "03\n\nNHÂN VIÊN KỸ THUẬT") is None


def test_the_checklist_names_the_kinds_no_part_of_the_tender_gave(client: TestClient) -> None:
    revenue = {"name": "Doanh thu", "group": "tai_chinh", "metric": "avg_revenue", "value": 1_900_000_000,
               "unit": "VND", "quote": "Bảo hành tối thiểu 10 tháng"}
    made_up = {"metric": "bid_validity", "group": "hop_le", "quote": "Hiệu lực tối thiểu 90 ngày"}

    body = extract(client, SectionLlm(changes={1: revenue, 2: made_up})).json()

    # Revenue was read. Validity was read too, though its quote is made up: it waits for a person, it is not missing.
    assert "avg_revenue" not in body["notFound"] and "bid_validity" not in body["notFound"]
    assert body["notFound"][:3] == ["net_worth", "tax_compliance", "defaulted_contracts"]
    assert "bid_security_value" in body["notFound"]
    # Warranty is not a kind every tender states once, so it is never on the checklist.
    assert "warranty_period" not in body["notFound"] and "other" not in body["notFound"]
