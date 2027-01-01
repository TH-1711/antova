"""The clauses of one tender and the references between them, held in memory for one request."""

from collections import defaultdict
from collections.abc import Mapping, Sequence
from dataclasses import dataclass
from heapq import heappop, heappush
from itertools import count

from app.etl.clauses import DATA_ROW_PREFIX, PATH_SEPARATOR, Clause, split_clauses
from app.etl.links import Link, find_links
from app.shared import Page


@dataclass(frozen=True)
class Reach:
    """How strongly a clause belongs to the answer. trail is the chain of links that led to it, empty at a start."""

    score: float
    trail: tuple[Link, ...] = ()


class Graph:
    def __init__(self, clauses: Sequence[Clause], links: Sequence[Link]) -> None:
        self.clauses = tuple(clauses)
        # Kept as given, so the graph can be stored and built again.
        self.links = tuple(links)
        self._order = {clause.id: position for position, clause in enumerate(clauses)}
        self._numbers: dict[str, list[str]] = defaultdict(list)
        self._out: dict[str, list[Link]] = defaultdict(list)
        self._open: dict[str, list[Link]] = defaultdict(list)
        for clause in clauses:
            if clause.number:
                self._numbers[clause.number.removeprefix(DATA_ROW_PREFIX)].append(clause.id)
        for link in links:
            known = link.target in self._order and link.source in self._order
            (self._out if known else self._open)[link.source].append(link)

    def clause(self, clause_id: str) -> Clause:
        return self.clauses[self._order[clause_id]]

    def has(self, clause_id: str) -> bool:
        return clause_id in self._order

    def position(self, clause_id: str) -> int:
        """Reading order, so a list of clauses can be shown the way the tender has them."""
        return self._order[clause_id]

    def numbered(self, number: str) -> list[str]:
        """Clauses a reader means by "Mục 18.2": the instruction and the data sheet row of that number.

        "Mục 18" names a whole item, so every clause numbered 18.x when none is numbered 18 itself.
        """
        if number in self._numbers:
            return list(self._numbers[number])
        return [found for key, ids in self._numbers.items() if key.startswith(f"{number}.") for found in ids]

    def under_heading(self, chapter: str, number: str) -> list[str]:
        """Clauses under "Mục 2" of a chapter that has headings, not numbered items."""
        start = f"Mục {number.split('.')[0]}."
        return [
            clause.id for clause in self.clauses
            if clause.chapter == chapter and any(part.startswith(start) for part in clause.path.split(PATH_SEPARATOR))
        ]

    def word_before(self, clause_id: str) -> str:
        """The last word before this clause on the page where it begins. Empty when it begins the page."""
        position = self._order[clause_id]
        before, clause = self.clauses[position - 1], self.clauses[position]
        if position == 0 or before.parts[-1].page != clause.parts[0].page:
            return ""
        return (before.parts[-1].text.split() or [""])[-1]

    def rows_of(self, clause_id: str) -> list[str]:
        """The data sheet rows that give this instruction its value for the tender. Empty for a row itself."""
        if self.clause(clause_id).number.startswith(DATA_ROW_PREFIX):
            return []
        return [link.target for link in self._out.get(clause_id, []) if link.kind == "PAIRS_WITH" and link.target]

    def open_links(self, clause_id: str) -> list[Link]:
        """References of a clause to something that is not among the loaded pages."""
        return list(self._open.get(clause_id, []))

    @property
    def open_link_count(self) -> int:
        return sum(len(links) for links in self._open.values())

    def spread(self, starts: Mapping[str, float], max_hops: int, decay: float) -> dict[str, Reach]:
        """Follows references from the starts, strongest first. Each hop keeps decay of the score.

        A pair costs no hop and no score: the data sheet row and its instruction are one rule in two places.
        A clause is settled once, so a ring of references ends.
        """
        settled: dict[str, Reach] = {}
        order = count()
        queue: list[tuple[float, int, str, int, tuple[Link, ...]]] = []
        for clause_id, score in starts.items():
            if clause_id in self._order:
                heappush(queue, (-score, next(order), clause_id, 0, ()))
        while queue:
            negative, _, clause_id, hops, trail = heappop(queue)
            if clause_id in settled:
                continue
            settled[clause_id] = Reach(-negative, trail)
            for link in self._out.get(clause_id, []):
                paired = link.kind == "PAIRS_WITH"
                steps = hops if paired else hops + 1
                if link.target and link.target not in settled and steps <= max_hops:
                    score = negative if paired else negative * decay
                    heappush(queue, (score, next(order), link.target, steps, (*trail, link)))
        return settled


def build_graph(pages: list[Page]) -> Graph:
    clauses = split_clauses(pages)
    return Graph(clauses, find_links(clauses))
