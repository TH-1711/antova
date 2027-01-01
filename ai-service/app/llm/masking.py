"""Che email, điện thoại, giấy tờ tùy thân, ngày sinh, mã số thuế và số tài khoản trước khi gửi ra ngoài."""

import re
import unicodedata

from app.core.words import fold, words

MASK = "[đã che]"
# In JSON a line break is written as \n, whose letter would look like part of the number.
_START = r"(?:(?<![\w.,])|(?<=\\[nrt]))"
_EMAIL = r"[\w.+-]+@[\w-]+\.[\w.-]*\w"
_GROUPED = r"\d{1,3}(?:[.,]\d{3})+(?!\d)"  # 1.900.000.000, the way money is written
# Two area codes have three digits, the others four. Free grouping would hide "02.12.2026 100".
_LANDLINE = (
    r"(?:\+84[ .-]?|\(?0)(?:2[48]\)?[ .-]?\d{4}[ .-]?\d{4}"
    r"|2\d\d\)?[ .-]?(?:\d{3}[ .-]?\d{4}|\d[ .-]\d{3}[ .-]\d{3}|\d{4}[ .-]?\d{3}|\d{3}[ .-]\d\d[ .-]\d\d))(?!\d)"
)
_PATTERN = re.compile(
    r"(?P<keep>\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\b)"  # UUID, có đoạn trông như số căn cước
    # The part before @ is bounded here: without a limit a long unbroken line takes minutes to search.
    r"|[\w.+-]{1,64}@[\w-]+\.[\w.-]*\w"
    rf"|{_START}(?:\+84|0)(?:[ .-]?\d){{9}}(?!\d)"  # điện thoại
    rf"|{_START}{_LANDLINE}"
    r"|(?<!\d)0\d{11}(?!\d)"  # căn cước
    r"|(?<![\d.,-])0\d\d(?:[ .-]\d{3}){3}(?![.,-]?\d)"  # căn cước viết cách
)


def _labeled(label: str, digits: str) -> re.Pattern[str]:
    """Numbers that come right after a label, so that money, page numbers and tender codes are never hidden."""
    # A number in JSON, such as "amount":1900000000, is never an account.
    start = r'(?:(?<![\w,])(?<!\d\.)(?<!":)|(?<=\\[nrt]))'
    number = rf"{start}{digits}(?!\w|[.-]\d)(?!\s*(?:%|{words('WORDS_MONEY_AFTER_NUMBER')}\b))"
    near = r"[\s:.(\-]{0,5}"
    far = rf"(?:(?!\b{words('WORDS_NOT_AN_ACCOUNT')}\b)\D){{0,40}}?(?!{_GROUPED})"
    more = rf"(?:\s*(?:[,;/]|va|hoac)\s*(?!{_GROUPED}){number})*"
    return re.compile(rf"\b{words(label)}\b(?:{near}|{far})(?P<numbers>{number}{more})")


_TAX_CODE = r"\d(?:[ .-]?\d){9}(?:-?\d{3})?"
_ACCOUNT = r"\d(?:[ .-]?\d){7,18}(?! \d)"
_ID_CARD = r"\d(?:[ .-]?\d){8}(?:[ .-]?\d{3})?"
_PASSPORT = r"[a-z]\d{7,8}"
_DATE = r"\d{1,2}[/.-]\d{1,2}[/.-]\d{4}"
# The label may be the name of a fact and the date its detail, two fields of the JSON.
_BIRTH = re.compile(
    rf"\b(?:{words('WORDS_BIRTH')})\b(?:[\s:(]{{0,6}}|\",\"\w+\":\")(?:ngay\s+)?"
    rf"(?P<numbers>{_DATE}|\d{{1,2}}\s+thang\s+\d{{1,2}}\s+nam\s+\d{{4}}|(?:19|20)\d\d)(?!\d|[/.,-]\d)"
)
_LABELED = (
    _labeled("WORDS_TAX_CODE", _TAX_CODE), _labeled("WORDS_BANK_ACCOUNT", _ACCOUNT),
    _labeled("WORDS_ID_CARD", _ID_CARD), _labeled("WORDS_PASSPORT", _PASSPORT),
)
_LONG_NUMBER = re.compile(rf"{_PASSPORT}|\d(?:[ .-]?\d){{7,}}")
_ANYTHING = re.compile(r".+", re.DOTALL)
_HIDDEN = rf"(?:{re.escape(MASK)}|{_EMAIL}|{_LANDLINE}|[A-Za-z]\d{{7,8}}|{_DATE}|(?!{_GROUPED})\+?\d(?:[ .-]?\d){{7,18}})"


def mask(text: str) -> str:
    text = unicodedata.normalize("NFC", text)
    for pattern in _LABELED:
        text = _hide_labeled(text, pattern, _LONG_NUMBER)
    text = _hide_labeled(text, _BIRTH, _ANYTHING)
    return _PATTERN.sub(lambda match: match["keep"] or MASK, text)


def find_quote(text: str, needle: str) -> list[tuple[int, int]]:
    """Where the quote appears in unmasked text. A hidden place in the quote matches the private data behind it.

    Masking both sides instead would fail when the quote does not include the label that made us hide the number.
    """
    pattern = re.escape(needle).replace(re.escape(MASK), _HIDDEN)
    return [match.span() for match in re.finditer(pattern, text)] if needle else []


def _hide_labeled(text: str, pattern: re.Pattern[str], part: re.Pattern[str]) -> str:
    """part is what to hide inside the numbers that the pattern found."""
    plain = fold(text)
    spans = [
        number.span() for found in pattern.finditer(plain)
        for number in part.finditer(plain, *found.span("numbers"))
    ]
    for start, end in reversed(spans):
        text = text[:start] + MASK + text[end:]
    return text
