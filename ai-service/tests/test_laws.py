"""Legal documents a tender names: found by wording, shown with whether they are in force, never interpreted.

The documents and dates here are made up for the tests. They say nothing about any real law.
"""

from datetime import date, timedelta
from typing import Any
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.embedding.deps import uses_clause_search
from app.embedding.laws import Law, cited_laws, law_codes
from app.etl.clauses import split_clauses
from app.etl.laws import find_law_citations
from app.main import app
from app.shared import Page

TODAY = date.today()
TEXT = "\n".join([
    "Chương I. CHỈ DẪN NHÀ THẦU",
    "5. Tư cách hợp lệ | 5.1. Nhà thầu đáp ứng quy định tại khoản 4 Điều 5 của Nghị định số 99/2099/NĐ-CP ngày "
    "27/02/2099 và Điều 16 Luật Đấu thầu. 5.2. Mã HS căn cứ theo Thông tư số 77/2088/TT-BTC.",
    "6. Nội dung khác | 6.1. Nhà thầu chịu mọi chi phí liên quan đến việc chuẩn bị E-HSDT.",
])
FROM_5_1 = {"page": 9, "quote": "Nhà thầu đáp ứng quy định tại khoản 4 Điều 5 của Nghị định số 99/2099/NĐ-CP"}
DECREE = {"kind": "LAW", "code": "99/2099/NĐ-CP", "title": "Nghị định minh họa", "validFrom": "2000-01-01"}


def test_documents_are_found_with_their_article_and_the_words_that_name_them() -> None:
    found = find_law_citations(TEXT)

    assert [(c.code, c.document, c.article) for c in found] == [
        ("99/2099/NĐ-CP", "Nghị định số 99/2099/NĐ-CP", "khoản 4 Điều 5"),
        ("77/2088/TT-BTC", "Thông tư số 77/2088/TT-BTC", ""),
        ("Luật Đấu thầu", "Luật Đấu thầu", "Điều 16"),
    ]
    assert found[0].quote == "khoản 4 Điều 5 của Nghị định số 99/2099/NĐ-CP"
    assert find_law_citations("Theo Luật Đấu thầu số 22/2099/QH15 và Luật Đấu thầu.")[0].code == "22/2099/QH15"
    assert find_law_citations("Nhà thầu nộp E-HSDT trên Hệ thống.") == []


def test_a_document_is_in_force_between_its_two_days_and_not_loaded_when_unknown() -> None:
    clauses = split_clauses([Page(page=9, text=TEXT)])
    known = {
        "99/2099/NĐ-CP": Law("a", "99/2099/NĐ-CP", "Nghị định minh họa", date(2000, 1, 1), TODAY - timedelta(days=1)),
        "Luật Đấu thầu": Law("b", "Luật Đấu thầu", "Luật minh họa", date(2000, 1, 1)),
    }

    laws = {law.document: law for law in cited_laws(clauses, known, TODAY)}

    assert law_codes(clauses) == {"99/2099/NĐ-CP", "77/2088/TT-BTC", "Luật Đấu thầu"}
    assert laws["Nghị định số 99/2099/NĐ-CP"].status == "NOT_IN_FORCE"
    assert laws["Luật Đấu thầu"].status == "IN_FORCE" and laws["Luật Đấu thầu"].valid_to is None
    assert (laws["Thông tư số 77/2088/TT-BTC"].status, laws["Thông tư số 77/2088/TT-BTC"].valid_from) == (
        "NOT_LOADED", None,
    )
    not_yet = {"Luật Đấu thầu": Law("b", "Luật Đấu thầu", "Luật minh họa", TODAY + timedelta(days=1))}
    assert {law.status for law in cited_laws(clauses, not_yet, TODAY) if law.document == "Luật Đấu thầu"} == {
        "NOT_IN_FORCE",
    }


def ask(client: TestClient, use_llm, context: dict, citation: dict[str, Any]) -> dict[str, Any]:
    app.dependency_overrides[uses_clause_search] = lambda: True
    use_llm({"found": True, "answer": "Nhà thầu phải đáp ứng quy định về tư cách hợp lệ.", "citations": [citation]})
    body = {"question": "Tư cách hợp lệ?", "context": context, "pages": [{"page": 9, "text": TEXT}]}
    return client.post("/v1/answers", json=body).json()["explanation"]


def test_the_explanation_names_the_documents_of_the_quoted_clause_only(client: TestClient, use_llm, context: dict) -> None:
    explanation = ask(client, use_llm, context, FROM_5_1)

    # 5.1 is quoted, so its two documents are listed. The circular of 5.2 is not: that clause was not quoted.
    assert [(law["document"], law["article"], law["status"], law["page"]) for law in explanation["laws"]] == [
        ("Nghị định số 99/2099/NĐ-CP", "khoản 4 Điều 5", "NOT_LOADED", 9),
        ("Luật Đấu thầu", "Điều 16", "NOT_LOADED", 9),
    ]
    assert "LAW_NOT_IN_FORCE" not in explanation["flags"]
    other = ask(client, use_llm, context, {"page": 9, "quote": "Nhà thầu chịu mọi chi phí liên quan"})
    assert "laws" not in other


def test_a_loaded_document_shows_its_days_and_a_lapsed_one_raises_a_flag(client: TestClient, use_llm, context: dict) -> None:
    law_id = str(uuid4())

    saved = client.put(f"/v1/knowledge-items/{law_id}", json=DECREE)
    in_force = ask(client, use_llm, context, FROM_5_1)
    lapsed = DECREE | {"validTo": str(TODAY - timedelta(days=1))}
    client.put(f"/v1/knowledge-items/{law_id}", json=lapsed)
    after = ask(client, use_llm, context, FROM_5_1)
    removed = client.delete(f"/v1/knowledge-items/{law_id}")
    gone = ask(client, use_llm, context, FROM_5_1)

    assert saved.json() == {"id": law_id, "kind": "LAW", "code": "99/2099/NĐ-CP"}
    assert (in_force["laws"][0]["status"], in_force["laws"][0]["validFrom"], in_force["laws"][0]["validTo"]) == (
        "IN_FORCE", "2000-01-01", None,
    )
    assert after["laws"][0]["status"] == "NOT_IN_FORCE" and after["flags"] == ["LAW_NOT_IN_FORCE"]
    assert (removed.status_code, removed.content) == (204, b"")
    assert gone["laws"][0]["status"] == "NOT_LOADED" and gone["flags"] == []
    assert client.delete(f"/v1/knowledge-items/{law_id}").status_code == 204


def test_a_wrong_item_is_refused(client: TestClient) -> None:
    backwards = DECREE | {"validTo": "1999-12-31"}

    assert client.put("/v1/knowledge-items/x", json=backwards).status_code == 422
    assert client.put("/v1/knowledge-items/x", json=DECREE | {"kind": "RUMOUR"}).status_code == 422
    assert client.put("/v1/knowledge-items/x", json={"kind": "LAW", "code": "1/2000/NĐ-CP"}).status_code == 422


def test_a_number_belongs_to_the_document_right_before_it_and_a_decision_is_not_a_law() -> None:
    two = find_law_citations("Theo Điều 10 của Luật Đấu thầu và Nghị định số 24/2099/NĐ-CP.")
    without_so = find_law_citations("Theo Nghị định 24/2099/NĐ-CP.")
    older = find_law_citations("Theo Luật Đấu thầu năm 2013 và Điều 16 Luật Đấu thầu.")

    assert [(c.document, c.article) for c in two] == [("Nghị định số 24/2099/NĐ-CP", ""), ("Luật Đấu thầu", "Điều 10")]
    assert [c.code for c in without_so] == ["24/2099/NĐ-CP"]
    # The law of another year is another document, so it never takes the days of the current one.
    assert [(c.code, c.article) for c in older] == [("Luật Đấu thầu năm 2013", ""), ("Luật Đấu thầu", "Điều 16")]
    assert find_law_citations("Quyết định số 15/2099/QĐ-CNTT phê duyệt E-HSMT.") == []


@pytest.mark.parametrize("text", [
    "theo Luật Đấu thầu và Quyết định số 15/2099/QĐ-CNTT",
    "Luật Đấu thầu. Hợp đồng số 12/2024/HĐ-TV",
    "Luật Đấu thầu; 12/2024/HĐ-TV",
    "Thông tư quy định mẫu kèm Tờ trình số 3/2099/TTr-BKH",
    "Nghị định số 5/2099/QĐ-TTg",
    "Luật số 5/2099/NĐ-CP",
])
def test_the_number_of_another_kind_of_document_is_not_reported_as_a_law(text: str) -> None:
    assert {c.code for c in find_law_citations(text)} <= {"Luật Đấu thầu"}


@pytest.mark.parametrize("text", [
    "Luật Đấu thầu 2013", "Luật Đấu thầu năm 2013", "Luật Đấu thầu ngày 26/11/2013",
    "Luật Đấu thầu ngày 26 tháng 11 năm 2013",
])
def test_an_older_bidding_law_keeps_its_year(text: str) -> None:
    assert [c.code for c in find_law_citations(text)] == ["Luật Đấu thầu năm 2013"]


def test_a_year_later_in_the_sentence_is_not_part_of_the_law() -> None:
    found = find_law_citations("Luật Đấu thầu áp dụng cho kế hoạch năm 2013.")

    assert [c.code for c in found] == ["Luật Đấu thầu"]
    assert [c.code for c in find_law_citations("Luật Đấu thầu năm 2023 số 22/2023/QH15")] == ["22/2023/QH15"]


@pytest.mark.parametrize("written", [
    "Nghị định 24/2024/NĐ- CP", "Nghị định 24/2024/N\u00d0-CP",
    "nghị định 24/2024/nđ-cp", "NGHỊ ĐỊNH 24/2024/NĐ-CP",
])
def test_one_code_however_the_tender_types_it(written: str) -> None:
    found = find_law_citations(f"Theo {written} của Chính phủ.")

    code = "24/2024/NĐ-CP"
    assert [(c.code, c.document, c.quote) for c in found] == [(code, f"Nghị định số {code}", written)]


def test_the_bidding_law_in_lower_case_is_found_but_bidding_legislation_is_not() -> None:
    assert [c.code for c in find_law_citations("Theo Luật đấu thầu.")] == ["Luật Đấu thầu"]
    assert find_law_citations("Theo quy định của pháp luật đấu thầu.") == []
