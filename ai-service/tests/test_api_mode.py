"""Chế độ api với mô hình giả: chỉ kết quả có căn cứ mới được trả về."""

from fastapi.testclient import TestClient

PAGES = [{"page": 3, "text": "Bảo lãnh dự thầu có\n hiệu lực 150 ngày. Liên hệ a@b.vn"}]


def criterion(page: int, quote: str, **changes: object) -> dict:
    return {"name": "Bảo lãnh", "group": "bao_dam_du_thau", "metric": "bid_security_validity", "op": ">=",
            "value": 150, "unit": "ngay", "applies_to": [], "documents": [], "left_blank": False,
            "page": page, "quote": quote} | changes


def extraction(*criteria: dict) -> dict:
    """fixes rỗng: lúc bị hỏi lại, mô hình giả không sửa được câu nào."""
    return {"criteria": list(criteria), "fixes": []}


def extract(client: TestClient, pages: list) -> object:
    return client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages})


def test_quote_on_the_right_page_is_accepted(client: TestClient, use_llm) -> None:
    use_llm(extraction(criterion(3, "bảo lãnh dự thầu có hiệu lực 150 ngày")))
    body = extract(client, PAGES).json()
    assert body["mode"] == "API"
    [found] = body["requirements"]
    assert (found["page"], found["condition"], found["guardPassed"]) == (3, ">= 150 ngày", True)


def test_masked_quote_is_accepted(client: TestClient, use_llm) -> None:
    use_llm(extraction(criterion(3, "Liên hệ [đã che]", op=None, value=None, unit=None)))
    assert [r["guardPassed"] for r in extract(client, PAGES).json()["requirements"]] == [True]


def test_one_bad_quote_in_a_short_document_keeps_the_others(client: TestClient, use_llm) -> None:
    good = criterion(3, "hiệu lực 150 ngày")
    invented = criterion(3, "hiệu lực 180 ngày", name="Bịa", value=180)
    wrong_page = criterion(4, "hiệu lực 150 ngày", name="Sai trang")
    use_llm(extraction(good, invented, wrong_page))
    body = extract(client, PAGES).json()
    assert [(r["name"], r["guardPassed"]) for r in body["requirements"]] == [("Bảo lãnh", True)]
    assert [item["name"] for item in body["needsReview"]] == ["Bịa", "Sai trang"]
    assert all("câu trích" in item["reason"] for item in body["needsReview"])


def test_wrong_number_in_a_short_document_fails_the_gate(client: TestClient, use_llm) -> None:
    use_llm(extraction(criterion(3, "hiệu lực 150 ngày", value=180)))
    [found] = extract(client, PAGES).json()["requirements"]
    assert found["guardPassed"] is False
    assert "180" in found["guardReason"]
    assert "value" not in found or found["value"] is None


def test_missing_document_is_reported(client: TestClient, use_llm) -> None:
    use_llm(extraction(criterion(3, "x")))
    response = extract(client, [])
    assert response.status_code == 422
    assert "HSMT" in response.json()["detail"]


def test_answer_without_source_is_rejected(client: TestClient, use_llm, context: dict) -> None:
    body = {"question": "Cần gì?", "context": context, "pages": PAGES}
    use_llm({"found": True, "answer": "Có", "citations": []})
    assert client.post("/v1/answers", json=body).status_code == 502
    use_llm({"found": False, "answer": "Không thấy", "citations": []})
    assert client.post("/v1/answers", json=body).json()["found"] is False


def test_draft_must_cite_given_requirements(client: TestClient, use_llm, context: dict) -> None:
    body = {"kind": "CAPABILITY", "context": context}
    use_llm({"content": "Nội dung", "citations": [{"page": 51, "quote": "quy mô tối thiểu"}]})
    assert client.post("/v1/drafts", json=body).json()["mode"] == "API"
    use_llm({"content": "Nội dung", "citations": [{"page": 9, "quote": "quy mô tối thiểu"}]})
    assert client.post("/v1/drafts", json=body).status_code == 502


def test_risk_must_reference_known_case(client: TestClient, use_llm, context: dict) -> None:
    case = {"id": "l1", "title": "Ca A", "category": "Phần mềm", "reason": "Thiếu", "lesson": "Đủ"}
    warning = {"title": "a", "detail": "b", "severity": "HIGH", "page": 51, "quote": "quy mô tối thiểu"}
    body = {"context": context, "lossCases": [case]}
    use_llm({"warnings": [warning | {"lossCaseId": "l1"}]})
    assert client.post("/v1/risk-scans", json=body).status_code == 200
    use_llm({"warnings": [warning | {"lossCaseId": "khác"}]})
    assert client.post("/v1/risk-scans", json=body).status_code == 502


def test_a_risk_warning_says_what_code_checked_and_what_it_could_not(client: TestClient, use_llm, context: dict) -> None:
    case = {"id": "l1", "title": "Ca A", "category": "Xây lắp", "reason": "Thiếu", "lesson": "Đủ"}
    twice = context | {"requirements": context["requirements"] * 2}
    warning = {"title": "a", "detail": "b", "severity": "HIGH", "page": 51, "quote": "quy mô tối thiểu", "lossCaseId": "l1"}
    # A model that writes its own explanation is not believed: the field is not part of what it may fill in.
    use_llm({"warnings": [warning | {"explanation": {"checks": ["EVERYTHING"]}}]})

    one = client.post("/v1/risk-scans", json={"context": context, "lossCases": [case]}).json()["warnings"][0]
    unclear = client.post("/v1/risk-scans", json={"context": twice, "lossCases": [case]}).json()["warnings"][0]

    assert one["explanation"]["checks"] == ["LOSS_CASE_EXISTS", "QUOTE_IN_REQUIREMENT"]
    assert one["explanation"]["requirement"]["name"] == "Hợp đồng tương tự"
    # The tender is software, the old case was construction.
    assert one["explanation"]["sameCategory"] is False
    # Two requirements carry the same quote, so code cannot say which one is meant.
    assert unclear["explanation"]["requirement"] is None
    assert unclear["explanation"]["checks"] == ["LOSS_CASE_EXISTS"]
