"""The clause search as one piece: the stored tender, the vote of the vectors when there are any, the retrieval."""

import logging
import time
from collections.abc import Callable
from dataclasses import dataclass
from threading import Lock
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
# What is lost when the time runs out in the middle of a batch, so it is small.
INDEX_BATCH = 8
# A model without a GPU needs minutes for a long tender. The index command answers within INDEX_SECONDS, and
# the clauses it had no time for are embedded after its answer, for at most this long.
FINISH_SECONDS = 1_800.0
Owner = tuple[UUID, UUID]
# The tenders whose vectors are being finished, so two index commands for the same pages do the work once.
_FINISHING: set[tuple[Owner, str]] = set()
_FINISHING_LOCK = Lock()


@dataclass(frozen=True)
class ClauseSearch:
    """What the search works with: where tenders are kept, and the embedding model when one is configured."""

    index: IndexStore
    embedder: Embedder | None = None


def index_clauses(search: ClauseSearch, owner: Owner, pages: list[Page]) -> tuple[Graph, int]:
    """Stores the tender and, with an embedder, the vector of each clause.

    Returns the graph and how many of its clauses have a stored vector now.
    """
    try:
        graph = indexed(search.index, *owner, pages)
    except psycopg.Error as error:
        LOG.warning("The index could not be stored: %s", type(error).__name__)
        raise StoreUnavailable("Chưa lưu được chỉ mục HSMT. Vui lòng nạp lại sau ít phút.") from error
    if search.embedder is None:
        return graph, 0
    digest = digest_of(pages)
    try:
        with _FINISHING_LOCK:
            finishing = (owner, digest) in _FINISHING
        if finishing:
            # The same pages were indexed a moment ago and their vectors are still being made. Count, do not redo.
            have = search.index.vector_keys(*owner, digest, search.embedder.name)
            return graph, sum(clause.id in have for clause in graph.clauses)
        return graph, _embed_missing(search.index, search.embedder, owner, digest, graph, INDEX_SECONDS)
    except psycopg.Error as error:
        # For example a database user that may not create the vector extension. The clauses are stored.
        LOG.warning("The vectors could not be stored, the index works on words: %s", type(error).__name__)
        return graph, 0


def finish_vectors(search: ClauseSearch, owner: Owner, pages: list[Page]) -> None:
    """Embeds the clauses index_clauses had no time for. Meant to run after the index command has answered."""
    if search.embedder is None:
        return
    digest = digest_of(pages)
    with _FINISHING_LOCK:
        if (owner, digest) in _FINISHING:
            return
        _FINISHING.add((owner, digest))
    try:
        graph = search.index.load(*owner, digest)
        if graph is not None:
            _embed_missing(search.index, search.embedder, owner, digest, graph, FINISH_SECONDS)
    except psycopg.Error as error:
        LOG.warning("The vectors could not be finished, the index works on words: %s", type(error).__name__)
    finally:
        with _FINISHING_LOCK:
            _FINISHING.discard((owner, digest))


def _embed_missing(
    index: IndexStore, embedder: Embedder, owner: Owner, digest: str, graph: Graph, seconds: float,
) -> int:
    """Embeds the clauses that have no vector yet, and returns how many have one afterwards.

    Each batch is stored as it comes back. A model too slow for the whole tender keeps what it finished, and
    whoever indexes the same pages next goes on from there.
    """
    have = index.vector_keys(*owner, digest, embedder.name)
    missing = [clause for clause in graph.clauses if clause.id not in have]
    stored = len(graph.clauses) - len(missing)
    deadline, slowest = time.monotonic() + seconds, 0.0
    for start in range(0, len(missing), INDEX_BATCH):
        left = deadline - time.monotonic()
        if left <= slowest:
            # No time for one more batch. Asking anyway would keep the model busy with an answer nobody reads.
            break
        batch = missing[start:start + INDEX_BATCH]
        # The path goes in, so a short row such as "≥ 60 ngày" still carries what it is about.
        texts = [f"{clause.path}\n{clause.text}" for clause in batch]
        began = time.monotonic()
        vectors = embed_or_none(embedder, texts, min(left, INDEX_SECONDS))
        if vectors is None:
            break
        slowest = max(slowest, time.monotonic() - began)
        written = index.save_vectors(
            *owner, digest, embedder.name, {clause.id: vector for clause, vector in zip(batch, vectors, strict=True)},
        )
        stored += written
        if written < len(batch):
            # The tender was replaced while its vectors were being made. The newer index request makes its own.
            break
    return stored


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
