"""The index in Postgres, schema ai. One row for a tender document, its clauses as nodes, its references as edges."""

from uuid import UUID, uuid4

from psycopg.types.json import Jsonb

from app.core.db import Pool
from app.embedding.graph import Graph
from app.embedding.laws import Law
from app.embedding.postgres_vectors import PostgresVectors
from app.embedding.store import SPLITTER, Trace, Vectors
from app.etl.clauses import Clause
from app.etl.links import Link
from app.shared import Page

MAX_CONNECTIONS = 4
CLAUSE = "CLAUSE"
LAW = "LAW"
# Every link is read from the wording of the tender by code. A link a model proposes would say so here.
ORIGIN = "CODE"

# shared marks data every company may read, such as a law. A row is either of one company or shared, never unsaid.
# Nodes that are not clauses (requirements, loss cases, laws) have no document and are named by kind and key.
TABLES = """
create table if not exists ai.document (
    id uuid primary key,
    company_id uuid not null,
    tender_id uuid not null,
    content_hash text not null,
    splitter text not null,
    created_at timestamptz not null default now(),
    unique (company_id, tender_id)
);
create table if not exists ai.node (
    id uuid primary key,
    kind text not null,
    company_id uuid,
    shared boolean not null default false,
    document_id uuid references ai.document (id) on delete cascade,
    tender_id uuid,
    key text not null,
    position integer not null default 0,
    chapter text not null default '',
    number text not null default '',
    path text not null default '',
    text text not null,
    parts jsonb not null default '[]',
    type_codes text[] not null default '{}',
    valid_from date,
    valid_to date,
    created_at timestamptz not null default now(),
    check ((company_id is null) = shared)
);
create unique index if not exists node_clause_key on ai.node (document_id, key) where document_id is not null;
create unique index if not exists node_item_key on ai.node (kind, company_id, key)
    where document_id is null and company_id is not null;
create unique index if not exists node_shared_key on ai.node (kind, key) where shared;
create index if not exists node_by_tender on ai.node (company_id, tender_id);
create table if not exists ai.edge (
    id uuid primary key,
    company_id uuid,
    shared boolean not null default false,
    document_id uuid references ai.document (id) on delete cascade,
    from_id uuid not null references ai.node (id) on delete cascade,
    to_id uuid references ai.node (id) on delete cascade,
    target_text text,
    kind text not null,
    origin text not null,
    page integer,
    quote text not null default '',
    position integer not null default 0,
    check ((company_id is null) = shared)
);
create index if not exists edge_by_document on ai.edge (document_id);
create index if not exists edge_from on ai.edge (from_id);
create index if not exists edge_to on ai.edge (to_id);
create table if not exists ai.trace (
    id uuid primary key,
    company_id uuid not null,
    tender_id uuid not null,
    feature text not null,
    mode text not null,
    clauses_searched integer not null,
    sent_keys text[] not null,
    cited_keys text[] not null,
    flags text[] not null,
    seconds real not null,
    created_at timestamptz not null default now()
);
create index if not exists trace_by_tender on ai.trace (company_id, tender_id, created_at);
"""
NODE = (
    "insert into ai.node (id, kind, company_id, document_id, tender_id, key, position, chapter, number, path,"
    " text, parts) values (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)"
)
EDGE = (
    "insert into ai.edge (id, company_id, document_id, from_id, to_id, target_text, kind, origin, page, quote,"
    " position) values (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)"
)


class PostgresIndex:
    def __init__(self, pool: Pool) -> None:
        self._pool = pool
        self._vectors = PostgresVectors(pool)
        with pool.connection() as connection:
            connection.execute(TABLES, prepare=False)  # several statements at once

    def load(self, company_id: UUID, tender_id: UUID, digest: str) -> Graph | None:
        # One snapshot for the three reads. Without it a save between them would give a tender with no clauses.
        with self._pool.connection() as connection, connection.transaction():
            connection.execute("set transaction isolation level repeatable read")
            document = connection.execute(
                "select id from ai.document where company_id = %s and tender_id = %s"
                " and content_hash = %s and splitter = %s",
                [company_id, tender_id, digest, SPLITTER],
            ).fetchone()
            if document is None:
                return None
            nodes = connection.execute(
                "select id, key, chapter, number, path, parts from ai.node"
                " where document_id = %s and company_id = %s order by position",
                [document["id"], company_id],
            ).fetchall()
            edges = connection.execute(
                "select from_id, to_id, kind, page, quote from ai.edge"
                " where document_id = %s and company_id = %s order by position",
                [document["id"], company_id],
            ).fetchall()
        keys = {node["id"]: node["key"] for node in nodes}
        clauses = [
            Clause(node["key"], node["chapter"], node["number"], node["path"],
                   tuple(Page(**part) for part in node["parts"]))
            for node in nodes
        ]
        links = [
            Link(keys[edge["from_id"]], keys.get(edge["to_id"]), edge["kind"], edge["page"], edge["quote"])
            for edge in edges
        ]
        return Graph(clauses, links)

    def save(self, company_id: UUID, tender_id: UUID, digest: str, graph: Graph) -> None:
        document_id = uuid4()
        ids = {clause.id: uuid4() for clause in graph.clauses}
        nodes = [
            (ids[clause.id], CLAUSE, company_id, document_id, tender_id, clause.id, position, clause.chapter,
             clause.number, clause.path, clause.text,
             Jsonb([part.model_dump(mode="json", exclude_defaults=False) for part in clause.parts]))
            for position, clause in enumerate(graph.clauses)
        ]
        edges = [
            (uuid4(), company_id, document_id, ids[link.source], ids.get(link.target or ""),
             None if link.target else link.quote, link.kind, ORIGIN, link.page, link.quote, position)
            for position, link in enumerate(graph.links)
        ]
        with self._pool.connection() as connection, connection.transaction(), connection.cursor() as cursor:
            # Two index requests for one tender take turns, so the one that came last is the one that stays.
            cursor.execute("select pg_advisory_xact_lock(hashtextextended(%s, 0))", [f"{company_id}:{tender_id}"])
            cursor.execute(
                "delete from ai.document where company_id = %s and tender_id = %s", [company_id, tender_id],
            )
            cursor.execute(
                "insert into ai.document (id, company_id, tender_id, content_hash, splitter)"
                " values (%s, %s, %s, %s, %s)",
                [document_id, company_id, tender_id, digest, SPLITTER],
            )
            cursor.executemany(NODE, nodes)
            cursor.executemany(EDGE, edges)

    def save_trace(self, trace: Trace) -> None:
        with self._pool.connection() as connection:
            connection.execute(
                "insert into ai.trace (id, company_id, tender_id, feature, mode, clauses_searched, sent_keys,"
                " cited_keys, flags, seconds) values (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s)",
                [uuid4(), trace.company_id, trace.tender_id, trace.feature, trace.mode, trace.clauses_searched,
                 list(trace.sent), list(trace.cited), list(trace.flags), trace.seconds],
            )

    def save_vectors(self, company_id: UUID, tender_id: UUID, digest: str, model: str, vectors: Vectors) -> int:
        return self._vectors.save(company_id, tender_id, digest, model, vectors)

    def vector_keys(self, company_id: UUID, tender_id: UUID, digest: str, model: str) -> set[str]:
        return self._vectors.keys(company_id, tender_id, digest, model)

    def nearest(
        self, company_id: UUID, tender_id: UUID, digest: str, model: str, query: list[float], limit: int,
    ) -> list[str]:
        return self._vectors.nearest(company_id, tender_id, digest, model, query, limit)

    def save_law(self, law: Law) -> None:
        """number holds the code a tender names the document by, path its title."""
        with self._pool.connection() as connection:
            # One statement, so two requests for the same new id cannot both insert.
            connection.execute(
                "insert into ai.node (id, kind, shared, key, number, path, text, valid_from, valid_to)"
                " values (%s, %s, true, %s, %s, %s, %s, %s, %s)"
                " on conflict (kind, key) where shared do update set number = excluded.number,"
                " path = excluded.path, text = excluded.text, valid_from = excluded.valid_from,"
                " valid_to = excluded.valid_to",
                [uuid4(), LAW, law.id, law.code, law.title, law.title, law.valid_from, law.valid_to],
            )

    def delete_law(self, law_id: str) -> None:
        with self._pool.connection() as connection:
            connection.execute("delete from ai.node where kind = %s and shared and key = %s", [LAW, law_id])

    def laws(self, codes: set[str]) -> list[Law]:
        with self._pool.connection() as connection:
            rows = connection.execute(
                "select key, number, path, valid_from, valid_to from ai.node"
                " where kind = %s and shared and number = any(%s)",
                [LAW, list(codes)],
            ).fetchall()
        return [Law(row["key"], row["number"], row["path"], row["valid_from"], row["valid_to"]) for row in rows]
