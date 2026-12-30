"""TovaBot chỉ đọc các trang liên quan tới câu hỏi."""

import pytest
from fastapi.testclient import TestClient

from app.etl.relevance import pick_pages
from app.shared import Page

FILLER = "Quy định chung về đấu thầu qua mạng. " * 30
PAGES = [Page(page=n, text=FILLER) for n in range(1, 60)]
PAGES[39] = Page(page=40, text=f"{FILLER} Thời gian bảo hành tối thiểu 12 tháng.")
PAGES[9] = Page(page=10, text=f"{FILLER} Nghĩa vụ bảo hành của nhà thầu.")
LIMIT = 3 * len(PAGES[39].text)


@pytest.mark.parametrize("question", ["Thời gian bảo hành bao lâu?", "thoi gian bao hanh bao lau"])
def test_relevant_pages_are_picked_in_page_order(question: str) -> None:
    picked = pick_pages(question, PAGES, LIMIT)
    assert {10, 40} <= {page.page for page in picked}
    assert [page.page for page in picked] == sorted(page.page for page in picked)
    assert sum(len(page.text) for page in picked) <= LIMIT


def test_short_document_is_sent_whole_and_unknown_words_pick_nothing() -> None:
    assert pick_pages("bảo hành", PAGES[:3], LIMIT) == PAGES[:3]
    assert pick_pages("xyzabc", PAGES, LIMIT) == []


def test_answer_reads_few_pages_and_must_cite_them(client: TestClient, use_llm, context: dict) -> None:
    body = {"question": "Thời gian bảo hành bao lâu?", "context": context,
            "pages": [page.model_dump() for page in PAGES]}
    quote = {"page": 40, "quote": "bảo hành tối thiểu 12 tháng"}
    llm = use_llm({"found": True, "answer": "12 tháng", "citations": [quote]})
    assert client.post("/v1/answers", json=body).json()["citations"] == [quote]
    sent = [page["page"] for page in llm.data[0]["pages"]]
    assert 40 in sent
    assert len(sent) < 25
