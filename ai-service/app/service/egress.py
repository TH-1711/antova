"""The one gate for data on its way to a model. Four layers of data:

- public (tender documents, tender, laws): may go to any model that is switched on
- company (capabilities, old lost bids, drafts, questions): VNPT, and a foreign model only when switched on
- personal (id card, phone, email, tax code, bank account): masked
- bid secret (the price the company plans to bid): cut out, never sent

A foreign model is off by default, so the first two layers are both kept from it until someone switches it on.
"""

# TODO(DEP-13): phân quyền theo dòng và khóa mã hóa riêng cho mỗi khách hàng chưa làm.

import json
import unicodedata
from collections.abc import Iterator

from pydantic import BaseModel

from app.llm.masking import MASK, mask
from app.service.bid_price import find_bid_prices, mentions_bid_price

# Fields that hold what the tender documents say. Company files also travel as "pages", and
# app/service/company_reading.py cuts the price out of them before they get here.
PUBLIC_FIELDS = frozenset({"tender", "requirements", "requirement", "pages", "section"})


def outbound(data: BaseModel) -> str:
    """The JSON a model may read."""
    payload = data.model_dump(mode="json", by_alias=True)
    public = [text for _, value in _public_parts(payload) for text in _strings(value)]
    cleaned = _without_prices(payload, public)
    if cleaned == payload:
        return mask(data.model_dump_json(by_alias=True))
    return mask(json.dumps(cleaned, ensure_ascii=False, separators=(",", ":")))


def outbound_text(text: str) -> str:
    """For a plain text, such as one that is turned into a vector."""
    return mask(_cut(text, []))


def _public_parts(node: object) -> Iterator[tuple[str, object]]:
    if isinstance(node, dict):
        for key, value in node.items():
            if key in PUBLIC_FIELDS:
                yield key, value
            else:
                yield from _public_parts(value)
    elif isinstance(node, list):
        for value in node:
            yield from _public_parts(value)


def _strings(node: object) -> Iterator[str]:
    if isinstance(node, str):
        yield node
    elif isinstance(node, dict | list):
        for value in node.values() if isinstance(node, dict) else node:
            yield from _strings(value)


def _without_prices(node: object, public: list[str]) -> object:
    if isinstance(node, str):
        return _cut(node, public)
    if isinstance(node, list):
        return [_without_prices(value, public) for value in node]
    if not isinstance(node, dict):
        return node
    cleaned = {k: v if k in PUBLIC_FIELDS else _without_prices(v, public) for k, v in node.items()}
    # A capability named after the bid price keeps its amount in a field of its own.
    if cleaned.get("amount") is not None and any(mentions_bid_price(s) for s in _strings(node)):
        cleaned["amount"] = None
    return cleaned


def _cut(text: str, public: list[str]) -> str:
    prices = find_bid_prices(text, public)
    if not prices:
        return text
    text = unicodedata.normalize("NFC", text)
    for price in reversed(prices):
        text = text[:price.start] + MASK + text[price.end:]
    return text
