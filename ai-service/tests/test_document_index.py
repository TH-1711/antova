"""POST /v1/document-indexes, and TovaBot reading the stored index. The index here lives in memory."""

from typing import Any
from uuid import UUID, uuid4

import psycopg
from fastapi.testclient import TestClient

from app.embedding.deps import get_knowledge, uses_clause_search
from app.embedding.embedder import EmbedderError
from app.embedding import search as clause_search
from app.embedding.search import ClauseSearch
from app.embedding.graph import build_graph
from app.embedding.store import MemoryIndex, clean, digest_of
from app.main import app
from app.shared import Page
from tests.tender_text import tender_pages

FROM_18_8 = {"page": 20, "quote": "nhà thầu không phải đính kèm thư bảo lãnh mà phải cam kết trong đơn dự thầu"}
FILLER = "Quy định chung về điều kiện nghiệm thu hàng hóa sau khi giao tại kho của bên mua. " * 16


def pages(extra: int = 0) -> list[dict[str, Any]]:
    listed = [page.model_dump() for page in tender_pages()]
    return listed + [{"page": number, "text": FILLER} for number in range(60, 60 + extra)]


def stored_graph(ids: dict[str, Any], listed: list[dict[str, Any]]):
    index: MemoryIndex = app.state.index
    digest = digest_of([Page(**page) for page in listed])
    return index.load(UUID(ids["companyId"]), UUID(ids["tenderId"]), digest)


def index_body(**changes: Any) -> dict[str, Any]:
    return {"companyId": str(uuid4()), "tenderId": str(uuid4()), "pages": pages()} | changes


def test_index_matches_backend_contract(client: TestClient) -> None:
    body = client.post("/v1/document-indexes", json=index_body()).json()

    assert set(body) == {"clauses", "links", "unresolvedLinks", "unresolvedLinkCount", "emptyPages", "vectors"}
    assert (body["clauses"], body["links"], body["unresolvedLinkCount"]) == (11, 9, 2)
    assert body["unresolvedLinks"] == [
        {"page": 40, "quote": "E-CDNT 31.1"}, {"page": 40, "quote": "Mục 40.2 E-CDNT"},
    ]


def test_index_names_the_pages_without_text_and_refuses_a_request_without_pages(client: TestClient) -> None:
    with_blank = [*pages(), {"page": 51, "text": "  \n "}]

    assert client.post("/v1/document-indexes", json=index_body(pages=with_blank)).json()["emptyPages"] == [51]
    assert client.post("/v1/document-indexes", json=index_body(pages=[])).status_code == 422
    assert client.post("/v1/document-indexes", json=index_body(companyId="công ty A")).status_code == 422
    assert client.post("/v1/document-indexes", json={"pages": pages()}).status_code == 422


def test_indexing_the_same_pages_again_gives_the_same_result_and_keeps_one_copy(client: TestClient) -> None:
    body = index_body()

    first = client.post("/v1/document-indexes", json=body).json()
    stored = stored_graph(body, body["pages"])
    second = client.post("/v1/document-indexes", json=body).json()

    assert first == second
    assert stored is not None and stored_graph(body, body["pages"]) is stored


def test_an_answer_reads_the_stored_index_and_leaves_a_trace_without_any_text(
    client: TestClient, use_llm, context: dict,
) -> None:
    app.dependency_overrides[uses_clause_search] = lambda: True
    llm = use_llm({"found": True, "answer": "Chỉ cần cam kết trong đơn dự thầu.", "citations": [FROM_18_8]})
    ids = {"companyId": str(uuid4()), "tenderId": str(uuid4())}
    long = pages(extra=25)
    client.post("/v1/document-indexes", json=ids | {"pages": long})
    index: MemoryIndex = app.state.index
    stored = stored_graph(ids, long)
    question = {"question": "Bảo đảm dự thầu nhỏ hơn 50 triệu đồng thì nộp gì?", "context": context, "pages": long}

    answer = client.post("/v1/answers", json=question | ids).json()

    assert answer["explanation"]["scope"]["clausesSearched"] == len(stored.clauses)
    assert "companyId" not in llm.data[0] or llm.data[0]["companyId"] is None
    trace = index.traces[-1]
    assert (str(trace.company_id), str(trace.tender_id), trace.feature, trace.mode) == (*ids.values(), "ANSWER", "API")
    assert trace.cited == ("I/18.8",) and "I/18.8" in trace.sent
    assert trace.clauses_searched == len(stored.clauses) and trace.flags == ()


def test_an_answer_for_other_pages_than_the_stored_ones_is_built_from_what_came_with_it(
    client: TestClient, use_llm, context: dict,
) -> None:
    app.dependency_overrides[uses_clause_search] = lambda: True
    use_llm({"found": False, "answer": "Chưa tìm thấy trong các trang đã đọc.", "citations": []})
    ids = {"companyId": str(uuid4()), "tenderId": str(uuid4())}
    client.post("/v1/document-indexes", json=ids | {"pages": pages(extra=25)})
    newer = pages(extra=25)[:2] + [{"page": number, "text": FILLER} for number in range(60, 90)]
    question = {"question": "Bảo đảm dự thầu?", "context": context, "pages": newer}

    answer = client.post("/v1/answers", json=question | ids).json()
    without_ids = client.post("/v1/answers", json=question).json()

    # Pages 17 and 18 only: the chapter of the data sheet is gone, as in the pages that came with the question.
    assert answer["explanation"]["scope"]["chapters"] == ["I"]
    assert without_ids["explanation"]["scope"] == answer["explanation"]["scope"]
    index: MemoryIndex = app.state.index
    assert len([trace for trace in index.traces if str(trace.tender_id) == ids["tenderId"]]) == 1


def test_an_index_that_cannot_be_stored_is_a_named_error_for_the_backend(client: TestClient) -> None:
    class Down(MemoryIndex):
        def load(self, *args):
            raise psycopg.OperationalError("connection refused")

    app.dependency_overrides[get_knowledge] = lambda: ClauseSearch(Down())

    response = client.post("/v1/document-indexes", json=index_body())

    assert response.status_code == 503
    assert response.json() == {"detail": "Chưa lưu được chỉ mục HSMT. Vui lòng nạp lại sau ít phút."}


def test_an_answer_uses_the_stored_graph_and_does_not_split_the_pages_again(
    client: TestClient, use_llm, context: dict,
) -> None:
    app.dependency_overrides[uses_clause_search] = lambda: True
    use_llm({"found": False, "answer": "Chưa tìm thấy trong các trang đã đọc.", "citations": []})
    ids = {"companyId": str(uuid4()), "tenderId": str(uuid4())}
    long = pages(extra=25)
    client.post("/v1/document-indexes", json=ids | {"pages": long})
    index: MemoryIndex = app.state.index
    digest = digest_of([Page(**page) for page in long])
    # A stored copy that splitting the same pages again cannot give: only the first chapter.
    marked = build_graph(clean([Page(**page) for page in long[:2]]))
    index.save(UUID(ids["companyId"]), UUID(ids["tenderId"]), digest, marked)
    question = {"question": "Bảo đảm dự thầu?", "context": context, "pages": long}

    stored = client.post("/v1/answers", json=question | ids).json()["explanation"]["scope"]
    other_company = client.post("/v1/answers", json=question | ids | {"companyId": str(uuid4())}).json()
    rebuilt = client.post("/v1/answers", json=question).json()["explanation"]["scope"]

    assert stored["clausesSearched"] == len(marked.clauses) < rebuilt["clausesSearched"]
    assert other_company["explanation"]["scope"] == rebuilt


def test_with_a_slow_embedder_the_command_answers_with_what_it_has_and_the_rest_follows(
    client: TestClient, monkeypatch,
) -> None:
    class StallsOnce:
        """Too slow for more than one batch within the command, as a model without a GPU on a long tender."""

        name = "fake-model"
        calls = 0

        def embed(self, texts, seconds):
            self.calls += 1
            if self.calls == 2:
                raise EmbedderError("too slow")
            return [[1.0, 0.0] for _ in texts]

    monkeypatch.setattr(clause_search, "INDEX_BATCH", 4)
    index = MemoryIndex()
    app.dependency_overrides[get_knowledge] = lambda: ClauseSearch(index, StallsOnce())
    body = index_body()

    answered = client.post("/v1/document-indexes", json=body).json()

    # The test client runs what was put off before it returns, so the store is complete by now.
    digest = digest_of([Page(**page) for page in body["pages"]])
    stored = index.vector_keys(UUID(body["companyId"]), UUID(body["tenderId"]), digest, "fake-model")
    assert answered["vectors"] == 4 < answered["clauses"] == len(stored)
