"""The only door to the embedding model, as app/llm is the only door to the language model.

The model runs in our own network, so no text of a tender leaves it to become a vector. Without one configured
the search still works on words and references: vectors are an extra vote, not a condition.
"""

import logging
import math
import time
from collections.abc import Sequence
from typing import Protocol

import httpx

from app.core.deadline import TooSlow, run_within
from app.llm.outbound import outbound_text

LOG = logging.getLogger(__name__)
BATCH = 32
# A long clause says what it is about in its first part. The rest only costs time on a model without a GPU.
MAX_CHARS = 2_000
# The whole question waits on this one call, so it gives up early and the answer goes on without the vote.
QUERY_SECONDS = 3.0
INDEX_SECONDS = 40.0


class EmbedderError(Exception):
    """The embedding model failed or was too slow. Never shown to a user: the caller goes on without vectors."""


class Embedder(Protocol):
    name: str

    def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
        """One vector for each text, in order. seconds is the limit for all of them together."""


class HttpEmbedder:
    """POST {url}/v1/embeddings in the OpenAI shape, which TEI, Infinity, vLLM and Ollama all serve."""

    def __init__(self, url: str, model: str, transport: httpx.BaseTransport | None = None) -> None:
        self.name = model
        self._client = httpx.Client(base_url=url.rstrip("/"), transport=transport)

    def embed(self, texts: Sequence[str], seconds: float) -> list[list[float]]:
        deadline = time.monotonic() + seconds
        vectors: list[list[float]] = []
        for start in range(0, len(texts), BATCH):
            batch = [outbound_text(text)[:MAX_CHARS] for text in texts[start:start + BATCH]]
            vectors += self._embed_batch(batch, deadline - time.monotonic())
        return vectors

    def close(self) -> None:
        self._client.close()

    def _embed_batch(self, batch: list[str], seconds: float) -> list[list[float]]:
        if seconds <= 0:
            raise EmbedderError("out of time")
        try:
            # The timeout of the client is for each read: a reply that trickles in never hits it.
            vectors = run_within(seconds, lambda: self._post(batch, seconds))
        except TooSlow:
            raise EmbedderError("too slow") from None
        except (httpx.HTTPError, KeyError, TypeError, ValueError) as error:
            # The text is never logged, only what kind of failure it was.
            raise EmbedderError(type(error).__name__) from error
        if len(vectors) != len(batch) or len({len(vector) for vector in vectors}) != 1:
            raise EmbedderError("wrong number or size of vectors")
        if not vectors[0] or not all(math.isfinite(value) for vector in vectors for value in vector):
            raise EmbedderError("empty or not finite vectors")
        return vectors

    def _post(self, batch: list[str], seconds: float) -> list[list[float]]:
        response = self._client.post("/v1/embeddings", json={"model": self.name, "input": batch}, timeout=seconds)
        response.raise_for_status()
        rows = sorted(response.json()["data"], key=lambda row: row["index"])
        return [[float(value) for value in row["embedding"]] for row in rows]


def embed_or_none(embedder: Embedder | None, texts: Sequence[str], seconds: float) -> list[list[float]] | None:
    """None when there is no embedder or it failed: the caller then works without vectors."""
    if embedder is None or not texts:
        return None
    started = time.monotonic()
    try:
        vectors = embedder.embed(texts, seconds)
    except EmbedderError as error:
        LOG.warning("Embedding failed, going on without vectors: %s", error)
        return None
    LOG.info("Embedded %s texts in %.1f seconds with %s", len(texts), time.monotonic() - started, embedder.name)
    return vectors
