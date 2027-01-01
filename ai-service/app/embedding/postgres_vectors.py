"""Vectors of clauses in Postgres with pgvector. Made only when an embedder is used, so plain Postgres still works."""

from uuid import UUID

from psycopg import sql
from psycopg.errors import UndefinedTable

from app.core.db import Pool
from app.embedding.store import SPLITTER, Vectors

# The extension may sit in another schema than ai, which is the only one on the search path of this service.
EXTENSION_SCHEMA = (
    "select n.nspname from pg_extension e join pg_namespace n on n.oid = e.extnamespace where e.extname = 'vector'"
)
TABLE = """
create table if not exists ai.node_vector (
    node_id uuid not null references ai.node (id) on delete cascade,
    model text not null,
    embedding {vector} not null,
    primary key (node_id, model)
)
"""
OF_DOCUMENT = (
    " from ai.node n join ai.document d on d.id = n.document_id"
    " where d.company_id = %s and d.tender_id = %s and d.content_hash = %s and d.splitter = %s"
)
VECTORS_OF_DOCUMENT = (
    " from ai.node_vector v join ai.node n on n.id = v.node_id join ai.document d on d.id = n.document_id"
    " where d.company_id = %s and d.tender_id = %s and d.content_hash = %s and d.splitter = %s and v.model = %s"
)


class PostgresVectors:
    def __init__(self, pool: Pool) -> None:
        self._pool = pool

    def save(self, company_id: UUID, tender_id: UUID, digest: str, model: str, vectors: Vectors) -> int:
        """How many were stored. Fewer than given when the tender was replaced while they were being made."""
        with self._pool.connection() as connection, connection.transaction():
            connection.execute("create extension if not exists vector")
            vector = self._vector_type(connection)
            connection.execute(sql.SQL(TABLE).format(vector=vector))
            nodes = connection.execute("select n.id, n.key" + OF_DOCUMENT, [company_id, tender_id, digest, SPLITTER])
            rows = [(node["id"], model, _literal(vectors[node["key"]])) for node in nodes if node["key"] in vectors]
            insert = sql.SQL(
                "insert into ai.node_vector (node_id, model, embedding) values (%s, %s, %s::{vector})"
                " on conflict (node_id, model) do update set embedding = excluded.embedding"
            ).format(vector=vector)
            with connection.cursor() as cursor:
                cursor.executemany(insert, rows)
        return len(rows)

    def keys(self, company_id: UUID, tender_id: UUID, digest: str, model: str) -> set[str]:
        with self._pool.connection() as connection:
            try:
                rows = connection.execute(
                    "select n.key" + VECTORS_OF_DOCUMENT, [company_id, tender_id, digest, SPLITTER, model],
                ).fetchall()
            except UndefinedTable:
                # No tender was ever embedded.
                return set()
        return {row["key"] for row in rows}

    def nearest(
        self, company_id: UUID, tender_id: UUID, digest: str, model: str, query: list[float], limit: int,
    ) -> list[str]:
        with self._pool.connection() as connection:
            schema = connection.execute(EXTENSION_SCHEMA).fetchone()
            if schema is None:
                return []
            name = sql.Identifier(schema["nspname"])
            search = sql.SQL(
                "select n.key" + VECTORS_OF_DOCUMENT
                + " order by v.embedding operator({schema}.<=>) %s::{schema}.vector limit %s"
            ).format(schema=name)
            values = [company_id, tender_id, digest, SPLITTER, model, _literal(query), limit]
            try:
                return [row["key"] for row in connection.execute(search, values).fetchall()]
            except UndefinedTable:
                # No tender was ever embedded.
                return []

    @staticmethod
    def _vector_type(connection) -> sql.Composed:  # noqa: ANN001 - a psycopg connection of this pool
        schema = connection.execute(EXTENSION_SCHEMA).fetchone()["nspname"]
        return sql.SQL("{}.vector").format(sql.Identifier(schema))


def _literal(vector: list[float]) -> str:
    return "[" + ",".join(repr(float(value)) for value in vector) + "]"
