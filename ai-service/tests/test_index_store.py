"""The stored index: in memory, and on Postgres when ANTOVA_TEST_DATABASE_URL is set.

    docker run -d --name antova-index-test -p 127.0.0.1:55436:5432 -e POSTGRES_USER=antova \\
        -e POSTGRES_PASSWORD=test-only -e POSTGRES_DB=antova pgvector/pgvector:pg17
    ANTOVA_TEST_DATABASE_URL=postgresql://antova:test-only@127.0.0.1:55436/antova pytest tests/test_index_store.py

Tests only add rows under random ids, they never delete rows of another test.
"""

import os
import threading
from collections.abc import Iterator
from datetime import date
from uuid import UUID, uuid4

import psycopg
import pytest

from app.core.db import open_pool
from app.embedding.graph import Graph, build_graph
from app.embedding.laws import Law
from app.embedding.postgres_store import PostgresIndex
from app.embedding.retrieve import retrieve
from app.embedding.store import IndexStore, MemoryIndex, Trace, clean, digest_of, indexed, known_laws
from app.shared import Page
from tests.tender_text import tender_pages

TEST_URL = "ANTOVA_TEST_DATABASE_URL"


@pytest.fixture(scope="session")
def database() -> str:
    url = os.environ.get(TEST_URL)
    if not url:
        pytest.skip(f"{TEST_URL} is not set")
    with psycopg.connect(url, autocommit=True) as connection:
        connection.execute("create schema if not exists ai")
    return url


@pytest.fixture(params=["memory", "postgres"])
def store(request: pytest.FixtureRequest) -> Iterator[IndexStore]:
    if request.param == "memory":
        yield MemoryIndex()
        return
    with open_pool(request.getfixturevalue("database"), 4) as pool:
        yield PostgresIndex(pool)


def shape(graph: Graph) -> tuple:
    """Everything a search or an explanation reads from a graph."""
    clauses = [(c.id, c.chapter, c.number, c.path, [(p.page, p.text, p.scanned) for p in c.parts]) for c in graph.clauses]
    return clauses, list(graph.links), graph.open_link_count


def test_a_stored_tender_comes_back_as_the_same_graph(store: IndexStore) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    pages[3] = Page(page=40, text=pages[3].text, scanned=True)

    built = indexed(store, company, tender, pages)
    loaded = store.load(company, tender, digest_of(pages))

    assert loaded is not None
    assert shape(loaded) == shape(built) == shape(build_graph(clean(pages)))
    found = retrieve("tín dụng", loaded, 1_100)
    assert [hit.clause.id for hit in found.hits] == ["I/18.1", "I/18.2", "I/18.8", "II/E-CDNT 18.2"]
    assert loaded.clause("II/E-CDNT 18.2").scanned


def test_other_pages_another_company_or_another_tender_never_get_the_stored_graph(store: IndexStore) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    indexed(store, company, tender, pages)
    changed = [*pages[:-1], Page(page=50, text=pages[-1].text + " Sửa đổi.")]

    assert store.load(company, tender, digest_of(changed)) is None
    assert store.load(uuid4(), tender, digest_of(pages)) is None
    assert store.load(company, uuid4(), digest_of(pages)) is None


def test_storing_again_replaces_the_tender_and_leaves_other_companies_alone(store: IndexStore) -> None:
    company, other, tender = uuid4(), uuid4(), uuid4()
    pages = tender_pages()
    shorter = pages[:2]
    indexed(store, company, tender, pages)
    indexed(store, other, tender, pages)

    replaced = indexed(store, company, tender, shorter)

    assert store.load(company, tender, digest_of(pages)) is None
    assert shape(store.load(company, tender, digest_of(shorter))) == shape(replaced)
    assert shape(store.load(other, tender, digest_of(pages))) == shape(build_graph(clean(pages)))


def test_a_trace_keeps_keys_and_flags(store: IndexStore, request: pytest.FixtureRequest) -> None:
    company, tender = uuid4(), uuid4()
    trace = Trace(company, tender, "ANSWER", "API", 11, ("I/18.1", "I/18.8"), ("I/18.8",), ("FROM_SCAN",), 0.25)

    store.save_trace(trace)

    assert _traces(store, company, request) == [(11, ["I/18.1", "I/18.8"], ["I/18.8"], ["FROM_SCAN"])]


def _traces(store: IndexStore, company: UUID, request: pytest.FixtureRequest) -> list[tuple]:
    if isinstance(store, MemoryIndex):
        return [(t.clauses_searched, list(t.sent), list(t.cited), list(t.flags)) for t in store.traces
                if t.company_id == company]
    with psycopg.connect(request.getfixturevalue("database")) as connection:
        rows = connection.execute(
            "select clauses_searched, sent_keys, cited_keys, flags from ai.trace where company_id = %s", [company],
        ).fetchall()
    return [tuple(row) for row in rows]


def test_the_digest_follows_the_text_the_page_number_and_the_scan_mark() -> None:
    pages = tender_pages()
    moved = [Page(page=page.page + 1, text=page.text) for page in pages]
    scanned = [Page(page=page.page, text=page.text, scanned=True) for page in pages]

    assert digest_of(pages) == digest_of(tender_pages())
    assert len({digest_of(pages), digest_of(moved), digest_of(scanned), digest_of(pages[:-1])}) == 4


def test_a_tender_stored_before_a_restart_is_still_there_after_it(database: str) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    with open_pool(database, 2) as pool:
        built = indexed(PostgresIndex(pool), company, tender, pages)

    with open_pool(database, 2) as pool:
        loaded = PostgresIndex(pool).load(company, tender, digest_of(pages))

    assert loaded is not None and shape(loaded) == shape(built)


def test_the_nearest_clauses_come_first_and_only_from_the_same_tender_and_model(store: IndexStore) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    graph = indexed(store, company, tender, pages)
    digest = digest_of(pages)
    # A made-up space of three directions: bid security, validity, everything else.
    vectors = {clause.id: [0.1, 0.1, 1.0] for clause in graph.clauses}
    vectors |= {"I/18.1": [1.0, 0.0, 0.0], "II/E-CDNT 18.2": [0.9, 0.1, 0.0], "I/17.1": [0.0, 1.0, 0.0]}

    assert store.nearest(company, tender, digest, "m1", [1.0, 0.0, 0.0], 3) == []
    store.save_vectors(company, tender, digest, "m1", vectors)

    assert store.nearest(company, tender, digest, "m1", [1.0, 0.0, 0.0], 2) == ["I/18.1", "II/E-CDNT 18.2"]
    assert store.nearest(company, tender, digest, "m1", [0.0, 1.0, 0.0], 1) == ["I/17.1"]
    assert store.nearest(company, tender, digest, "another model", [1.0, 0.0, 0.0], 2) == []
    assert store.nearest(uuid4(), tender, digest, "m1", [1.0, 0.0, 0.0], 2) == []
    assert store.nearest(company, tender, digest_of(pages[:2]), "m1", [1.0, 0.0, 0.0], 2) == []


def test_vectors_saved_again_replace_the_old_ones_and_vanish_with_the_tender(store: IndexStore) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    indexed(store, company, tender, pages)
    digest = digest_of(pages)
    store.save_vectors(company, tender, digest, "m1", {"I/18.1": [1.0, 0.0], "I/17.1": [0.0, 1.0]})
    store.save_vectors(company, tender, digest, "m1", {"I/18.1": [0.0, 1.0], "I/17.1": [1.0, 0.0]})

    assert store.nearest(company, tender, digest, "m1", [1.0, 0.0], 1) == ["I/17.1"]
    indexed(store, company, tender, pages[:2])
    assert store.nearest(company, tender, digest, "m1", [1.0, 0.0], 1) == []
    # Vectors for a tender that is not stored, or no longer stored in this form, are dropped.
    store.save_vectors(company, tender, digest, "m1", {"I/18.1": [1.0, 0.0]})
    assert store.nearest(company, tender, digest, "m1", [1.0, 0.0], 1) == []


def test_a_legal_document_is_shared_replaced_by_its_id_and_found_by_its_code(store: IndexStore) -> None:
    law_id, code = str(uuid4()), f"{uuid4().hex[:6]}/2099/NĐ-CP"
    store.save_law(Law(law_id, code, "Nghị định minh họa", date(2000, 1, 1)))
    store.save_law(Law(law_id, code, "Nghị định minh họa", date(2000, 1, 1), date(2001, 1, 1)))

    found = store.laws({code, "không có"})

    assert found == [Law(law_id, code, "Nghị định minh họa", date(2000, 1, 1), date(2001, 1, 1))]
    store.delete_law(law_id)
    store.delete_law(law_id)
    assert store.laws({code}) == []


def test_of_two_documents_with_one_code_the_one_in_force_on_the_day_counts(store: IndexStore) -> None:
    code = f"Luật minh họa {uuid4().hex[:6]}"
    old = Law(str(uuid4()), code, "Luật cũ", date(2013, 7, 1), date(2023, 12, 31))
    new = Law(str(uuid4()), code, "Luật mới", date(2024, 1, 1))
    for law in (new, old):
        store.save_law(law)

    assert known_laws(store, {code}, date(2020, 1, 1)) == {code: old}
    assert known_laws(store, {code}, date(2025, 1, 1)) == {code: new}
    # Neither is in force: the newest, whatever order they were stored in.
    assert known_laws(store, {code}, date(2000, 1, 1)) == {code: new}
    for law in (new, old):
        store.delete_law(law.id)


def test_vectors_are_added_batch_by_batch_and_counted_as_stored(store: IndexStore) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    digest = digest_of(pages)
    indexed(store, company, tender, pages)

    first = store.save_vectors(company, tender, digest, "m1", {"I/18.1": [1.0, 0.0]})
    second = store.save_vectors(company, tender, digest, "m1", {"I/17.1": [0.0, 1.0], "not a clause": [1.0, 1.0]})

    assert (first, second) == (1, 1)
    assert store.vector_keys(company, tender, digest, "m1") == {"I/18.1", "I/17.1"}
    assert store.vector_keys(company, tender, digest, "m2") == set()
    assert store.vector_keys(uuid4(), tender, digest, "m1") == set()
    assert store.save_vectors(company, tender, digest_of(pages[:2]), "m1", {"I/18.1": [1.0, 0.0]}) == 0


def test_a_save_waits_for_another_save_of_the_same_tender_and_then_goes_through(database: str) -> None:
    company, tender = uuid4(), uuid4()
    pages = tender_pages()
    digest, graph = digest_of(pages), build_graph(clean(pages))

    with open_pool(database, 4) as pool, psycopg.connect(database) as other:
        store = PostgresIndex(pool)
        other.execute("select pg_advisory_xact_lock(hashtextextended(%s, 0))", [f"{company}:{tender}"])
        saver = threading.Thread(target=store.save, args=(company, tender, digest, graph))
        saver.start()
        saver.join(0.5)
        waited = saver.is_alive() and store.load(company, tender, digest) is None
        other.rollback()
        saver.join(10)
        stored = store.load(company, tender, digest)

    assert waited and stored is not None and len(stored.clauses) == len(graph.clauses)


def test_saves_of_one_tender_at_the_same_moment_all_go_through_and_one_copy_stays(database: str) -> None:
    company, tender = uuid4(), uuid4()
    versions = [tender_pages(), tender_pages()[:2]]
    errors: list[Exception] = []

    with open_pool(database, 4) as pool:
        store = PostgresIndex(pool)

        def save(pages: list[Page]) -> None:
            try:
                for _ in range(15):
                    store.save(company, tender, digest_of(pages), build_graph(clean(pages)))
            except Exception as error:  # noqa: BLE001 - reported by the assertion below
                errors.append(error)

        savers = [threading.Thread(target=save, args=(pages,)) for pages in versions]
        for saver in savers:
            saver.start()
        for saver in savers:
            saver.join()
        loaded = [store.load(company, tender, digest_of(pages)) for pages in versions]

    assert errors == [] and sum(graph is not None for graph in loaded) == 1


def test_a_load_during_a_save_gives_a_whole_tender_or_none_never_an_empty_one(database: str) -> None:
    company, tender = uuid4(), uuid4()
    first, second = tender_pages(), tender_pages()[:2]
    sizes = {len(build_graph(clean(pages)).clauses) for pages in (first, second)}
    seen: list[int | None] = []

    with open_pool(database, 4) as pool:
        store = PostgresIndex(pool)
        indexed(store, company, tender, first)

        def swap() -> None:
            for turn in range(40):
                pages = second if turn % 2 == 0 else first
                store.save(company, tender, digest_of(pages), build_graph(clean(pages)))

        writer = threading.Thread(target=swap)
        writer.start()
        while writer.is_alive():
            for pages in (first, second):
                loaded = store.load(company, tender, digest_of(pages))
                seen.append(len(loaded.clauses) if loaded else None)
        writer.join()

    assert len(seen) > 20 and set(seen) <= {None, *sizes}
