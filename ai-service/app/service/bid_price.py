"""Finds the price the company plans to bid. It must never reach a model or a draft."""

import re
import unicodedata
from collections.abc import Iterable
from dataclasses import dataclass, replace

from app.core.words import fold, words
from app.service.numbers import find_numbers

_PRICE = rf"\b{words('WORDS_BID_PRICE')}\b"
_VALUE = r"(?<![\w.,])\d+(?:[.,]\d+)*"
_CURRENCY = rf"(?:\s*{words('WORDS_CURRENCY')}\b)"
_SPOKEN = rf"\b(?:{words('WORDS_SPOKEN_DIGIT')}\s+){{1,20}}{words('WORDS_SPOKEN_SCALE')}\b"
_AMOUNT = rf"(?:{_VALUE}{_CURRENCY}+|(?<![\w.,])\d{{1,3}}(?:[., ]\d{{3}}){{2,}}(?!\d)|(?<![\w.,])\d{{7,}}|{_SPOKEN})"
_SHARE = rf"{_VALUE}\s*%\s*(?:\w+\s+)?{words('WORDS_PACKAGE_PRICE')}"
# Stops at another kind of amount, at the end of a sentence, and after one line break or blank lines.
_STOP = rf"(?!\b{words('WORDS_OTHER_AMOUNT')}\b|\.\s)"
_GAP = rf"(?:{_STOP}[^\n;]){{0,120}}?(?:\n\s*(?:{_STOP}[^\n;]){{0,40}}?)?"
_AFTER = re.compile(rf"(?P<lead>{_PRICE}{_GAP})(?P<amount>{_AMOUNT}|{_SHARE})")
_DISCOUNT = re.compile(rf"(?P<lead>\b{words('WORDS_DISCOUNT')}\b{_GAP})(?P<amount>{_VALUE}\s*%)")
_BEFORE = re.compile(rf"(?P<amount>{_AMOUNT})\s*(?:\(|{words('WORDS_IS')}\s)\s*(?P<lead>{_PRICE})")
# "Bid security: 1,5% of the bid price, or 27.000.000" gives the security, not the price.
_SECURITY = re.compile(rf"{words('WORDS_BID_SECURITY')}[^\n;]*%\s*(?:\w+\s+){{0,2}}$")


@dataclass(frozen=True)
class BidPrice:
    """lead is the text next to the amount, without any digit, so it is safe to show and to log."""

    start: int
    end: int
    lead: str


def mentions_bid_price(text: str) -> bool:
    """For questions: asking for the price is already wrong, with or without an amount."""
    return re.search(_PRICE, fold(unicodedata.normalize("NFC", text))) is not None


def find_bid_prices(text: str, public: Iterable[str] = ()) -> list[BidPrice]:
    """Spans fit the NFC text. Amounts that public texts already contain are not secret."""
    text = unicodedata.normalize("NFC", text)
    plain = fold(text)
    known = {number.key for source in public for number in find_numbers(source)}
    found: dict[tuple[int, int], BidPrice] = {}
    for pattern in (_AFTER, _DISCOUNT, _BEFORE):
        for match in pattern.finditer(plain):
            start, end = match.span("amount")
            values = {number.key for number in find_numbers(text[start:end])}
            if (values and values <= known) or _SECURITY.search(plain[:match.start("lead")][-120:]):
                continue
            lead = re.sub(r"\d[\d.,]*", "…", text[slice(*match.span("lead"))])
            found.setdefault((start, end), BidPrice(start, end, " ".join(lead.split())))
    return _without_overlap(found.values())


def _without_overlap(prices: Iterable[BidPrice]) -> list[BidPrice]:
    """Two patterns may find parts of the same amount. Joined, so a caller can cut every span out of the text."""
    joined: list[BidPrice] = []
    for price in sorted(prices, key=lambda price: (price.start, -price.end)):
        if joined and price.start < joined[-1].end:
            joined[-1] = replace(joined[-1], end=max(joined[-1].end, price.end))
        else:
            joined.append(price)
    return joined
