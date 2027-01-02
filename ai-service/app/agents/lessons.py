"""Which old lost bids an agent gets, and what the writer and the reviewer may do with them.

The backend compares the requirements and says how each case matched. Here the cases are handed to the agent that
owns those requirements. Only a case that was never tied to a requirement is still compared by words.
"""

from collections import Counter
from collections.abc import Sequence

from app.core.text import text
from app.embedding.experience import SEND_UP_TO, pick_cases
from app.model.problem import CitedCase, Problem, ProblemCode
from app.model.run import Lesson, MatchedCase, TaskState
from app.reviews.schemas import Finding, LossCause, MatchedBy, ReviewLossCase
from app.service.numbers import without_source
from app.shared import SourcedRequirement

# Given five at once, SmartBot mixed up which lesson belonged to which bid and blamed good drafts. Three went well.
REVIEW_UP_TO = 3
# Causes another way of writing can fix, or a question to the user. Too little capacity is neither.
FOR_WRITER = (LossCause.NOT_PROVEN, LossCause.MISSING_DOCUMENT)


def cases_for(
    owned: Sequence[SourcedRequirement], ids: Sequence[str | None], cases: Sequence[MatchedCase],
) -> list[MatchedCase]:
    """For the reviewer. Only the surest few: same metric, same group, then the ones only words can
    compare. ids are the ids of owned, in the same order."""
    useful = [case for case in cases if case.cause != LossCause.PRICE]
    asked = "\n".join(f"{requirement.name} {requirement.condition}" for requirement in owned)
    loose = [case for case in useful if case.matched_by in (None, "TEXT")]
    return [*_matched(useful, ids), *(picked.case for picked in pick_cases(asked, loose))][:REVIEW_UP_TO]


def lessons_for(ids: Sequence[str | None], cases: Sequence[MatchedCase]) -> list[Lesson]:
    """For the writer, by the number it sees each requirement under. Picked apart from the reviewer's cases, or a
    few cases about too little capacity would leave no room for the ones writing can fix."""
    fixable = [case for case in cases if case.cause in FOR_WRITER]
    return [
        Lesson(kind="DOCUMENT" if case.cause == LossCause.MISSING_DOCUMENT else "WRITE", avoid=case.lesson,
               requirements=[number for number, one in enumerate(ids, 1) if one in case.requirement_ids])
        for case in _matched(fixable, ids)[:SEND_UP_TO]
    ]


def for_reviewer(cases: Sequence[MatchedCase]) -> list[ReviewLossCase]:
    """Without the ids of the backend, which mean nothing to a model."""
    return [ReviewLossCase(**case.model_dump(include=set(ReviewLossCase.model_fields))) for case in cases]


def repeated_faults(found: Sequence[Finding], state: TaskState) -> list[Problem]:
    """What the reviewer said about the old cases, one note for each case that was really sent.

    Code sets the level: a sure case makes the agent fix its first draft by itself, once. After that it is only a
    hint, so a wrong opinion about an old bid never stands between the user and the approval.
    """
    pages = {requirement.page for requirement in state.context.requirements}
    cases = {case.id: case for case in state.loss_cases}
    notes: dict[str, Problem] = {}
    for issue in found:
        case = cases.get(issue.loss_case_id or "")
        if case is None or case.id in notes:
            continue
        notes[case.id] = Problem(
            code=ProblemCode.REVIEWER_NOTE, level="BLOCKER" if case.may_block and state.writes <= 1 else "SUGGESTION",
            page=issue.page if issue.page in pages else None, detail=_about_this_bid(issue.text, case, state),
            loss_case=CitedCase(**case.model_dump(include=set(CitedCase.model_fields))),
        )
    return list(notes.values())


def _about_this_bid(words: str, case: MatchedCase, state: TaskState) -> str:
    """A figure that only the old bid holds reads like one this tender asks for, so such words are replaced."""
    known = [state.content or "", state.context.model_dump_json()]
    known += [str(fact.amount) for fact in state.context.capabilities if fact.amount is not None]
    return text("LESSON_MISSED_HERE") if case.title in words or without_source(words, known) else words


def _matched(cases: Sequence[MatchedCase], ids: Sequence[str | None]) -> list[MatchedCase]:
    return [*_by_turns(cases, ids, "METRIC"), *_by_turns(cases, ids, "GROUP")]


def _by_turns(cases: Sequence[MatchedCase], ids: Sequence[str | None], kind: MatchedBy) -> list[MatchedCase]:
    """The first case of every requirement, then the second of every one, so one requirement with many cases does
    not push out the only case of another. The backend already put the better case of each first."""
    seen: Counter[str] = Counter()
    turns = []
    for case in cases:
        mine = [one for one in case.requirement_ids if one in ids]
        if case.matched_by == kind and mine:
            turns.append((min(seen[one] for one in mine), case))
            seen.update(mine)
    return [case for _, case in sorted(turns, key=lambda turn: turn[0])]
