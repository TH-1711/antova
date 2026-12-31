"""Numbers in Vietnamese text: money, dates, percentages, durations and counts, compared by value."""

import re
import unicodedata
from collections.abc import Iterable
from dataclasses import dataclass
from decimal import Decimal

from app.core.words import words

FLAGS = re.IGNORECASE | re.MULTILINE
# What a number measures, and its value in one common unit, so that 2 years equals 24 months.
Key = tuple[str, str]
SCALES = {"WORDS_THOUSAND": 10**3, "WORDS_MILLION": 10**6, "WORDS_BILLION": 10**9}
UNITS = {
    "WORDS_PERCENT": ("percent", 1), "WORDS_HOUR": ("hour", 1), "WORDS_DAY": ("day", 1), "WORDS_WEEK": ("day", 7),
    "WORDS_MONTH": ("month", 1), "WORDS_YEAR": ("month", 12),
}
_SCALE = "|".join(words(code) for code in SCALES)
_UNIT = "|".join(words(code) for code in UNITS)
_VALUE = (
    r"(?:\d{1,3}(?:\.\d{3})+(?:,\d+)?|\d{1,3}(?:,\d{3}){2,}(?:\.\d+)?|\d{1,3}(?: \d{3}){2,}|\d+(?:[.,]\d+)?)(?!\d)"
)
_SPOKEN = r"(?:\s*\([^()\d]*\))?"  # 150 (one hundred and fifty) days
_AMOUNT = rf"{_VALUE}{_SPOKEN}(?:\s*(?:{_SCALE})(?!\w))*"
_NUMBER = re.compile(
    rf"(?<!\w)(?P<amount>{_AMOUNT}(?:\s+{_VALUE}\s*(?:{_SCALE})(?!\w))*){_SPOKEN}(?:\s*(?P<unit>{_UNIT})(?!\w))?", FLAGS,
)
_PART = re.compile(rf"(?P<value>{_VALUE}){_SPOKEN}(?P<scales>(?:\s*(?:{_SCALE})(?!\w))*)", FLAGS)

_DAY, _MONTH, _YEAR = words("WORDS_DAY"), words("WORDS_MONTH"), words("WORDS_YEAR")
_Y, _M, _D = r"(?P<y>(?:19|20)\d\d)", r"(?P<m>0?[1-9]|1[0-2])", r"(?P<d>0?[1-9]|[12]\d|3[01])"
_DATES = [re.compile(rf"(?<![\w/.]){pattern}(?![\w/]|\.\d)", FLAGS) for pattern in (
    rf"{_DAY}\s+{_D}\s+{_MONTH}\s+{_M}\s+{_YEAR}\s+{_Y}",
    rf"{_D}([/.-]){_M}\2{_Y}",
    rf"{_Y}-{_M}-{_D}",
    rf"{_MONTH}\s+{_M}(?:\s+{_YEAR}\s+|\s*[/-]\s*){_Y}",
    rf"{_M}/{_Y}",
    rf"{_DAY}\s+{_D}\s+{_MONTH}\s+{_M}",
    rf"{_D}/{_M}",
)]
# "một trăm hai mươi (120) ngày": the brackets would separate the number from its unit.
_BRACKETS = re.compile(r"\((\d[\d.,]*)\)")
_CODE = re.compile(r"(?<!\w)[^\W\d_]+\w*\d\w*")
_DOCUMENT = re.compile(r"(?<![\w/.])\d+(?:/\d{4})?/[A-Z\u0110][\w-]+")  # the number of a contract or a letter

# "muc 5 trieu" is an amount, "muc 5" is a section: a reference is never followed by a unit.
_NOT_AMOUNT = rf"(?![\d%]|[.,]\d|\s*(?:{_SCALE}|{_UNIT})(?!\w))"
_SECTION = rf"\d{{1,3}}(?:\.\d{{1,2}})*[a-z]?{_NOT_AMOUNT}"
_IGNORED = [re.compile(pattern, FLAGS) for pattern in (
    rf"\[\s*{words('WORDS_GAP')}[^\]]*\]",
    rf"^[ \t]*[-*#]*[ \t]*(?:\(?\d{{1,2}}(?:\.\d{{1,2}})*[.)/](?=\s)|\d{{1,2}}(?:\.\d{{1,2}})+(?=\s){_NOT_AMOUNT})",
    r"(?<=[;:,.])\s*\(\d{1,2}\)",
    rf"\b{words('WORDS_LAW')}\b[^.,;\n\d]{{0,40}}?(?:{words('WORDS_REFERENCE_NUMBER')}\s+\d+(?:/\d{{4}})?|\d+/\d{{4}}"
    rf"|(?:19|20)\d\d)(?:/[\w-]+)?{_NOT_AMOUNT}",
    rf"\b{words('WORDS_REFERENCE')}\s+(?:{words('WORDS_REFERENCE_NUMBER')}\s+)?{_SECTION}"
    rf"(?:\s*(?:,|-|–|{words('WORDS_AND')})\s*{_SECTION})*",
    r"(?<![\w.,])\d(?-i:[A-Z]{1,2})(?!\w)",  # 5G, 2FA
)]


@dataclass(frozen=True)
class Number:
    """bare is the count without its unit, for tables where the unit is in another cell."""

    text: str
    key: Key
    bare: Key | None = None
    alone: bool = False


def without_source(text: str, sources: Iterable[str]) -> list[str]:
    """Numbers of the text, as written, that no source contains with the same value and unit."""
    known: set[Key] = set()
    for source in sources:
        for number in find_numbers(source):
            known |= _meanings(number)
    for pattern in _IGNORED:
        text = pattern.sub(lambda match: " " * len(match[0]), unicodedata.normalize("NFC", text))
    wrong = (n.text for n in find_numbers(text) if n.key not in known and n.bare not in known)
    return list(dict.fromkeys(wrong))


def number_in_quote(value: float | None, quote: str) -> Number | None:
    """The number as written in the quote. Its unit and scale come from the quote, never from the model."""
    if value is None:
        return None
    wanted = plain(Decimal(str(value)))
    numbers = find_numbers(_BRACKETS.sub(r"\1", quote))
    matches = [number for number in numbers if wanted in _ways_to_say(number)]
    # "100 days" beats a lone 100 elsewhere in the same quote.
    return max(matches, key=lambda number: number.bare is not None, default=None)


def _ways_to_say(number: Number) -> set[str]:
    """A model reading "115 triệu" may answer 115.000.000 or 115."""
    first = find_numbers(number.text.split()[0])
    return {number.key[1], *([number.bare[1]] if number.bare else []), *(part.key[1] for part in first)}


def find_numbers(text: str) -> list[Number]:
    text = unicodedata.normalize("NFC", text)
    found = []
    for pattern in (_DOCUMENT, *_DATES):
        for match in pattern.finditer(text):
            words_found = " ".join(match[0].split())
            is_date = pattern is not _DOCUMENT
            key = ("date", _date(match.groupdict())) if is_date else ("code", words_found.casefold())
            found.append(Number(words_found, key))
            text = text[:match.start()] + " " * len(match[0]) + text[match.end():]
    for match in _CODE.finditer(text):
        # Short codes such as A4 or QH15 say nothing about the bidder.
        if len(re.sub(r"\D", "", match[0])) >= 4:
            found.append(Number(match[0], ("code", match[0].casefold())))
    return found + _plain_numbers(text)


def _plain_numbers(text: str) -> list[Number]:
    """Read from the right, so that the 5 in "5 - 7 years" can take the unit of the 7."""
    found: list[Number] = []
    matches = list(_NUMBER.finditer(text))
    unit, right = None, None
    for match in reversed(matches):
        linked = right and re.fullmatch(rf"\s*{words('WORDS_RANGE')}\s*", text[match.end():right.start()], FLAGS)
        same_kind = linked and len(match[0]) <= 3
        unit = match["unit"] or (unit if same_kind else None)
        value = _amount(match["amount"])
        kind, factor = _unit(unit)
        after = text[match.end():].lstrip(" ")[:1]
        found.append(Number(
            text=" ".join(match[0].split()), key=(kind, plain(value * factor)),
            bare=("alone", plain(value)) if unit else None, alone=not unit and not after.isalpha(),
        ))
        right = match
    return found[::-1]


def _meanings(number: Number) -> set[Key]:
    """Everything a number in a source can prove. A full date also proves its month and its year."""
    meanings = {number.key}
    kind, value = number.key
    if number.alone:
        meanings.add(("alone", value))
    if kind == "date":
        year, month, day = value.split("-")
        meanings |= {("date", f"{year}-{month}-"), ("date", f"-{month}-{day}"), ("", year)}
    return meanings


def _amount(text: str) -> Decimal:
    total = Decimal(0)
    for part in _PART.finditer(text):
        value = _decimal(part["value"])
        for code, scale in SCALES.items():
            value *= scale ** len(re.findall(rf"(?<!\w){words(code)}(?!\w)", part["scales"], FLAGS))
        total += value
    return total


def _decimal(text: str) -> Decimal:
    """1.900.000 and 1,900,000 are grouped, 1,9 and 1.9 are fractions."""
    text = text.replace(" ", "")
    if re.fullmatch(r"\d{1,3}(?:\.\d{3})+(?:,\d+)?", text):
        return Decimal(text.replace(".", "").replace(",", "."))
    if text.count(",") > 1:
        return Decimal(text.replace(",", ""))
    return Decimal(text.replace(",", "."))


def _unit(text: str | None) -> tuple[str, int]:
    matches = (unit for code, unit in UNITS.items() if text and re.fullmatch(words(code), text, FLAGS))
    return next(matches, ("", 1))


def plain(value: Decimal) -> str:
    """Without exponent or trailing zeros, so equal amounts give equal text."""
    return f"{value.normalize():f}"


def _date(parts: dict[str, str | None]) -> str:
    year, month, day = (parts.get(name) for name in ("y", "m", "d"))
    return f"{year or ''}-{int(month or 0):02}-{f'{int(day):02}' if day else ''}"
