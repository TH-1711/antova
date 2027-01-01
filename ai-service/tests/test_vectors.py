"""The embedding model as one more vote in the search. The model here is a fake one: no network, no weights."""

import json
import time
from collections.abc import Sequence
from uuid import uuid4

import httpx
import psycopg
import pytest

from app.config import DEFAULT_EMBEDDER_MODEL, load_settings
from app.embedding.embedder import BATCH, MAX_CHARS, EmbedderError, HttpEmbedder, embed_or_none
from app.embedding.graph import build_graph
from app.embedding.retrieve import retrieve
from app.embedding import search as clause_search
from app.embedding.search import ClauseSearch, find_clauses, finish_vectors, index_clauses
from app.embedding.store import MemoryIndex, clean, digest_of, indexed
from app.errors import StoreUnavailable
from app.shared import Page
from tests.tender_text import tender_pages

SMALL = 1_100
FILLER = "Quy định chung về điều kiện nghiệm thu hàng hóa sau khi giao tại kho của bên mua. " * 16


class ByTopic:
    """Vectors of two directions: texts about validity point one way, everything else the other."""

    name = "fake-model"

    def __init__(self, fails: bool = False, batches: int | None = None) -> None:
        self.fails, self.asked, self.batches, self.texts = fails, 0, batches, 0

    def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
        self.asked += 1
        if self.fails or (self.batches is not None and self.asked > self.batches):
            raise EmbedderError("down")
        self.texts += len(texts)
        return [[1.0, 0.0] if "hiệu lực của E-HSDT" in text or "còn giá trị" in text else [0.0, 1.0] for text in texts]


def serving(handler) -> HttpEmbedder:
    return HttpEmbedder("http://embedder.test/", "bge", transport=httpx.MockTransport(handler))


def test_texts_go_out_in_batches_cut_to_size_and_come_back_in_order() -> None:
    seen: list[dict] = []

    def handler(request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        seen.append(body)
        rows = [{"index": i, "embedding": [float(len(text)), 1.0]} for i, text in enumerate(body["input"])]
        return httpx.Response(200, json={"data": list(reversed(rows))})

    texts = ["a" * (n + 1) for n in range(BATCH + 2)] + ["b" * (MAX_CHARS + 500)]
    vectors = serving(handler).embed(texts, seconds=5)

    assert [request_body["model"] for request_body in seen] == ["bge", "bge"]
    assert [len(request_body["input"]) for request_body in seen] == [BATCH, 3]
    assert [vector[0] for vector in vectors] == [*range(1, BATCH + 3), MAX_CHARS]


@pytest.mark.parametrize("reply", [
    httpx.Response(500, json={"error": "busy"}),
    httpx.Response(200, json={"data": []}),
    httpx.Response(200, json={"rows": []}),
    httpx.Response(200, json={"data": [{"index": 0, "embedding": [1.0]}, {"index": 1, "embedding": [1.0, 2.0]}]}),
    httpx.Response(200, json={"data": [{"index": 0, "embedding": []}, {"index": 1, "embedding": []}]}),
    httpx.Response(200, content=b'{"data": [{"index": 0, "embedding": [NaN, 1.0]}, {"index": 1, "embedding": [1.0, 1.0]}]}'),
])
def test_a_failed_or_malformed_reply_is_an_error_and_the_caller_goes_on_without_vectors(reply: httpx.Response) -> None:
    embedder = serving(lambda request: reply)

    with pytest.raises(EmbedderError):
        embedder.embed(["một", "hai"], seconds=5)
    assert embed_or_none(embedder, ["một", "hai"], seconds=5) is None
    assert embed_or_none(None, ["một"], seconds=5) is None
    with pytest.raises(EmbedderError, match="out of time"):
        embedder.embed(["một"], seconds=0)


def test_a_clause_near_in_meaning_is_found_although_no_word_matches() -> None:
    graph = build_graph(tender_pages())

    by_words = retrieve("còn giá trị bao lâu", graph, SMALL)
    with_vectors = retrieve("còn giá trị bao lâu", graph, SMALL, nearest=["II/E-CDNT 17.1", "không có"])

    found = {hit.clause.id: hit.found_by for hit in with_vectors.hits}
    assert "II/E-CDNT 17.1" not in {hit.clause.id for hit in by_words.hits}
    assert found["II/E-CDNT 17.1"] == "MEANING"
    # Its instruction comes along through the pair, as with any other start.
    assert found["I/17.1"] == "LINK"


def test_indexing_stores_a_vector_for_each_clause_and_the_search_uses_them() -> None:
    search, owner = ClauseSearch(MemoryIndex(), ByTopic()), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]

    graph, vectors = index_clauses(search, owner, pages)
    found = find_clauses(search, "còn giá trị bao lâu", pages, owner, 24_000, reword=lambda: "")

    assert vectors == len(graph.clauses)
    by_id = {hit.clause.id: hit.found_by for hit in found.hits}
    assert by_id["II/E-CDNT 17.1"] == "MEANING"
    # Without the owner nothing says whose vectors to read, so only the words vote.
    unowned = find_clauses(search, "còn giá trị bao lâu", pages, None, 24_000, reword=lambda: "")
    assert "MEANING" not in {hit.found_by for hit in unowned.hits}


def test_a_broken_embedder_never_breaks_indexing_or_a_question() -> None:
    search, owner = ClauseSearch(MemoryIndex(), ByTopic(fails=True)), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]

    graph, vectors = index_clauses(search, owner, pages)
    found = find_clauses(search, "bảo đảm dự thầu", pages, owner, 24_000, reword=lambda: "")

    assert (len(graph.clauses) > 11, vectors) == (True, 0)
    assert {hit.clause.id for hit in found.hits} >= {"I/18.1", "II/E-CDNT 18.2"}


def test_a_short_tender_is_sent_whole_without_asking_the_embedder() -> None:
    embedder = ByTopic()
    search, owner = ClauseSearch(MemoryIndex(), embedder), (uuid4(), uuid4())

    found = find_clauses(search, "còn giá trị bao lâu", tender_pages(), owner, 24_000, reword=lambda: "never")

    assert {hit.found_by for hit in found.hits} == {"ALL"} and embedder.asked == 0


def test_the_embedder_is_off_unless_its_address_is_set() -> None:
    assert (load_settings({}).embedder_url, load_settings({}).embedder_model) == ("", DEFAULT_EMBEDDER_MODEL)
    settings = load_settings({"ANTOVA_EMBEDDER_URL": " http://127.0.0.1:8090 ", "ANTOVA_EMBEDDER_MODEL": "x"})
    assert (settings.embedder_url, settings.embedder_model) == ("http://127.0.0.1:8090", "x")


class NoVectorExtension(MemoryIndex):
    """A database whose user may not create the vector extension."""

    def save_vectors(self, *args) -> int:
        raise psycopg.errors.InsufficientPrivilege("permission denied to create extension")


class Down(MemoryIndex):
    def load(self, *args):
        raise psycopg.OperationalError("connection refused")


def test_vectors_that_cannot_be_stored_leave_an_index_that_works_on_words() -> None:
    search, owner = ClauseSearch(NoVectorExtension(), ByTopic()), (uuid4(), uuid4())

    graph, vectors = index_clauses(search, owner, tender_pages())

    assert (vectors, search.index.load(*owner, digest_of(tender_pages())) is graph) == (0, True)


def test_a_database_that_is_down_fails_the_index_command_with_a_named_error_but_never_a_question() -> None:
    search, owner = ClauseSearch(Down(), ByTopic()), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]

    with pytest.raises(StoreUnavailable):
        index_clauses(search, owner, pages)
    found = find_clauses(search, "bảo đảm dự thầu", pages, owner, 24_000, reword=lambda: "")
    assert {hit.clause.id for hit in found.hits} >= {"I/18.1", "II/E-CDNT 18.2"}


def test_a_question_that_comes_with_older_pages_does_not_replace_the_stored_tender_or_its_vectors() -> None:
    search, owner = ClauseSearch(MemoryIndex(), ByTopic()), (uuid4(), uuid4())
    current = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]
    older = current[:-1]
    index_clauses(search, owner, current)

    find_clauses(search, "còn giá trị bao lâu", older, owner, 24_000, reword=lambda: "")
    again = find_clauses(search, "còn giá trị bao lâu", current, owner, 24_000, reword=lambda: "")

    assert search.index.load(*owner, digest_of(current)) is not None
    assert "MEANING" in {hit.found_by for hit in again.hits}


def test_a_nul_character_from_a_broken_pdf_is_dropped_before_storing() -> None:
    assert clean([Page(page=1, text="Bảo đảm\x00 dự thầu")])[0].text == "Bảo đảm dự thầu"


def test_a_reply_that_trickles_in_is_cut_off_at_the_limit_for_the_whole_call() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        time.sleep(0.6)
        return httpx.Response(200, json={"data": [{"index": 0, "embedding": [1.0, 1.0]}]})

    started = time.monotonic()

    with pytest.raises(EmbedderError, match="too slow"):
        serving(handler).embed(["một"], seconds=0.1)
    assert time.monotonic() - started < 0.4


def test_a_slow_embedder_keeps_the_batches_it_finished_and_indexing_again_goes_on_from_there(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    monkeypatch.setattr(clause_search, "INDEX_BATCH", 10)
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]
    slow, able = ByTopic(batches=2), ByTopic()

    graph, first = index_clauses(ClauseSearch(index, slow), owner, pages)
    _, second = index_clauses(ClauseSearch(index, able), owner, pages)
    _, third = index_clauses(ClauseSearch(index, able), owner, pages)

    assert len(graph.clauses) > 30 and first == 20
    assert (second, third, able.texts) == (len(graph.clauses), len(graph.clauses), len(graph.clauses) - 20)
    assert index.vector_keys(*owner, digest_of(pages), able.name) == {clause.id for clause in graph.clauses}


def test_vectors_of_a_tender_that_was_replaced_meanwhile_are_not_stored_and_not_counted() -> None:
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]

    class AnotherUploadLands(ByTopic):
        def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
            indexed(index, *owner, pages[:2])
            return super().embed(texts, seconds)

    embedder = AnotherUploadLands()

    _, vectors = index_clauses(ClauseSearch(index, embedder), owner, pages)

    assert (vectors, embedder.asked) == (0, 1)
    assert index.vector_keys(*owner, digest_of(pages), embedder.name) == set()


def test_stored_vectors_of_another_size_are_left_out_of_the_search() -> None:
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    digest = digest_of(tender_pages())
    indexed(index, *owner, tender_pages())
    index.save_vectors(*owner, digest, "m", {"I/18.1": [1.0, 0.0], "I/17.1": [1.0, 0.0, 0.0], "not a clause": [1.0, 0.0]})

    assert index.nearest(*owner, digest, "m", [1.0, 0.0], 5) == ["I/18.1"]


def test_text_typed_in_decomposed_letters_is_split_like_any_other() -> None:
    import unicodedata

    pages = [Page(page=page.page, text=unicodedata.normalize("NFD", page.text)) for page in tender_pages()]

    assert [c.id for c in build_graph(clean(pages)).clauses] == [c.id for c in build_graph(clean(tender_pages())).clauses]


def test_what_the_index_command_had_no_time_for_is_embedded_after_it_and_only_that(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    monkeypatch.setattr(clause_search, "INDEX_BATCH", 10)
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]
    graph, first = index_clauses(ClauseSearch(index, ByTopic(batches=2)), owner, pages)
    able = ByTopic()

    finish_vectors(ClauseSearch(index, able), owner, pages)
    finish_vectors(ClauseSearch(index, able), owner, pages)
    finish_vectors(ClauseSearch(index, able), owner, pages[:2])
    finish_vectors(ClauseSearch(index, None), owner, pages)

    assert (first, able.texts) == (20, len(graph.clauses) - 20)
    assert index.vector_keys(*owner, digest_of(pages), able.name) == {clause.id for clause in graph.clauses}


def test_no_batch_is_started_that_the_time_left_cannot_hold(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(clause_search, "INDEX_BATCH", 10)
    monkeypatch.setattr(clause_search, "INDEX_SECONDS", 0.25)
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]

    class TakesItsTime(ByTopic):
        def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
            time.sleep(0.15)
            return super().embed(texts, seconds)

    embedder = TakesItsTime()

    _, vectors = index_clauses(ClauseSearch(index, embedder), owner, pages)

    # The second batch would end after the limit, so it is not asked for: one batch stored, one call made.
    assert (vectors, embedder.asked) == (10, 1)


def test_indexing_the_same_pages_while_their_vectors_are_being_finished_only_counts() -> None:
    index, owner = MemoryIndex(), (uuid4(), uuid4())
    pages = tender_pages() + [Page(page=number, text=FILLER) for number in range(60, 85)]
    counted: list[int] = []

    class IndexedAgainMeanwhile(ByTopic):
        def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
            if not counted:
                counted.append(-1)
                counted[0] = index_clauses(ClauseSearch(index, self), owner, pages)[1]
            return super().embed(texts, seconds)

    indexed(index, *owner, pages)
    embedder = IndexedAgainMeanwhile()

    finish_vectors(ClauseSearch(index, embedder), owner, pages)

    # The index command that came in the middle embedded nothing: every text went through the model once.
    clauses = len(index.load(*owner, digest_of(pages)).clauses)
    assert counted == [0] and embedder.texts == clauses

