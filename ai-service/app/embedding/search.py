"""The clause search as one piece: the stored tender, the vote of the vectors when there are any, the retrieval."""

import logging
from collections.abc import Callable
from dataclasses import dataclass
from uuid import UUID

import psycopg

from app.embedding.embedder import INDEX_SECONDS, QUERY_SECONDS, Embedder, embed_or_none
from app.embedding.graph import Graph
from app.embedding.retrieve import Retrieval, retrieve, sends_whole
from app.embedding.store import IndexStore, digest_of, graph_for_answer, indexed
from app.errors import StoreUnavailable
from app.shared import Page

LOG = logging.getLogger(__name__)
# How many clauses the vectors may vote for. More would let far matches crowd out the word matches.
NEAREST = 20
Owner = tuple[UUID, UUID]


@dataclass(frozen=True)
class ClauseSearch:
    """What the search works with: where tenders are kept, and the embedding model when one is configured."""

    index: IndexStore
    embedder: Embedder | None = None


def index_clauses(search: ClauseSearch, owner: Owner, pages: list[Page]) -> tuple[Graph, int]:
    """Stores the tender and, with an embedder, the vector of each clause. Returns the graph and how many vectors."""
    try:
        graph = indexed(search.index, *owner, pages)
    except psycopg.Error as error:
        LOG.warning("The index could not be stored: %s", type(error).__name__)
        raise StoreUnavailable("Chưa lưu được chỉ mục HSMT. Vui lòng nạp lại sau ít phút.") from error
    # The path goes in, so a short row such as "≥ 60 ngày" still carries what it is about.
    texts = [f"{clause.path}\n{clause.text}" for clause in graph.clauses]
    vectors = embed_or_none(search.embedder, texts, INDEX_SECONDS)
    if vectors is None or search.embedder is None:
        return graph, 0
    by_clause = {clause.id: vector for clause, vector in zip(graph.clauses, vectors, strict=True)}
    try:
        search.index.save_vectors(*owner, digest_of(pages), search.embedder.name, by_clause)
    except psycopg.Error as error:
        # For example a database user that may not create the vector extension. The clauses are stored.
        LOG.warning("The vectors could not be stored, the index works on words: %s", type(error).__name__)
        return graph, 0
    return graph, len(by_clause)


def find_clauses(
    search: ClauseSearch, question: str, pages: list[Page], owner: Owner | None, max_chars: int,
    reword: Callable[[], str],
) -> Retrieval:
    """The clauses to send for a question. reword is only called when the tender is too long to send whole."""
    company_id, tender_id = owner or (None, None)
    graph = graph_for_answer(search.index, company_id, tender_id, pages)
    if sends_whole(graph, max_chars):
        return retrieve(question, graph, max_chars)
    terms = reword()
    nearest = _nearest(search, owner, pages, f"{question}\n{terms}".strip())
    return retrieve(question, graph, max_chars, terms, nearest)


def _nearest(search: ClauseSearch, owner: Owner | None, pages: list[Page], query: str) -> list[str]:
    """Empty without an embedder, without stored vectors, or when either of them fails: the words still vote."""
    if owner is None or search.embedder is None:
        return []
    vectors = embed_or_none(search.embedder, [query], QUERY_SECONDS)
    if vectors is None:
        return []
    try:
        return search.index.nearest(*owner, digest_of(pages), search.embedder.name, vectors[0], NEAREST)
    except psycopg.Error as error:
        LOG.warning("The vectors could not be read, the search goes on with words: %s", type(error).__name__)
        return []
