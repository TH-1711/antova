"""Keeps the clauses and references of a tender between requests, and a trace of each answer.

The stored index is a copy, never the source. An answer uses it only when it was built from exactly the pages
that came with the question, by the splitter that runs now. Anything else is built again from those pages.
"""

import hashlib
import logging
import math
import unicodedata
from collections.abc import Iterator
from contextlib import contextmanager
from dataclasses import dataclass
from datetime import date
from threading import Lock
from typing import Protocol
from uuid import UUID

import psycopg

from app.embedding.graph import Graph, build_graph
from app.embedding.laws import Law, by_code
from app.etl.tidy import tidy_pages
from app.shared import Mode, Page

LOG = logging.getLogger(__name__)
Vectors = dict[str, list[float]]
POOL_SECONDS = 2
# Changed whenever etl/clauses.py or etl/links.py cut or link differently, so older indexes are built again.
SPLITTER = "2"


@dataclass(frozen=True)
class Trace:
    """What one answer read and quoted, as clause keys and flags. Never the question or text of the tender."""

    company_id: UUID
    tender_id: UUID
    feature: str
    mode: Mode
    clauses_searched: int
    sent: tuple[str, ...]
    cited: tuple[str, ...]
    flags: tuple[str, ...]
    seconds: float


class IndexStore(Protocol):
    def load(self, company_id: UUID, tender_id: UUID, digest: str) -> Graph | None:
        """The stored graph of a tender, or None when none was stored from pages with this digest."""

    def save(self, company_id: UUID, tender_id: UUID, digest: str, graph: Graph) -> None:
        """Replaces what was stored for this tender of this company."""

    def save_trace(self, trace: Trace) -> None: ...

    def save_vectors(self, company_id: UUID, tender_id: UUID, digest: str, model: str, vectors: Vectors) -> int:
        """Adds the vectors of clauses of a stored tender, by clause id, and returns how many were stored.

        0 when the tender is not stored from pages with this digest, for example because it was replaced meanwhile.
        """

    def vector_keys(self, company_id: UUID, tender_id: UUID, digest: str, model: str) -> set[str]:
        """The clause ids of a stored tender that already have a vector of this model."""

    def nearest(
        self, company_id: UUID, tender_id: UUID, digest: str, model: str, query: list[float], limit: int,
    ) -> list[str]:
        """Clause ids of a stored tender, nearest to the query first. Empty when it has no vectors of this model."""

    def save_law(self, law: Law) -> None:
        """Adds a legal document or replaces the one with the same id. Laws are shared by every company."""

    def delete_law(self, law_id: str) -> None: ...

    def laws(self, codes: set[str]) -> list[Law]:
        """Every known document with one of these codes. Two may share a code: a law and the one it replaced."""


def clean(pages: list[Page]) -> list[Page]:
    """Tidy text, with the scan mark kept: the explanation needs it. A NUL from a broken PDF cannot be stored.

    Letters are composed, because headings and clause numbers are found by patterns written in composed letters.
    """
    return [
        Page(page=page.page, text=unicodedata.normalize("NFC", tidy.text.replace("\x00", "")), scanned=page.scanned)
        for page, tidy in zip(pages, tidy_pages(pages), strict=True)
    ]


def digest_of(pages: list[Page]) -> str:
    """The same pages give the same digest, whatever order the fields of the request came in."""
    digest = hashlib.sha256(SPLITTER.encode())
    for page in pages:
        digest.update(f"\x00{page.page}\x00{int(page.scanned)}\x00{page.text}".encode())
    return digest.hexdigest()


def indexed(store: IndexStore, company_id: UUID, tender_id: UUID, pages: list[Page]) -> Graph:
    """The graph of these pages: the stored one when it was built from exactly them, else built and stored now."""
    digest = digest_of(pages)
    graph = store.load(company_id, tender_id, digest)
    if graph is None:
        graph = build_graph(clean(pages))
        store.save(company_id, tender_id, digest, graph)
    return graph


def graph_for_answer(store: IndexStore, company_id: UUID | None, tender_id: UUID | None, pages: list[Page]) -> Graph:
    """The stored graph when it was built from exactly these pages, else one built in memory.

    An answer only reads. Storing is for the index command alone: a question that comes with older pages must
    not replace the stored tender, whose vectors would go with it.
    """
    if company_id is not None and tender_id is not None:
        try:
            if stored := store.load(company_id, tender_id, digest_of(pages)):
                return stored
        except psycopg.Error as error:
            LOG.warning("The index could not be read, the tender was split in memory: %s", type(error).__name__)
    return build_graph(clean(pages))


def record(store: IndexStore, trace: Trace) -> None:
    """A lost trace must not cost the user the answer."""
    try:
        store.save_trace(trace)
    except psycopg.Error as error:
        LOG.warning("The trace of an answer could not be saved: %s", type(error).__name__)


class MemoryIndex:
    """Same behavior without a database. Everything is lost when the process stops."""

    def __init__(self) -> None:
        self._graphs: dict[tuple[UUID, UUID], tuple[str, Graph]] = {}
        self._vectors: dict[tuple[UUID, UUID, str, str], Vectors] = {}
        self._laws: dict[str, Law] = {}
        self.traces: list[Trace] = []
        self._lock = Lock()

    def load(self, company_id: UUID, tender_id: UUID, digest: str) -> Graph | None:
        with self._lock:
            stored = self._graphs.get((company_id, tender_id))
        return stored[1] if stored and stored[0] == digest else None

    def save(self, company_id: UUID, tender_id: UUID, digest: str, graph: Graph) -> None:
        with self._lock:
            self._graphs[company_id, tender_id] = (digest, graph)
            # Vectors belong to the pages they were made from, as the rows in Postgres go with their document.
            for key in [key for key in self._vectors if key[:2] == (company_id, tender_id) and key[2] != digest]:
                del self._vectors[key]

    def save_trace(self, trace: Trace) -> None:
        with self._lock:
            self.traces.append(trace)

    def save_vectors(self, company_id: UUID, tender_id: UUID, digest: str, model: str, vectors: Vectors) -> int:
        graph = self.load(company_id, tender_id, digest)
        if graph is None:
            return 0
        kept = {key: vector for key, vector in vectors.items() if graph.has(key)}
        with self._lock:
            self._vectors.setdefault((company_id, tender_id, digest, model), {}).update(kept)
        return len(kept)

    def vector_keys(self, company_id: UUID, tender_id: UUID, digest: str, model: str) -> set[str]:
        with self._lock:
            return set(self._vectors.get((company_id, tender_id, digest, model), {}))

    def nearest(
        self, company_id: UUID, tender_id: UUID, digest: str, model: str, query: list[float], limit: int,
    ) -> list[str]:
        with self._lock:
            stored = self._vectors.get((company_id, tender_id, digest, model), {})
            # A model that changed its size under the same name: its older vectors cannot be compared.
            vectors = {key: vector for key, vector in stored.items() if len(vector) == len(query)}
        ranked = sorted(vectors, key=lambda key: -_cosine(vectors[key], query))
        return ranked[:limit]

    def save_law(self, law: Law) -> None:
        with self._lock:
            self._laws[law.id] = law

    def delete_law(self, law_id: str) -> None:
        with self._lock:
            self._laws.pop(law_id, None)

    def laws(self, codes: set[str]) -> list[Law]:
        with self._lock:
            return [law for law in self._laws.values() if law.code in codes]


def known_laws(store: IndexStore, codes: set[str], as_of: date) -> dict[str, Law]:
    """By code, the document that counts on as_of. Empty when the store cannot be read: the documents are then
    shown as not loaded, and the answer goes on."""
    if not codes:
        return {}
    try:
        return by_code(store.laws(codes), as_of)
    except psycopg.Error as error:
        LOG.warning("The legal documents could not be read: %s", type(error).__name__)
        return {}


def _cosine(left: list[float], right: list[float]) -> float:
    dot = sum(a * b for a, b in zip(left, right, strict=True))
    size = math.sqrt(sum(a * a for a in left)) * math.sqrt(sum(b * b for b in right))
    return dot / size if size else 0.0


@contextmanager
def open_index(url: str | None) -> Iterator[IndexStore]:
    """Without a database the index lives in memory, so a tender is split again after a restart."""
    if not url:
        yield MemoryIndex()
        return
    # Imported here because postgres_store imports this module.
    from app.core.db import open_pool
    from app.embedding.postgres_store import MAX_CONNECTIONS, PostgresIndex

    # An answer makes up to four reads. Each waits this long at most for a connection when the database is down.
    with open_pool(url, MAX_CONNECTIONS, timeout=POOL_SECONDS) as pool:
        yield PostgresIndex(pool)
