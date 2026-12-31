"""Asks TovaBot a set of questions on one tender, once for each way of searching, and grades the answers.

Run in ai-service: .venv/bin/python -m app.pipeline.tovabot <hsmt.pdf> ../seed/tovabot/cau_hoi.json
Always calls the real model of TovaBot and sends pages of the tender to it. Use a public tender only.
"""

import argparse
import json
import re
import sys
import time
from collections.abc import Sequence
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from threading import Lock
from typing import Any
from uuid import uuid4

from pydantic import BaseModel

from app.answers.schemas import AnswerRequest
from app.answers.service import answer
from app.config import Settings, load_settings, read_env
from app.embedding.embedder import HttpEmbedder
from app.embedding.search import ClauseSearch, Owner, index_clauses
from app.embedding.store import MemoryIndex
from app.errors import AiError
from app.etl import reader
from app.llm.client import Llm
from app.llm.fallback import answering_model, claude_models, rewriting_model
from app.shared import BidContext, Page, Tender

# How to search, and whose stored tender to read when the vectors vote.
Way = tuple[ClauseSearch | None, Owner | None]
TENDER = Tender(code="DO-THU", name="Gói thầu dùng để đo", investor="Chủ đầu tư", category="Hàng hóa")


@dataclass(frozen=True)
class Question:
    """sent and cite are groups of pages: one page of each group must be sent, or cited."""

    question: str
    found: bool = True
    sent: list[list[int]] = field(default_factory=list)
    cite: list[list[int]] = field(default_factory=list)
    words: list[str] = field(default_factory=list)


class _Recorder:
    """Keeps which pages went to the model, never their text."""

    def __init__(self, inner: Llm) -> None:
        self._inner = inner
        self.pages: list[int] = []

    def ask(self, instructions: str, data: BaseModel, output: Any) -> Any:
        self.pages = sorted({page.page for page in getattr(data, "pages", [])})
        return self._inner.ask(instructions, data, output)


class _SameRewrite:
    """Both searches get the same rewording of a question, so only the search differs."""

    def __init__(self, inner: Llm) -> None:
        self._inner, self._known, self._lock = inner, {}, Lock()

    def ask(self, instructions: str, data: BaseModel, output: Any) -> Any:
        key = data.model_dump_json()
        with self._lock:
            if key not in self._known:
                self._known[key] = self._inner.ask(instructions, data, output)
            return self._known[key]


def load_questions(path: Path) -> list[Question]:
    listed = json.loads(path.read_text(encoding="utf-8"))["questions"]
    return [Question(**one) for one in listed]


def measure(pages: list[Page], questions: Sequence[Question], settings: Settings, runs: int = 1) -> list[dict]:
    """One row for each question, search and run. A failed call is a row too, never dropped."""
    model = answering_model(settings) or (claude_models(settings) if settings.mode == "api" else None)
    if model is None:
        raise RuntimeError("Cần ANTOVA_LLM_TOVABOT=smartbot hoặc ANTOVA_AI_MODE=api để hỏi mô hình thật.")
    inner = rewriting_model(settings)
    rewriter = _SameRewrite(inner) if inner else None
    searches = _searches(settings, pages)
    context = BidContext(tender=TENDER, requirements=[], capabilities=[])
    rows = []
    for run in range(1, runs + 1):
        for number, question in enumerate(questions, 1):
            request = AnswerRequest(question=question.question, context=context, pages=pages)
            with ThreadPoolExecutor(len(searches)) as pool:
                jobs = {name: pool.submit(_ask, model, rewriter, request, way) for name, way in searches.items()}
            for name, job in jobs.items():
                rows.append({"run": run, "number": number, "search": name} | _grade(question, job.result()))
    return rows


def _searches(settings: Settings, pages: list[Page]) -> dict[str, Way]:
    """Whole pages, clauses by words and references, and clauses with vectors when an embedder is configured."""
    index = MemoryIndex()
    ways: dict[str, Way] = {"pages": (None, None), "clauses": (ClauseSearch(index), None)}
    if settings.embedder_url:
        search, owner = ClauseSearch(index, HttpEmbedder(settings.embedder_url, settings.embedder_model)), (uuid4(), uuid4())
        if index_clauses(search, owner, pages)[1]:
            ways["vectors"] = (search, owner)
    return ways


def _ask(model: Llm, rewriter: Llm | None, request: AnswerRequest, way: Way) -> dict:
    search, owner = way
    if owner:
        request = request.model_copy(update={"company_id": owner[0], "tender_id": owner[1]})
    recorder = _Recorder(model)
    started = time.monotonic()
    try:
        row = answer(request, recorder, rewriter, search).model_dump(mode="json")
    except AiError as error:
        row = {"error": type(error).__name__, "message": error.message}
    return row | {"seconds": round(time.monotonic() - started, 1), "sent_pages": recorder.pages}


def _grade(question: Question, row: dict) -> dict:
    cited = {citation["page"] for citation in row.get("citations", [])}
    text = row.get("answer", "").lower()
    sent = all(set(group) & set(row["sent_pages"]) for group in question.sent)
    right = (
        "error" not in row and row["found"] == question.found
        and all(set(group) & cited for group in question.cite)
        and all(_has_word(text, word.lower()) for word in question.words)
    )
    return row | {"question": question.question, "has_pages": sent, "right": right}


def _has_word(text: str, word: str) -> bool:
    """As a whole word or number: "0%" is not found inside "10%"."""
    return re.search(rf"(?<![\w.,]){re.escape(word)}(?!\w)", text) is not None


def summary(rows: Sequence[dict]) -> str:
    """Counts per search. A question counts as right only when every run of it is right."""
    names = dict.fromkeys(row["search"] for row in rows)
    return "\n".join(_line(name, [row for row in rows if row["search"] == name]) for name in names)


def _line(name: str, rows: Sequence[dict]) -> str:
    numbers = sorted({row["number"] for row in rows})
    right, sent = _in_every_run(rows, numbers, "right"), _in_every_run(rows, numbers, "has_pages")
    flagged = sum(1 for row in rows if (row.get("explanation") or {}).get("flags"))
    seconds = max((row["seconds"] for row in rows), default=0)
    wrong = [number for number in numbers if number not in right]
    return (
        f"{name}: đúng {len(right)}/{len(numbers)}, gửi đủ trang {len(sent)}/{len(numbers)}, "
        f"câu sai {wrong}, lượt có cờ {flagged}, lâu nhất {seconds} giây"
    )


def _in_every_run(rows: Sequence[dict], numbers: Sequence[int], key: str) -> list[int]:
    return [number for number in numbers if all(row[key] for row in rows if row["number"] == number)]


def main() -> int:
    parser = argparse.ArgumentParser(description="Đo TovaBot trên một HSMT công khai bằng mô hình thật.")
    parser.add_argument("pdf", type=Path)
    parser.add_argument("questions", type=Path)
    parser.add_argument("--runs", type=int, default=1)
    parser.add_argument("--out", type=Path, help="File JSON ghi từng lượt hỏi.")
    args = parser.parse_args()
    try:
        rows = measure(reader.read_pages(args.pdf), load_questions(args.questions), load_settings(read_env()), args.runs)
    except (AiError, RuntimeError, OSError) as error:
        print(error, file=sys.stderr)
        return 1
    if args.out:
        args.out.write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding="utf-8")
    print(summary(rows))
    return 0


if __name__ == "__main__":
    sys.exit(main())
