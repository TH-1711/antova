"""What a piece of data is, and why it is sent. The rules for each label live in app/rules/data_routing.yaml.

A type that is sent to a model says both. app/llm/outbound.py refuses a type that does not.
"""

from collections.abc import Iterator
from enum import Enum, StrEnum
from functools import lru_cache
from typing import Any, Literal, get_args, get_origin

from pydantic import BaseModel


class Label(StrEnum):
    """Put on a field with Annotated, or on a whole type with data_label. The label of a field wins."""

    PUBLIC = "PUBLIC"
    COMPANY = "COMPANY"
    SECRET = "SECRET"
    FREE_TEXT = "FREE_TEXT"


class Purpose(StrEnum):
    """The task a model gets the data for. DRAFT is split by section in the rule file."""

    EXTRACT = "EXTRACT"
    MODERATE = "MODERATE"
    REWRITE_QUESTION = "REWRITE_QUESTION"
    ANSWER = "ANSWER"
    DRAFT = "DRAFT"
    REVIEW = "REVIEW"
    SCAN_RISKS = "SCAN_RISKS"
    READ_COMPANY = "READ_COMPANY"
    LABEL_NEWS = "LABEL_NEWS"
    READ_REASON = "READ_REASON"
    WORK_PACKAGE = "WORK_PACKAGE"
    CONSULT = "CONSULT"
    PLAN = "PLAN"
    ROUTE = "ROUTE"
    SUMMARIZE = "SUMMARIZE"
    ASK_COLLEAGUE = "ASK_COLLEAGUE"


class Destination(StrEnum):
    """Where a model runs. LOCAL is our own machine: nothing leaves, so nothing is hidden."""

    LOCAL = "LOCAL"
    VNPT = "VNPT"
    CLAUDE = "CLAUDE"


def field_label(model: type[BaseModel], name: str) -> Label | None:
    return next((item for item in model.model_fields[name].metadata if isinstance(item, Label)), None)


@lru_cache(maxsize=256)
def require_declared(model: type[BaseModel]) -> None:
    """A mistake of the programmer, so it stops the request instead of sending data nobody thought about."""
    if getattr(model, "sent_for", None) is None:
        raise TypeError(f"{model.__name__} is sent to a model but does not say what for, see data_label and sent_for in app/shared.py")
    missing = unlabeled(model)
    if missing:
        raise TypeError(f"Fields sent to a model without a label: {', '.join(missing)}")


def unlabeled(model: type[BaseModel]) -> list[str]:
    """Fields that reach a model and have no label of their own or from their type."""
    missing = []
    for name, field in model.model_fields.items():
        # A field with exclude=True is never part of the JSON.
        if field_label(model, name) or field.exclude:
            continue
        nested = list(_models_in(field.annotation))
        for inner in nested:
            missing += unlabeled(inner)
        if not nested and getattr(model, "data_label", None) is None and not _is_fixed(field.annotation):
            missing.append(f"{model.__name__}.{name}")
    return missing


def _models_in(annotation: Any) -> Iterator[type[BaseModel]]:
    if isinstance(annotation, type) and issubclass(annotation, BaseModel):
        yield annotation
    for part in get_args(annotation):
        yield from _models_in(part)


def _is_fixed(annotation: Any) -> bool:
    """A value from a list in the code, such as a section name, says nothing about the company."""
    if get_origin(annotation) is Literal:
        return True
    parts = get_args(annotation)
    if parts:
        return all(_is_fixed(part) for part in parts)
    return isinstance(annotation, type) and (annotation in (bool, type(None)) or issubclass(annotation, Enum))
