"""TovaBot searching clause by clause: what it sends, what it lets the model quote, and what it explains."""

from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.answers.instructions import CLAUSE_NOTE, MAX_PAGES_CHARS
from app.config import load_settings
from app.embedding.deps import uses_clause_search
from app.embedding.retrieve import LABEL
from app.main import app
from tests.tender_text import CHAPTER_I, ITEM_18, tender_pages

QUESTION = "Bảo đảm dự thầu nhỏ hơn 50 triệu đồng thì nộp gì?"
# Shares no word with QUESTION, so the search never sends these pages.
FILLER = "Quy định chung về điều kiện nghiệm thu hàng hóa sau khi giao tại kho của bên mua. " * 16
FROM_18_8 = {"page": 20, "quote": "nhà thầu không phải đính kèm thư bảo lãnh mà phải cam kết trong đơn dự thầu"}
ANSWER = "Không phải đính kèm thư bảo lãnh, chỉ cần cam kết trong đơn dự thầu."


@pytest.fixture
def by_clause(client: TestClient) -> TestClient:
    app.dependency_overrides[uses_clause_search] = lambda: True
    return client


def body(context: dict, long: bool = True, scanned: tuple[int, ...] = ()) -> dict[str, Any]:
    pages = [page.model_dump() | {"scanned": page.page in scanned} for page in tender_pages()]
    if long:
        pages += [{"page": number, "text": FILLER} for number in range(60, 85)]
        assert sum(len(page["text"]) for page in pages) > MAX_PAGES_CHARS
    return {"question": QUESTION, "context": context, "pages": pages}


def test_without_the_setting_the_answer_has_no_explanation(client: TestClient, use_llm, context: dict) -> None:
    llm = use_llm({"found": True, "answer": ANSWER, "citations": [FROM_18_8]})

    answer = client.post("/v1/answers", json=body(context)).json()

    assert set(answer) == {"mode", "found", "answer", "citations"}
    assert CLAUSE_NOTE not in llm.instructions[0]


def test_clauses_are_sent_under_their_names_and_the_answer_is_explained(
    by_clause: TestClient, use_llm, context: dict,
) -> None:
    llm = use_llm({"found": True, "answer": ANSWER, "citations": [FROM_18_8]})

    answer = by_clause.post("/v1/answers", json=body(context)).json()

    assert answer["citations"] == [FROM_18_8]
    sent = llm.data[0]["pages"]
    assert {17, 18, 20, 40} <= {page["page"] for page in sent}
    start = f"{LABEL}{CHAPTER_I} > {ITEM_18} > 18.8\n18.8. Đối với gói thầu"
    assert any(page["page"] == 20 and page["text"].startswith(start) for page in sent)
    assert llm.instructions[0].endswith(CLAUSE_NOTE)
    explanation = answer["explanation"]
    cited = [passage for passage in explanation["evidence"] if passage["cited"]]
    assert [(passage["number"], passage["pages"]) for passage in cited] == [("18.8", [20])]
    assert explanation["scope"]["chapters"] == ["I", "II", "III"]
    assert explanation["scope"]["clausesSearched"] > 11
    assert explanation["flags"] == []


def test_a_followed_reference_is_in_the_explanation_with_its_words(
    by_clause: TestClient, use_llm, context: dict,
) -> None:
    use_llm({"found": True, "answer": ANSWER, "citations": [FROM_18_8]})

    explanation = by_clause.post("/v1/answers", json=body(context) | {"question": "tín dụng"}).json()["explanation"]

    names = {passage["number"]: passage["id"] for passage in explanation["evidence"]}
    assert {
        "source": names["18.1"], "target": names["18.8"], "relation": "REFERS_TO", "origin": "CODE",
        "page": 17, "quote": "Mục 18.8 E-CDNT",
    } in explanation["paths"]


@pytest.mark.parametrize("citation", [
    {"page": 20, "quote": f"{CHAPTER_I} > {ITEM_18} > 18.8"},
    {"page": 20, "quote": f"{LABEL}{CHAPTER_I} > {ITEM_18} > 18.8"},
    {"page": 18, "quote": FROM_18_8["quote"]},
    {"page": 70, "quote": "Quy định chung về điều kiện nghiệm thu hàng hóa"},
])
def test_a_quote_of_a_label_a_wrong_page_or_a_clause_that_was_not_sent_is_refused(
    by_clause: TestClient, use_llm, context: dict, citation: dict,
) -> None:
    use_llm({"found": True, "answer": ANSWER, "citations": [citation]})

    response = by_clause.post("/v1/answers", json=body(context))

    assert response.status_code == 502


def test_not_found_still_says_how_much_was_searched(by_clause: TestClient, use_llm, context: dict) -> None:
    use_llm({"found": False, "answer": "Chưa tìm thấy trong các trang đã đọc.", "citations": []})

    answer = by_clause.post("/v1/answers", json=body(context)).json()

    assert (answer["found"], answer["citations"]) == (False, [])
    assert answer["explanation"]["scope"]["clausesSearched"] > 11
    assert answer["explanation"]["evidence"]
    assert not any(passage["cited"] for passage in answer["explanation"]["evidence"])


def test_a_short_tender_is_sent_whole_and_only_the_quoted_clause_is_listed(
    by_clause: TestClient, use_llm, context: dict,
) -> None:
    llm = use_llm({"found": True, "answer": ANSWER, "citations": [FROM_18_8]})

    answer = by_clause.post("/v1/answers", json=body(context, long=False)).json()

    assert sorted({page["page"] for page in llm.data[0]["pages"]}) == [17, 18, 20, 40, 50]
    assert [(p["number"], p["foundBy"]) for p in answer["explanation"]["evidence"]] == [("18.8", "ALL")]


def test_flags_tell_what_to_check_by_hand(by_clause: TestClient, use_llm, context: dict) -> None:
    blank = {"page": 40, "quote": "Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]"}
    use_llm({"found": True, "answer": "Dưới 50 triệu đồng thì cam kết trong đơn.", "citations": [blank]})

    answer = by_clause.post("/v1/answers", json=body(context, scanned=(40,))).json()

    assert answer["explanation"]["flags"] == ["FROM_SCAN", "VALUE_LEFT_BLANK", "NUMBER_WITHOUT_QUOTE"]


def test_a_quote_from_an_earlier_requirement_is_still_accepted(by_clause: TestClient, use_llm, context: dict) -> None:
    earlier = {"page": 51, "quote": "Có quy mô tối thiểu: 900.000.000 VND"}
    use_llm({"found": True, "answer": "Hợp đồng tương tự tối thiểu 900 triệu.", "citations": [earlier]})

    answer = by_clause.post("/v1/answers", json=body(context)).json()

    assert answer["citations"] == [earlier]
    assert not any(passage["cited"] for passage in answer["explanation"]["evidence"])


def test_the_sample_answer_carries_a_real_explanation_because_the_search_needs_no_model(
    by_clause: TestClient, context: dict,
) -> None:
    answer = by_clause.post("/v1/answers", json=body(context)).json()

    assert (answer["mode"], answer["answer"][:5]) == ("MOCK", "[Mẫu]")
    assert answer["explanation"]["scope"]["clausesSearched"] > 11
    assert {17, 18, 20, 40} <= {page for passage in answer["explanation"]["evidence"] for page in passage["pages"]}
    # The sample quotes an earlier requirement, not a clause that was searched.
    assert not any(passage["cited"] for passage in answer["explanation"]["evidence"])
    assert "explanation" not in by_clause.post("/v1/answers", json=body(context) | {"pages": []}).json()


def test_an_answer_without_a_source_is_refused_as_before(by_clause: TestClient, use_llm, context: dict) -> None:
    use_llm({"found": True, "answer": ANSWER, "citations": []})
    assert by_clause.post("/v1/answers", json=body(context)).status_code == 502


def test_the_setting_is_read_once_and_a_wrong_value_stops_the_service() -> None:
    assert load_settings({}).clause_search is False
    assert load_settings({"ANTOVA_TOVABOT_SEARCH": " Clauses "}).clause_search is True
    assert load_settings({"ANTOVA_TOVABOT_SEARCH": "pages"}).clause_search is False
    with pytest.raises(RuntimeError, match="ANTOVA_TOVABOT_SEARCH"):
        load_settings({"ANTOVA_TOVABOT_SEARCH": "graph"})
