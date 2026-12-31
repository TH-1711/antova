"""Finds the clauses that can answer a question: matching words pick where to start, references lead to the rest."""

import re
from collections import defaultdict
from collections.abc import Sequence
from dataclasses import dataclass
from itertools import chain
from typing import Literal

from app.embedding.graph import Graph
from app.etl.clauses import DATA_SHEET_CHAPTER, INSTRUCTIONS_CHAPTER, Clause
from app.etl.evidence import NEGATIONS
from app.etl.links import Link
from app.etl.relevance import rank_texts
from app.shared import Page

# Starting values, to be tuned on measured questions.
SEEDS = 8
MAX_HOPS = 2
HOP_DECAY = 0.5
# The usual constant of reciprocal rank fusion: how fast lower ranks stop counting.
RANK_SMOOTHING = 60
# What the model sees above each clause. A quote must never include it.
LABEL = "## "

# Also without accents, and with the chapter a reader may add: "muc 2 chuong III".
_NAMED = re.compile(r"(?:m[ụu]c|e-\s?cdnt)\s+(\d+(?:\.\d+)*)(?:\s+ch[ưu][ơo]ng\s+([ivx]+)\b)?", re.IGNORECASE)
_NUMBERED_CHAPTERS = (INSTRUCTIONS_CHAPTER, DATA_SHEET_CHAPTER)

# ALL: the tender is short and was sent whole. NUMBER: the question names the clause.
# MEANING: no word of the question is in the clause, its vector is near the vector of the question.
FoundBy = Literal["ALL", "NUMBER", "TEXT", "MEANING", "LINK"]


@dataclass(frozen=True)
class Hit:
    clause: Clause
    found_by: FoundBy
    trail: tuple[Link, ...] = ()


@dataclass(frozen=True)
class Retrieval:
    """hits are in reading order. graph is kept so the explanation can say how much was searched.

    skipped are clauses on the way to a hit that did not fit in what was sent, so the way can still be shown.
    """

    hits: tuple[Hit, ...]
    graph: Graph
    skipped: tuple[Hit, ...] = ()


def retrieve(
    question: str, graph: Graph, max_chars: int, terms: str = "", nearest: Sequence[str] = (),
) -> Retrieval:
    """The clauses to send for one question, at most max_chars of them.

    terms is the question in tender words. nearest are clause ids by their vectors, nearest first.
    """
    if sends_whole(graph, max_chars):
        return Retrieval(tuple(Hit(clause, "ALL") for clause in graph.clauses), graph)
    named = _named(question, graph)
    worded = _votes(question, terms, graph)
    ranking = _ranking(worded, nearest, graph)
    reached = graph.spread(dict(ranking[:SEEDS]) | dict.fromkeys(named, 1.0), MAX_HOPS, HOP_DECAY)
    by_score = sorted(reached, key=lambda clause_id: -reached[clause_id].score)
    # Text matches below the seeds fill what room is left, after everything the references led to.
    rest = [clause_id for clause_id, _ in ranking[SEEDS:] if clause_id not in reached]

    def hit(clause_id: str) -> Hit:
        trail = reached[clause_id].trail if clause_id in reached else ()
        if clause_id in named:
            return Hit(graph.clause(clause_id), "NUMBER", trail)
        by_seed: FoundBy = "TEXT" if graph.position(clause_id) in worded else "MEANING"
        return Hit(graph.clause(clause_id), "LINK" if trail else by_seed, trail)

    sent = _fill([*by_score, *rest], graph, max_chars)
    hits = [hit(clause_id) for clause_id in sent]
    on_the_way = {end for one in hits for link in one.trail for end in (link.source, link.target)} - set(sent)
    return Retrieval(_in_order(hits, graph), graph, _in_order([hit(clause_id) for clause_id in on_the_way], graph))


def sends_whole(graph: Graph, max_chars: int) -> bool:
    """True when the whole tender fits, labels counted, so nothing has to be searched for."""
    return sum(_sent_size(clause) for clause in graph.clauses) <= max_chars


def labelled_pages(found: Retrieval) -> list[Page]:
    """What the model reads: one entry for each clause on each page, under a line that says where it sits.

    A data sheet row comes right after the instruction it fills in, so the two are read as one rule.
    """
    return [
        Page(page=part.page, text=f"{LABEL}{hit.clause.path}\n{part.text}")
        for hit in _rows_after_instructions(found) for part in hit.clause.parts
    ]


def _rows_after_instructions(found: Retrieval) -> list[Hit]:
    """The hits in tender order, except that a data sheet row follows the instruction it fills in."""
    hits = {hit.clause.id: hit for hit in found.hits}
    rows = {clause_id: [row for row in found.graph.rows_of(clause_id) if row in hits] for clause_id in hits}
    moved = set(chain.from_iterable(rows.values()))
    ordered: list[Hit] = []
    for clause_id, hit in hits.items():
        if clause_id not in moved:
            ordered += [hit, *(hits[row] for row in rows[clause_id])]
    return ordered


def quotable_parts(found: Retrieval) -> list[Page]:
    """The only text a citation may quote: each clause on its own, without labels.

    A clause cut out of the middle of a sentence keeps the negation that stands right before it, so a quote of
    its first words cannot drop a "không" that the cut left in the clause above.
    """
    parts: list[Page] = []
    for hit in found.hits:
        first, *rest = hit.clause.parts
        word = found.graph.word_before(hit.clause.id)
        lead = f"{word} " if word.casefold() in NEGATIONS else ""
        parts += [first.model_copy(update={"text": lead + first.text}), *rest]
    return parts


def _in_order(hits: Sequence[Hit], graph: Graph) -> tuple[Hit, ...]:
    return tuple(sorted(hits, key=lambda hit: graph.position(hit.clause.id)))


def _sent_size(clause: Clause) -> int:
    """Characters the clause takes in what the model reads, its label on each page included."""
    return len(clause.text) + len(clause.parts) * (len(LABEL) + len(clause.path) + 1)


def _named(question: str, graph: Graph) -> list[str]:
    """Clauses the question names by number. With a chapter that has headings, the clauses under that heading."""
    named: list[str] = []
    for match in _NAMED.finditer(question):
        chapter = (match[2] or "").upper()
        headed = chapter and chapter not in _NUMBERED_CHAPTERS
        named += graph.under_heading(chapter, match[1]) if headed else graph.numbered(match[1])
    return named


def _votes(question: str, terms: str, graph: Graph) -> dict[int, float]:
    """Points by position of the clause. The question and its rewording each cast a ranked vote."""
    texts = [f"{clause.path}\n{clause.text}" for clause in graph.clauses]
    points: dict[int, float] = defaultdict(float)
    for words in filter(None, (question, terms)):
        for rank, index in enumerate(rank_texts(words, texts)):
            points[index] += 1 / (RANK_SMOOTHING + rank)
    return dict(points)


def _ranking(worded: dict[int, float], nearest: Sequence[str], graph: Graph) -> list[tuple[str, float]]:
    """Clause ids with a score from 0 to 1, best first. The vectors cast one more ranked vote, like the words."""
    points = defaultdict(float, worded)
    for rank, clause_id in enumerate(nearest):
        if graph.has(clause_id):
            points[graph.position(clause_id)] += 1 / (RANK_SMOOTHING + rank)
    top = max(points.values(), default=0.0)
    ordered = sorted(points, key=lambda index: (-points[index], index))
    return [(graph.clauses[index].id, points[index] / top) for index in ordered]


def _fill(clause_ids: Sequence[str], graph: Graph, max_chars: int) -> list[str]:
    """In the given order, skipping a clause that no longer fits."""
    picked, size = [], 0
    for clause_id in clause_ids:
        length = _sent_size(graph.clause(clause_id))
        if size + length <= max_chars:
            picked.append(clause_id)
            size += length
    return picked
