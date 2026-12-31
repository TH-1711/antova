"""Gán mức hậu quả theo bảng trong app/rules/severity.yaml. Mô hình không được gán."""

from pydantic import TypeAdapter

from app.core.rules import load_file
from app.requirements.criteria import Metric, Severity

_TABLE = load_file("severity")
# Checked while loading, so a misspelled metric or level stops the service instead of scoring wrongly.
RULES = TypeAdapter(dict[Metric, Severity]).validate_python(_TABLE["metrics"])
DEFAULT = TypeAdapter(Severity).validate_python(_TABLE["default"])


def has_rule(metric: Metric) -> bool:
    return metric in RULES


def severity_of(metric: Metric) -> Severity:
    return RULES.get(metric, DEFAULT)
