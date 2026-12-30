"""/v1/draft-reviews: code kiểm trước, mô hình soi sau, ý không có căn cứ thì bỏ hoặc hạ mức."""

import pytest
from fastapi.testclient import TestClient

GOOD = [{"page": 51, "quote": "Có quy mô tối thiểu: 900.000.000 VND"}]
CASE = {"id": "l1", "title": "Ca A", "category": "Phần mềm", "reason": "Hợp đồng quá nhỏ", "lesson": "Đối chiếu",
        "shared": True}
FOUND = {"level": "BLOCKER", "text": "Hợp đồng chưa ghi giá trị", "page": 51, "lossCaseId": None}


def review(client: TestClient, context: dict, citations: list, content: str = "Nội dung", **case: object) -> dict:
    response = client.post("/v1/draft-reviews", json={
        "kind": "CAPABILITY", "context": context, "draft": {"content": content, "citations": citations},
        "lossCases": [CASE | case],
    })
    assert response.status_code == 200, response.text
    return response.json()


def test_result_matches_contract(client: TestClient, context: dict) -> None:
    body = review(client, context, GOOD, hasSource=True)
    assert set(body) == {"mode", "issues"}
    assert body["mode"] == "MOCK"
    assert set(body["issues"][0]) == {"source", "level", "text", "page", "lossCaseId"}
    assert body["issues"][0]["lossCaseId"] == "l1"


@pytest.mark.parametrize(("citations", "texts"), [
    ([], ["chưa nhắc tới yêu cầu: Hợp đồng tương tự"]),
    ([*GOOD, {"page": 51, "quote": "tối thiểu: 500 triệu"}], ["Câu trích ở trang 51"]),
    ([{"page": 9, "quote": GOOD[0]["quote"]}], ["Câu trích ở trang 9", "chưa nhắc tới"]),
])
def test_code_blockers_skip_the_model(
    client: TestClient, use_llm, context: dict, citations: list, texts: list,
) -> None:
    llm = use_llm({"issues": [FOUND]})
    body = review(client, context, citations)
    assert llm.data == []
    assert body["mode"] == "API"
    assert len(body["issues"]) == len(texts)
    for issue, text in zip(body["issues"], texts, strict=True):
        assert (issue["source"], issue["level"]) == ("CODE", "BLOCKER")
        assert text in issue["text"]


def test_part_of_a_quote_still_covers_the_requirement(client: TestClient, use_llm, context: dict) -> None:
    use_llm({"issues": []})
    assert review(client, context, [{"page": 51, "quote": "quy mô tối thiểu"}])["issues"] == []


def test_missing_data_is_only_a_suggestion(client: TestClient, use_llm, context: dict) -> None:
    llm = use_llm({"issues": []})
    gap = "[Cần bổ sung: ngày nghiệm thu]"
    issues = review(client, context, GOOD, content=f"{gap} và {gap}")["issues"]
    assert [(i["source"], i["level"]) for i in issues] == [("CODE", "SUGGESTION")]
    assert "ngày nghiệm thu" in issues[0]["text"]
    assert "citations" not in llm.data[0]


@pytest.mark.parametrize("wrong", [{"page": 7}, {"lossCaseId": "khác"}])
def test_findings_without_a_real_source_are_dropped(client: TestClient, use_llm, context: dict, wrong: dict) -> None:
    use_llm({"issues": [FOUND | wrong, FOUND]})
    assert review(client, context, GOOD)["issues"] == [FOUND | {"source": "REVIEWER"}]


@pytest.mark.parametrize(("has_source", "level"), [(True, "BLOCKER"), (False, "SUGGESTION")])
def test_case_without_source_cannot_block(
    client: TestClient, use_llm, context: dict, has_source: bool, level: str,
) -> None:
    use_llm({"issues": [FOUND | {"lossCaseId": "l1"}]})
    assert review(client, context, GOOD, hasSource=has_source)["issues"][0]["level"] == level


def test_mock_loop_ends_after_one_revision(client: TestClient, context: dict) -> None:
    """Đi đúng đường backend sẽ đi: soạn, soi, sửa theo lỗi, soi lại."""
    def write(**brief: object) -> dict:
        return client.post("/v1/drafts", json={"kind": "CAPABILITY", "context": context, "brief": brief}).json()

    first = write()
    issues = review(client, context, first["citations"], first["content"])["issues"]
    assert [i["level"] for i in issues] == ["BLOCKER"]
    second = write(previous={"content": first["content"], "issues": issues, "note": None})
    assert review(client, context, second["citations"], second["content"])["issues"] == []
