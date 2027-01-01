"""The only way out for data that goes to a model: by label, by purpose and by destination.

The rules are in app/rules/data_routing.yaml. Code decides, never a model: a model that labels data has already seen it.
"""

import logging
import unicodedata
from collections import Counter
from collections.abc import Iterator
from enum import StrEnum
from typing import Any, get_args

from pydantic import BaseModel, ConfigDict

from app.core.labels import Destination, Label, Purpose, field_label, require_declared
from app.core.rules import load_file
from app.core.text import text
from app.drafts.schemas import CapabilityKind
from app.errors import PriceInText
from app.llm.masking import MASK, mask
from app.service.bid_price import BidPrice, find_bid_prices
from app.shared import Capability, DraftKind

LOG = logging.getLogger(__name__)


class Action(StrEnum):
    KEEP = "KEEP"
    HIDE_PRICE = "HIDE_PRICE"
    BLOCK_PRICE = "BLOCK_PRICE"
    DROP = "DROP"


class Rules(BaseModel):
    """The rule file. A misspelled or missing name stops the service while it starts."""

    model_config = ConfigDict(extra="forbid")

    labels: dict[Label, Action]
    secret_amounts: frozenset[CapabilityKind]
    needs: dict[str, frozenset[CapabilityKind]]


def load_rules() -> Rules:
    rules = Rules.model_validate(load_file("data_routing"))
    tasks = {purpose.value for purpose in Purpose if purpose != Purpose.DRAFT}
    tasks |= {f"{Purpose.DRAFT}_{kind}" for kind in get_args(DraftKind)}
    if rules.needs.keys() != tasks or rules.labels.keys() != set(Label):
        raise ValueError("data_routing.yaml must name every purpose and every label once, and nothing else")
    return rules


RULES = load_rules()


def prepare(data: BaseModel, destination: Destination) -> str:
    """The JSON a model may see. Raises PriceInText when the user typed the bid price."""
    require_declared(type(data))
    if destination == Destination.LOCAL:
        return data.model_dump_json(by_alias=True)
    packet = _Packet(data)
    # Masked as one text, because a label in one field often names the number in the next one.
    plain = packet.clean(data).model_dump_json(by_alias=True)
    hidden = mask(plain)
    packet.done["masked"] = hidden.count(MASK) - plain.count(MASK)
    LOG.info("Data sent: purpose=%s destination=%s %s", packet.task, destination,
             " ".join(f"{name}={count}" for name, count in sorted(packet.done.items())))
    return hidden


def outbound_text(value: str) -> str:
    """For a plain text without a type, such as one that is turned into a vector."""
    return mask(_cut(value, find_bid_prices(value)))


class _Packet:
    """One thing to send. done counts what was changed, and never holds the data itself."""

    def __init__(self, data: BaseModel) -> None:
        self._data = data
        purpose = type(data).sent_for
        self.task = f"{purpose}_{data.kind}" if purpose == Purpose.DRAFT else str(purpose)
        self._needs = RULES.needs[self.task]
        self._public: list[str] | None = None
        self.done: Counter[str] = Counter()

    def clean(self, value: Any, given: Label | None = None, own: Label | None = None) -> Any:
        """given is the label of a field around the value, own the label of the type that holds it."""
        if isinstance(value, BaseModel):
            fields = {name: self.clean(getattr(value, name), *labels) for name, labels in _labels(value, given)}
            cleaned = value.model_copy(update=fields)
            return self._clean_capability(value, cleaned) if isinstance(value, Capability) else cleaned
        if isinstance(value, (list, tuple)):
            return [self.clean(item, given, own) for item in value if self._is_needed(item)]
        if isinstance(value, dict):
            return {key: self.clean(item, given, own) for key, item in value.items()}
        label = given or own
        return self._clean_value(value, RULES.labels[label]) if label and value is not None else value

    def _clean_value(self, value: Any, action: Action) -> Any:
        if action == Action.DROP:
            self.done["dropped"] += 1
            return None
        return self._without_price(value, action) if isinstance(value, str) else value

    def _is_needed(self, item: Any) -> bool:
        if not isinstance(item, Capability) or item.kind in self._needs:
            return True
        self.done["not_needed"] += 1
        return False

    def _clean_capability(self, original: Capability, cleaned: Capability) -> Capability:
        """The name says what the amount and the detail are, so they are read together with it."""
        lead = f"{unicodedata.normalize('NFC', original.name)}: "
        detail = self._hide(lead + cleaned.detail, start=len(lead))[len(lead):]
        if original.amount is None:
            return cleaned.model_copy(update={"detail": detail})
        secret = original.kind in RULES.secret_amounts or self._is_price(original)
        self.done["dropped"] += bool(secret)
        return cleaned.model_copy(update={"detail": detail, "amount": None if secret else original.amount})

    def _is_price(self, item: Capability) -> bool:
        """True when the name or the detail says that the amount is the bid price."""
        leads = (unicodedata.normalize("NFC", f"{words}: ") for words in (item.name, item.detail))
        return any(price.start >= len(lead) for lead in leads for price in self._prices(f"{lead}{item.amount}"))

    def _without_price(self, value: str, action: Action) -> str:
        if action == Action.BLOCK_PRICE and self._prices(value):
            raise PriceInText(text("PRICE_IN_TEXT"))
        return self._hide(value) if action == Action.HIDE_PRICE else value

    def _hide(self, value: str, start: int = 0) -> str:
        """Cuts out the prices from start on. What comes before only helps to recognize them."""
        prices = [price for price in self._prices(value) if price.start >= start]
        self.done["price"] += len(prices)
        return _cut(value, prices)

    def _prices(self, value: str) -> list[BidPrice]:
        """Amounts that the tender documents in the same packet show are not secret. Read only when one is found."""
        if not find_bid_prices(value):
            return []
        if self._public is None:
            self._public = list(_public_texts(self._data))
        return find_bid_prices(value, self._public)


def _cut(value: str, prices: list[BidPrice]) -> str:
    value = unicodedata.normalize("NFC", value) if prices else value
    for price in reversed(prices):
        value = value[:price.start] + MASK + value[price.end:]
    return value


def _labels(model: BaseModel, given: Label | None) -> Iterator[tuple[str, tuple[Label | None, Label | None]]]:
    for name in type(model).model_fields:
        yield name, (given or field_label(type(model), name), type(model).data_label)


def _public_texts(value: Any, given: Label | None = None, own: Label | None = None) -> Iterator[str]:
    if isinstance(value, BaseModel):
        for name, labels in _labels(value, given):
            yield from _public_texts(getattr(value, name), *labels)
    elif isinstance(value, (list, tuple)):
        for item in value:
            yield from _public_texts(item, given, own)
    elif isinstance(value, str) and (given or own) == Label.PUBLIC:
        yield value
