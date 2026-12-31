"""TovaBot rewrites a question in tender terms before it looks for pages."""

import logging
import time

import pytest
from fastapi.testclient import TestClient

from app.answers.rewriting import SearchTerms, search_terms
from app.config import load_settings
from app.errors import ModelError, ModelTimeout
from app.etl.relevance import pick_pages
from app.llm import fallback
from app.llm.deps import get_rewriter
from app.llm.fallback import REWRITE_SECONDS, TOTAL_SECONDS, rewriting_model, with_fallback
from app.main import app
from app.shared import Page
from tests.conftest import FakeLlm

FILLER = "Quy định chung về đấu thầu qua mạng. " * 30
PAGES = [Page(page=number, text=FILLER) for number in range(1, 60)]
PAGES[39] = Page(page=40, text=f"{FILLER} Thời gian bảo hành tối thiểu 12 tháng.")
EVERYDAY = "Hỏng thì sửa miễn phí bao lâu?"
QUOTE = {"page": 40, "quote": "bảo hành tối thiểu 12 tháng"}
FOUND = {"found": True, "answer": "12 tháng", "citations": [QUOTE]}


class Broken:
    def __init__(self, error: Exception) -> None:
        self.error = error

    def ask(self, *_: object) -> SearchTerms:
        raise self.error


def ask(client: TestClient, context: dict, rewriter: object, pages: list[Page] = PAGES):
    app.dependency_overrides[get_rewriter] = lambda: rewriter
    return client.post("/v1/answers", json={
        "question": EVERYDAY, "context": context, "pages": [page.model_dump() for page in pages]})


def sent_pages(llm: FakeLlm) -> list[int]:
    return [page["page"] for page in llm.data[0]["pages"]]


def test_everyday_question_finds_the_page_only_after_rewriting(client: TestClient, use_llm, context: dict) -> None:
    llm = use_llm(FOUND)
    rewriter = FakeLlm({"terms": "thời gian bảo hành, nghĩa vụ bảo hành"})
    assert ask(client, context, rewriter).json()["citations"] == [QUOTE]
    assert 40 in sent_pages(llm)
    # The rewriting model sees the question only, and the answering model still gets the words of the user.
    assert rewriter.data == [{"question": EVERYDAY}]
    assert llm.data[0]["question"] == EVERYDAY

    without = use_llm({"found": False, "answer": "Chưa tìm thấy", "citations": []})
    ask(client, context, None)
    assert 40 not in sent_pages(without)


@pytest.mark.parametrize("error", [ModelError("secret detail"), ModelTimeout("secret detail")])
def test_failed_rewrite_still_answers(client: TestClient, use_llm, context: dict, error: Exception,
                                      caplog: pytest.LogCaptureFixture) -> None:
    llm = use_llm({"found": False, "answer": "Chưa tìm thấy", "citations": []})
    with caplog.at_level(logging.INFO):
        assert ask(client, context, Broken(error)).status_code == 200
    without = use_llm({"found": False, "answer": "Chưa tìm thấy", "citations": []})
    ask(client, context, None)
    assert sent_pages(llm) == sent_pages(without)
    assert type(error).__name__ in caplog.text
    assert "secret" not in caplog.text
    assert EVERYDAY not in caplog.text


def test_bug_in_rewriting_is_not_hidden() -> None:
    with pytest.raises(KeyError):
        search_terms(EVERYDAY, Broken(KeyError("bug")))


def test_short_document_costs_no_rewrite(client: TestClient, use_llm, context: dict) -> None:
    use_llm(FOUND)
    rewriter = FakeLlm({"terms": "bảo hành"})
    assert ask(client, context, rewriter, PAGES[38:41]).status_code == 200
    assert rewriter.data == []


def test_wrong_rewrite_does_not_push_out_the_page_of_the_question() -> None:
    pages = [Page(page=number, text=f"{FILLER} Bảo lãnh dự thầu.") for number in range(1, 60)]
    pages[39] = PAGES[39]
    limit = 4 * len(pages[0].text)
    picked = pick_pages("Thời gian bảo hành?", pages, limit, "bảo lãnh dự thầu")
    assert 40 in [page.page for page in picked]
    assert len({page.page for page in picked}) == len(picked) > 2
    assert sum(len(page.text) for page in picked) <= limit


@pytest.mark.parametrize("terms", ["", " ", "???", "xyzabc"])
def test_useless_rewrite_leaves_the_pages_of_the_question(terms: str) -> None:
    limit = 5 * len(PAGES[39].text)
    assert pick_pages("Thời gian bảo hành?", PAGES, limit, terms) == pick_pages("Thời gian bảo hành?", PAGES, limit)


def test_rewrite_is_cut_off_in_time() -> None:
    assert REWRITE_SECONDS + TOTAL_SECONDS < 60

    class Slow:
        def ask(self, *_: object) -> SearchTerms:
            time.sleep(2)
            return SearchTerms(terms="late")

    started = time.monotonic()
    assert search_terms(EVERYDAY, with_fallback([Slow()], 0.1)) == ""
    assert time.monotonic() - started < 1


def test_settings_choose_the_rewriting_model(monkeypatch: pytest.MonkeyPatch) -> None:
    env = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "key"}
    assert load_settings(env).rewrite_model == "claude-haiku-5-5"
    model = rewriting_model(load_settings(env | {"ANTOVA_LLM_REWRITE_MODEL": " small "}))
    assert [one.name for one in model.models] == ["small"]
    assert model.seconds == fallback.REWRITE_SECONDS
    model.close()
