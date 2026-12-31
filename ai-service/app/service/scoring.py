"""Scores a dossier. Only code decides here: no model is called, and missing evidence is never a failure."""

import re
from collections.abc import Mapping, Sequence
from decimal import Decimal

from app.core.text import text
from app.core.words import words
from app.etl.evidence import normalize
from app.model.score import (
    CheckedReading,
    CheckResult,
    CheckStatus,
    Conclusion,
    Condition,
    Consequence,
    DossierScore,
    Finding,
    Reason,
)
from app.requirements.criteria import UNITS, Op, Unit, number_text
from app.service.company_reading import number_in_quote
from app.service.numbers import Number

# Same kinds and factors as app/service/numbers.py, so both sides can be compared.
KINDS: dict[Unit, tuple[str, int]] = {
    "gio": ("hour", 1), "ngay": ("day", 1), "thang": ("month", 1), "nam": ("month", 12), "phan_tram": ("percent", 1),
}
# A month has no fixed length. The comparison is only made when every length gives the same answer.
SHORTEST_MONTH, LONGEST_MONTH = 28, 31
_FOREIGN_MONEY = re.compile(rf"(?<!\w){words('WORDS_FOREIGN_MONEY')}(?!\w)", re.IGNORECASE)


def score(conditions: Sequence[Condition], readings: Mapping[str, list[CheckedReading]],
          ignored_files: Sequence[str] = ()) -> DossierScore:
    results = [_check(condition, readings.get(condition.id, [])) for condition in conditions]
    return DossierScore(conclusion=conclude(results), results=results, ignored_files=list(ignored_files))


def conclude(results: Sequence[CheckResult]) -> Conclusion:
    if any(r.status == CheckStatus.FAILED and r.severity == Consequence.REJECTED for r in results):
        return Conclusion.NOT_READY
    # Nothing to check is not the same as everything passed.
    if not results or any(r.status != CheckStatus.PASSED for r in results):
        return Conclusion.INCOMPLETE
    return Conclusion.READY


def _check(condition: Condition, readings: list[CheckedReading]) -> CheckResult:
    if condition.problem:
        return _result(condition, CheckStatus.UNCLEAR, condition.problem)
    usable = [item for item in readings if item.problem is None]
    if not usable:
        if readings:
            return _result(condition, CheckStatus.UNCLEAR, Reason.NOT_PROVEN, detail=readings[0].problem)
        return _result(condition, CheckStatus.UNCLEAR, Reason.NO_EVIDENCE)
    return _check_value(condition, usable) if condition.measured else _check_text(condition, usable)


def _check_text(condition: Condition, usable: list[CheckedReading]) -> CheckResult:
    findings = {item.reading.finding for item in usable}
    if findings == {Finding.MEETS}:
        return _result(condition, CheckStatus.PASSED, Reason.TEXT_MEETS, usable, confirm=True)
    if findings == {Finding.FAILS}:
        return _result(condition, CheckStatus.FAILED, Reason.TEXT_FAILS, usable, confirm=True)
    names = ", ".join(dict.fromkeys(item.reading.file for item in usable))
    return _result(condition, CheckStatus.UNCLEAR, Reason.FILES_DISAGREE, usable, found=names)


def _check_value(condition: Condition, usable: list[CheckedReading]) -> CheckResult:
    pairs = [(item, number) for item in usable if (number := number_in_quote(item.reading))]
    if not pairs:
        # Nothing to compare must never count as passed.
        return _result(condition, CheckStatus.UNCLEAR, Reason.NOT_PROVEN, detail=text("reading.VALUE_MISSING"))
    money = f" {UNITS['VND']}" if condition.unit == "VND" else ""
    found = "; ".join(dict.fromkeys(number.text + money for _, number in pairs))
    wanted = _wanted(condition)
    start = next((item.counted_from for item, _ in pairs if _other_start(condition, item)), None)
    status, reason = _decide({_meets(condition, item, number) for item, number in pairs}, start)
    return _result(condition, status, reason, usable, confirm=any(item.scanned for item in usable),
                   found=found, wanted=wanted, start=start)


def _decide(answers: set[bool | None], other_start: str | None) -> tuple[CheckStatus, Reason]:
    """Two different numbers that both pass, or both fail, still give one answer."""
    if answers == {False}:
        return CheckStatus.FAILED, Reason.VALUE_FAILS
    if None in answers:
        return CheckStatus.UNCLEAR, Reason.OTHER_UNIT
    if len(answers) > 1:
        return CheckStatus.UNCLEAR, Reason.FILES_DISAGREE
    return (CheckStatus.UNCLEAR, Reason.OTHER_START) if other_start else (CheckStatus.PASSED, Reason.VALUE_MEETS)


def _other_start(condition: Condition, item: CheckedReading) -> bool:
    """120 days from the day of issue end before 120 days from the closing of the tender."""
    if item.counted_from is None:
        return False
    wanted = normalize(condition.quote)
    if re.search(words("WORDS_COUNTED_FROM"), wanted):
        return " ".join(item.counted_from.split()[:4]) not in wanted
    return not re.search(words("WORDS_CLOSING"), item.counted_from)


def _meets(condition: Condition, item: CheckedReading, number: Number) -> bool | None:
    """None when the two amounts do not measure the same thing."""
    assert condition.op and condition.value is not None
    kind, factor = KINDS.get(condition.unit or "khac", ("", 1))
    wanted, value = Decimal(str(condition.value)) * factor, Decimal(number.key[1])
    if condition.unit == "VND" and _FOREIGN_MONEY.search(item.reading.quote):
        return None
    if number.key[0] == kind:
        return _compare(value, condition.op, wanted)
    if (number.key[0], kind) == ("month", "day"):
        answers = {_compare(value * days, condition.op, wanted) for days in (SHORTEST_MONTH, LONGEST_MONTH)}
    elif (number.key[0], kind) == ("day", "month"):
        answers = {_compare(value, condition.op, wanted * days) for days in (SHORTEST_MONTH, LONGEST_MONTH)}
    else:
        return None
    return answers.pop() if len(answers) == 1 else None


def _compare(value: Decimal, op: Op, wanted: Decimal) -> bool:
    return {">=": value >= wanted, "<=": value <= wanted, "==": value == wanted}[op]


def _wanted(condition: Condition) -> str:
    assert condition.value is not None
    sign = "" if condition.op == "==" else f"{condition.op} "
    return f"{sign}{number_text(condition.value)} {UNITS[condition.unit or 'khac']}".strip()


def _result(
    condition: Condition, status: CheckStatus, reason: Reason, used: Sequence[CheckedReading] = (),
    confirm: bool = False, *, detail: str | None = None, found: str | None = None, wanted: str | None = None,
    start: str | None = None,
) -> CheckResult:
    """detail, found, wanted and start fill the gaps of the reason shown to the user."""
    severity = {CheckStatus.PASSED: None, CheckStatus.UNCLEAR: Consequence.READ_AGAIN}.get(status, condition.consequence)
    words = text(f"score.{reason}", detail=detail, found=found, wanted=wanted, start=start)
    return CheckResult(
        requirement_id=condition.id, name=condition.name, status=status, severity=severity, reason_code=reason,
        reason=words.strip(), page=condition.page,
        company_value=found if found and condition.measured else None,
        sources=[item.reading for item in used], confirm=confirm,
    )
