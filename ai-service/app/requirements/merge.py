"""Gộp các chỗ nhắc cùng một yêu cầu, giữ mọi căn cứ, và chuyển chỗ mâu thuẫn cho người xem."""

from collections.abc import Hashable, Iterable
from itertools import combinations

from app.etl.evidence import Evidence, normalize
from app.requirements.criteria import CheckedCriterion, Criterion, Metric, Requirement, Unit
from app.requirements.severity import severity_of
from app.shared import Citation

# Cả gói chỉ có một ngưỡng cho các chỉ tiêu này, nên nhắc ở hai nơi là cùng một yêu cầu.
ONCE_PER_TENDER: set[Metric] = {
    "avg_revenue", "net_worth", "tax_compliance", "defaulted_contracts", "similar_contract_value",
    "similar_contract_count", "bid_validity", "bid_security_value", "bid_security_validity", "contract_duration",
    "vendor_authorization", "manufacturer_support_letter",
}
# Hai chỉ tiêu nói về cùng một giấy tờ nhưng HSMT có thể quy định hậu quả khác nhau.
OVERLAPPING: list[tuple[Metric, Metric]] = [("vendor_authorization", "manufacturer_support_letter")]
TIME_UNITS: set[Unit] = {"gio", "ngay", "thang", "nam"}


def merge(items: Iterable[CheckedCriterion], evidence: Evidence) -> list[Requirement]:
    items = _adopt_stated_op(list(items))
    groups: dict[Hashable, list[CheckedCriterion]] = {}
    for index, item in enumerate(items):
        # Câu bị chặn chưa đáng tin, không gộp nó vào yêu cầu đã có căn cứ.
        key = ("rejected", index) if item.problem else _key(item)
        groups.setdefault(key, []).append(item)
    requirements = [_combine(group, evidence) for group in groups.values()]
    _flag_conflicts(requirements)
    return requirements


def _adopt_stated_op(items: list[CheckedCriterion]) -> list[CheckedCriterion]:
    """Chỗ chỉ nêu con số, như "hợp đồng có giá trị 900 triệu", theo phép so của chỗ ghi rõ "tối thiểu"."""
    usable = [item for item in items if not item.problem and item.criterion.metric in ONCE_PER_TENDER]
    stated = {_measure(item.criterion): item.criterion.op for item in usable if item.criterion.op in (">=", "<=")}
    adopted = []
    for item in items:
        op = stated.get(_measure(item.criterion))
        if op and not item.problem and item.criterion.op == "==":
            item = item.model_copy(update={"criterion": item.criterion.model_copy(update={"op": op})})
        adopted.append(item)
    return adopted


def _measure(criterion: Criterion) -> Hashable:
    return criterion.metric, criterion.value, criterion.unit


def _key(item: CheckedCriterion) -> Hashable:
    criterion = item.criterion
    threshold = (item.check, criterion.op, criterion.value, criterion.unit)
    if criterion.metric in ONCE_PER_TENDER:
        return criterion.metric, *threshold
    if criterion.value is not None and criterion.metric != "other":
        return criterion.metric, *threshold
    return criterion.metric, *threshold, normalize(criterion.name)


def _combine(group: list[CheckedCriterion], evidence: Evidence) -> Requirement:
    first = group[0]
    criteria = [item.criterion for item in group]
    return Requirement(
        **first.criterion.model_dump(include={"name", "group", "metric", "op", "value", "unit"}),
        also_named=[name for name in _unique(c.name for c in criteria) if name != first.criterion.name],
        applies_to=_unique(bidder for criterion in criteria for bidder in criterion.applies_to),
        documents=_unique(document for criterion in criteria for document in criterion.documents),
        sources=_sources(group, evidence),
        severity=severity_of(first.criterion.metric),
        check=first.check,
        notes=[first.problem] if first.problem else [],
    )


def _sources(group: list[CheckedCriterion], evidence: Evidence) -> list[Citation]:
    """Câu lặp nguyên văn ở trang khác cũng là căn cứ, nên ghi đủ các trang."""
    found: dict[tuple[int, str], Citation] = {}
    for item in group:
        page, quote = item.criterion.page, item.criterion.quote
        repeated = [] if item.problem else evidence.pages_with(quote)
        for number in [page, *(n for n in repeated if n != page)]:
            found.setdefault((number, normalize(quote)), Citation(page=number, quote=quote))
    return list(found.values())


def _flag_conflicts(requirements: list[Requirement]) -> None:
    usable = [item for item in requirements if item.check == "ok"]
    for left, right in combinations(usable, 2):
        pair = (left.metric, right.metric)
        same = left.metric == right.metric and left.metric in ONCE_PER_TENDER and _differ(left, right)
        if same or pair in OVERLAPPING or pair[::-1] in OVERLAPPING:
            for item, other in ((left, right), (right, left)):
                item.check, item.severity = "can_nguoi_xem", "can_lam_ro"
                item.notes.append(f'Đối chiếu với "{other.name}" ở trang {other.sources[0].page}: có thể mâu thuẫn.')


def _differ(left: Requirement, right: Requirement) -> bool:
    if left.value is None or right.value is None or _dimension(left.unit) != _dimension(right.unit):
        return False
    return (left.op, left.value, left.unit) != (right.op, right.value, right.unit)


def _dimension(unit: Unit | None) -> str | None:
    """Tỷ lệ phần trăm và số tiền không so được với nhau, còn ngày và tháng thì có."""
    return "thoi_gian" if unit in TIME_UNITS else unit


def _unique(values: Iterable) -> list:
    return list(dict.fromkeys(values))
