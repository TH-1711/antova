"""Measures the scoring against seed/dap_an.json, several times, because a model does not always answer the same.

Run in ai-service: .venv/bin/python -m app.pipeline.measure <seed folder> --out <folder> --llm smartbot
"""

import argparse
import json
import sys
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

from app.errors import AiError
from app.etl.evidence import normalize
from app.llm.client import LlmCall
from app.model.score import Condition, Consequence, FilePage
from app.pipeline.dossier import open_llm, read_conditions, read_file, score_files
from app.pipeline.hsmt import LLMS
from app.requirements.criteria import Unit

UNITS: dict[str | None, Unit] = {"VND": "VND", "ngày": "ngay"}
MISSING = "khong_trich_duoc"


@dataclass
class Run:
    """answers: what we got for each requirement of the answer file. None of it is averaged away."""

    dossier: str
    mode: str
    number: int
    answers: dict[str, str] = field(default_factory=dict)
    conclusion: str = ""
    calls: list[LlmCall] = field(default_factory=list)
    error: str = ""


def given_conditions(answer: dict[str, Any]) -> list[Condition]:
    """The requirements of the answer file itself, to measure only the reading of the company files."""
    results = {result["requirement_id"]: result for result in answer["results"]}
    conditions = []
    for item in answer["requirements"]:
        measured = not isinstance(item["threshold"], bool)
        severity = results[item["id"]]["severity"]
        conditions.append(Condition(
            id=item["id"], name=item["label"], file=item["file"], page=item["page"], quote=item["quote"],
            op=item["op"] if measured else None, value=item["threshold"] if measured else None,
            unit=UNITS[item["unit"]] if measured else None,
            consequence=Consequence.ADD_LATER if severity == "bo_sung_sau" else Consequence.REJECTED,
        ))
    return conditions


def match(wanted: dict[str, Any], conditions: list[Condition]) -> Condition | None:
    """Same page, and the same number or, without a number, the quote that shares the most words."""
    same_page = [c for c in conditions if (c.file, c.page) == (wanted["file"], wanted["page"])]
    if not isinstance(wanted["threshold"], bool):
        unit = UNITS[wanted["unit"]]
        exact = [c for c in same_page if (c.op, c.value, c.unit) == (wanted["op"], wanted["threshold"], unit)]
        return max(exact, key=lambda c: _overlap(wanted["quote"], c.quote), default=None)
    best = max(same_page, key=lambda c: _overlap(wanted["quote"], c.quote), default=None)
    return best if best and _overlap(wanted["quote"], best.quote) >= 0.6 else None


def _overlap(left: str, right: str) -> float:
    words = set(normalize(left).split())
    return len(words & set(normalize(right).split())) / len(words)


def measure(answer: dict[str, Any], seed: Path, mode: str, number: int, out: Path, kind: str) -> Run:
    run = Run(answer["dossier_id"], mode, number)
    tender = answer["tender_id"]
    try:
        # A folder for each run, so the cache never answers for the model.
        llm = open_llm(kind, out / f"{run.dossier}-{mode}-{number}", run.calls)
        source = read_file(seed / "hsmt" / f"{tender}.txt")
        conditions = given_conditions(answer) if mode == "given" else read_conditions([source], llm)
        company: list[FilePage] = [p for path in sorted((seed / "nang_luc").glob("*.txt")) for p in read_file(path)]
        result = score_files(tender, conditions, company, [page.text for page in source], llm)
    except AiError as error:
        run.error = error.message
        return run
    statuses = {row.requirement_id: str(row.status) for row in result.results}
    for item in answer["requirements"]:
        found = match(item, conditions) if mode == "full" else next(c for c in conditions if c.id == item["id"])
        run.answers[item["id"]] = statuses[found.id] if found else MISSING
    run.conclusion = str(result.conclusion)
    return run


def report(runs: list[Run], answers: list[dict[str, Any]]) -> str:
    wanted = {row["requirement_id"]: row["status"] for answer in answers for row in answer["results"]}
    conclusions = {answer["dossier_id"]: answer["conclusion"] for answer in answers}
    return "\n".join(_line(run, wanted, conclusions[run.dossier]) for run in runs)


def _line(run: Run, wanted: dict[str, str], conclusion: str) -> str:
    title = f"{run.dossier} {run.mode} {run.number}"
    if run.error:
        return f"{title}: LỖI {run.error}"
    wrong = [f"\n    {code}: {got}, đáp án {wanted[code]}" for code, got in run.answers.items() if got != wanted[code]]
    ending = "đúng" if run.conclusion == conclusion else f"SAI {run.conclusion}"
    tokens = f"{sum(c.input_tokens for c in run.calls)}+{sum(c.output_tokens for c in run.calls)} token"
    return (f"{title}: {len(run.answers) - len(wrong)}/{len(run.answers)}, kết luận {ending}, {len(run.calls)} lượt, "
            f"{tokens}, {sum(c.seconds for c in run.calls):.0f}s{''.join(wrong)}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Đo bộ chấm trên đáp án mẫu.")
    parser.add_argument("seed", type=Path)
    parser.add_argument("--out", type=Path, required=True, help="Phải là thư mục mới, để không dùng lại câu trả lời cũ.")
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--llm", choices=LLMS, default="api")
    args = parser.parse_args()
    if args.out.exists():
        print(f"{args.out} đã có. Chọn thư mục mới.", file=sys.stderr)
        return 1
    answers = json.loads((args.seed / "dap_an.json").read_text(encoding="utf-8"))
    jobs = [(a, m, n) for a in answers for m in ("given", "full") for n in range(1, args.runs + 1)]
    with ThreadPoolExecutor(4) as pool:
        runs = list(pool.map(lambda job: measure(job[0], args.seed, job[1], job[2], args.out, args.llm), jobs))
    print(report(runs, answers))
    return 1 if any(run.error for run in runs) else 0


if __name__ == "__main__":
    sys.exit(main())
