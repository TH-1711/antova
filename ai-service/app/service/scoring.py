"""Scores a dossier. Only code decides here: no model is called, and missing evidence is never a failure."""

import re
from collections import defaultdict
from collections.abc import Mapping, Sequence
from datetime import date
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
    Evaluation,
    Fact,
    Finding,
    Reason,
    Rule,
    RuleResult,
)
from app.requirements.criteria import UNITS, Op, Unit, number_text
from app.service.numbers import Number, number_in_quote

# Same kinds and factors as app/service/numbers.py, so both sides can be compared.
KINDS: dict[Unit, tuple[str, int]] = {
    "gio": ("hour", 1), "ngay": ("day", 1), "thang": ("month", 1), "nam": ("month", 12), "phan_tram": ("percent", 1),
}
# A month has no fixed length. The comparison is only made when every length gives the same answer.
SHORTEST_MONTH, LONGEST_MONTH = 28, 31
# Units as people type them in the capability store.
UNIT_ALIASES: dict[str, Unit] = {
    "vnd": "VND", "đ": "VND", "đồng": "VND", "%": "phan_tram", "phan_tram": "phan_tram", "giờ": "gio", "gio": "gio",
    "ngày": "ngay", "ngay": "ngay", "tháng": "thang", "thang": "thang", "năm": "nam", "nam": "nam",
    "người": "nguoi", "nguoi": "nguoi", "hợp đồng": "hop_dong", "hop_dong": "hop_dong",
}
# A figure without a unit is only understood when it counts people or contracts.
COUNTS: set[Unit] = {"nguoi", "hop_dong"}
# One item that is large enough answers these: a company has several contracts of different sizes.
# TODO: a tender may want N contracts of this size each. That count is a separate requirement for now.
ANY_ONE = {"contract.similar_value"}
_FOREIGN_MONEY = re.compile(rf"(?<!\w){words('WORDS_FOREIGN_MONEY')}(?!\w)", re.IGNORECASE)


def score(conditions: Sequence[Condition], readings: Mapping[str, list[CheckedReading]],
          ignored_files: Sequence[str] = ()) -> DossierScore:
    results = [_check(condition, readings.get(condition.id, [])) for condition in conditions]
    return DossierScore(conclusion=conclude(results), results=results, ignored_files=list(ignored_files))


def evaluate(rules: Sequence[Rule], facts: Sequence[Fact], today: date | None = None) -> Evaluation:
    """Compares confirmed figures with thresholds. Whatever cannot be compared is unclear, never passed."""
    by_field: dict[str, list[Fact]] = defaultdict(list)
    for fact in facts:
        by_field[fact.field].append(fact)
    # TODO: expiry should be judged on the closing day of the tender, which the request does not carry yet.
    day = today or date.today()
    results = [_evaluate(rule, by_field.get(rule.field or "", []), day) for rule in rules]
    return Evaluation(conclusion=conclude(results), results=results)


def rank(features: Mapping[str, Mapping[str, float]], weights: Mapping[str, float]) -> list[tuple[str, float]]:
    """Highest weighted sum first, equal sums by id. A feature that is missing or has no weight counts as zero."""
    # TODO: which features and weights M2-09 means is not specified yet, so nothing calls this.
    totals = {key: sum(weights.get(name, 0) * value for name, value in own.items()) for key, own in features.items()}
    return sorted(totals.items(), key=lambda item: (-item[1], item[0]))


def conclude(results: Sequence[CheckResult | RuleResult]) -> Conclusion:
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
    pairs = [(item, number) for item in usable
             if (number := number_in_quote(item.reading.value, item.reading.quote))]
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
    return _across(value, number.key[0], condition.op, wanted, kind)


def _across(value: Decimal, has: str, op: Op, wanted: Decimal, kind: str) -> bool | None:
    """Compares across days and months only when every length of a month agrees."""
    if has == kind:
        return _compare(value, op, wanted)
    if (has, kind) == ("month", "day"):
        answers = {_compare(value * days, op, wanted) for days in (SHORTEST_MONTH, LONGEST_MONTH)}
    elif (has, kind) == ("day", "month"):
        answers = {_compare(value, op, wanted * days) for days in (SHORTEST_MONTH, LONGEST_MONTH)}
    else:
        return None
    return answers.pop() if len(answers) == 1 else None


def _evaluate(rule: Rule, facts: list[Fact], today: date) -> RuleResult:
    if not (rule.field and rule.op) or rule.value is None:
        return _ruled(rule, CheckStatus.UNCLEAR, Reason.NOT_COMPARABLE, facts)
    live = [fact for fact in facts if not _expired(fact, today)]
    if not live:
        return _ruled(rule, CheckStatus.UNCLEAR, Reason.FACT_EXPIRED if facts else Reason.NO_FACT, facts)
    status, reason, used = _judge(rule, live)
    if status == CheckStatus.PASSED and any(fact.missing_docs for fact in used):
        status, reason = CheckStatus.UNCLEAR, Reason.MISSING_DOCS
    return _ruled(rule, status, reason, used)


def _expired(fact: Fact, today: date) -> bool:
    return fact.expires_on is not None and fact.expires_on < today


def _judge(rule: Rule, facts: list[Fact]) -> tuple[CheckStatus, Reason, list[Fact]]:
    """The answer of all figures together, and the figures it rests on."""
    answers = [(fact, _fits(rule, fact)) for fact in facts]
    passing = [fact for fact, answer in answers if answer]
    if passing and rule.field in ANY_ONE and rule.op == ">=":
        # A contract with all its papers is enough, whatever the others lack.
        proven = [fact for fact in passing if not fact.missing_docs]
        return CheckStatus.PASSED, Reason.VALUE_MEETS, proven[:1] or passing
    status, reason = _decide_facts({answer for _, answer in answers})
    return status, reason, facts


def _decide_facts(answers: set[bool | None]) -> tuple[CheckStatus, Reason]:
    if answers == {True}:
        return CheckStatus.PASSED, Reason.VALUE_MEETS
    if answers == {False}:
        return CheckStatus.FAILED, Reason.VALUE_FAILS
    return CheckStatus.UNCLEAR, Reason.OTHER_UNIT if None in answers else Reason.FACTS_DISAGREE


def _fits(rule: Rule, fact: Fact) -> bool | None:
    """None when the figure is empty or does not measure the same thing as the threshold."""
    assert rule.op and rule.value is not None
    typed = (fact.unit or "").strip().casefold()
    unit = UNIT_ALIASES.get(typed) if typed else (rule.unit if rule.unit in COUNTS else None)
    if fact.value is None or unit is None or rule.unit is None:
        return None
    kind, factor = KINDS.get(rule.unit, (rule.unit, 1))
    has, scale = KINDS.get(unit, (unit, 1))
    return _across(Decimal(str(fact.value)) * scale, has, rule.op, Decimal(str(rule.value)) * factor, kind)


def _ruled(rule: Rule, status: CheckStatus, reason: Reason, facts: list[Fact]) -> RuleResult:
    found = "; ".join(dict.fromkeys(
        _figure(fact.value, UNIT_ALIASES.get((fact.unit or "").strip().casefold()) or rule.unit)
        for fact in facts if fact.value is not None))
    wanted = None
    if rule.op and rule.value is not None:
        sign = "" if rule.op == "==" else f"{rule.op} "
        wanted = f"{sign}{_figure(rule.value, rule.unit)}"
    words = text(f"score.{reason}", found=found, wanted=wanted)
    return RuleResult(
        requirement_id=rule.id, status=status, severity=_severity(status, rule.consequence), reason=words.strip(),
        page=rule.page, missing_docs=list(dict.fromkeys(doc for fact in facts for doc in fact.missing_docs)),
    )


def _figure(value: float, unit: Unit | None) -> str:
    return f"{number_text(value)} {UNITS[unit or 'khac']}".strip()


def _severity(status: CheckStatus, consequence: Consequence) -> Consequence | None:
    if status == CheckStatus.PASSED:
        return None
    if status == CheckStatus.UNCLEAR:
        return Consequence.READ_AGAIN
    # TODO: no rule yet says which failures can be repaired. For now: a failure whose requirement is neither
    # disqualifying nor open to later completion. A disqualifying one is never softened.
    return Consequence.FIXABLE if consequence == Consequence.READ_AGAIN else consequence


def _compare(value: Decimal, op: Op, wanted: Decimal) -> bool:
    return {">=": value >= wanted, "<=": value <= wanted, "==": value == wanted}[op]


def _wanted(condition: Condition) -> str:
    assert condition.value is not None
    sign = "" if condition.op == "==" else f"{condition.op} "
    return f"{sign}{_figure(condition.value, condition.unit)}"


def _result(
    condition: Condition, status: CheckStatus, reason: Reason, used: Sequence[CheckedReading] = (),
    confirm: bool = False, *, detail: str | None = None, found: str | None = None, wanted: str | None = None,
    start: str | None = None,
) -> CheckResult:
    """detail, found, wanted and start fill the gaps of the reason shown to the user."""
    severity = _severity(status, condition.consequence)
    words = text(f"score.{reason}", detail=detail, found=found, wanted=wanted, start=start)
    return CheckResult(
        requirement_id=condition.id, name=condition.name, status=status, severity=severity, reason_code=reason,
        reason=words.strip(), page=condition.page,
        company_value=found if found and condition.measured else None,
        sources=[item.reading for item in used], confirm=confirm,
    )
