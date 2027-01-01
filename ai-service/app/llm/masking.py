"""Che email, điện thoại, số căn cước, mã số thuế và số tài khoản trước khi gửi ra ngoài."""

import re
import unicodedata

from app.core.words import fold, words

MASK = "[đã che]"
# In JSON a line break is written as \n, whose letter would look like part of the number.
_START = r"(?:(?<![\w.,])|(?<=\\[nrt]))"
_EMAIL = r"[\w.+-]+@[\w-]+\.[\w.-]*\w"
_GROUPED = r"\d{1,3}(?:[.,]\d{3})+(?!\d)"  # 1.900.000.000, the way money is written
_PATTERN = re.compile(
    r"(?P<keep>\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\b)"  # UUID, có đoạn trông như số căn cước
    # The part before @ is bounded here: without a limit a long unbroken line takes minutes to search.
    r"|[\w.+-]{1,64}@[\w-]+\.[\w.-]*\w"
    rf"|{_START}(?:\+84|0)(?:[ .-]?\d){{9}}(?!\d)"  # điện thoại
    r"|(?<!\d)0\d{11}(?!\d)"  # căn cước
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
_LABELED = (_labeled("WORDS_TAX_CODE", _TAX_CODE), _labeled("WORDS_BANK_ACCOUNT", _ACCOUNT))
_LONG_NUMBER = re.compile(r"\d(?:[ .-]?\d){7,}")
_HIDDEN = rf"(?:{re.escape(MASK)}|{_EMAIL}|(?!{_GROUPED})\+?\d(?:[ .-]?\d){{7,18}})"


def mask(text: str) -> str:
    text = unicodedata.normalize("NFC", text)
    for pattern in _LABELED:
        text = _hide_labeled(text, pattern)
    return _PATTERN.sub(lambda match: match["keep"] or MASK, text)


def find_quote(text: str, needle: str) -> list[tuple[int, int]]:
    """Where the quote appears in unmasked text. A hidden place in the quote matches the private data behind it.

    Masking both sides instead would fail when the quote does not include the label that made us hide the number.
    """
    pattern = re.escape(needle).replace(re.escape(MASK), _HIDDEN)
    return [match.span() for match in re.finditer(pattern, text)] if needle else []


def _hide_labeled(text: str, pattern: re.Pattern[str]) -> str:
    plain = fold(text)
    spans = [
        number.span() for found in pattern.finditer(plain)
        for number in _LONG_NUMBER.finditer(plain, *found.span("numbers"))
    ]
    for start, end in reversed(spans):
        text = text[:start] + MASK + text[end:]
    return text
