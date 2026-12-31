"""Finds where a tender names a legal document, by its wording. Nothing here says what the law means."""

import re
from dataclasses import dataclass

_KINDS = "Nghị định|Thông tư|Luật"
# "khoản 1 Điều 18 của Nghị định số 24/2024/NĐ-CP": the article is optional, the number of the document is not.
_ARTICLE = r"(?P<article>(?:khoản \d+ )?Điều \d+)(?: của)? "
# The name between the kind and the number must not run into the next document: in "Luật Đấu thầu và
# Nghị định số 24/2024/NĐ-CP" the number belongs to the decree. A decision that approves a tender is not listed.
_NAME = rf"(?:(?! (?:{_KINDS})\b)[^\d\n]){{0,40}}?"
_NUMBERED = re.compile(rf"(?:{_ARTICLE})?(?P<kind>{_KINDS})(?:{_NAME})?(?: số)? (?P<code>\d+/\d{{4}}/[A-ZĐ0-9-]+)")
# The one law nearly every tender names without a number. A year names an older law, which is another document.
_BIDDING_LAW = re.compile(rf"(?:{_ARTICLE})?(?P<name>Luật Đấu thầu(?: năm \d{{4}})?)(?!(?: số)? \d+/)")


@dataclass(frozen=True)
class LawCitation:
    """code names the document: its number, or its name when the tender gives no number."""

    code: str
    document: str
    article: str
    quote: str


def find_law_citations(text: str) -> list[LawCitation]:
    """Each document once for each article it is named with, in reading order."""
    found: dict[tuple[str, str], LawCitation] = {}
    for match in _NUMBERED.finditer(text):
        article = match["article"] or ""
        document = f"{match['kind']} số {match['code']}"
        found.setdefault((match["code"], article), LawCitation(match["code"], document, article, match[0]))
    for match in _BIDDING_LAW.finditer(text):
        article = match["article"] or ""
        found.setdefault((match["name"], article), LawCitation(match["name"], match["name"], article, match[0]))
    return list(found.values())
