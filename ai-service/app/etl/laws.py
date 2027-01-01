"""Finds where a tender names a legal document, by its wording. Nothing here says what the law means."""

import re
from dataclasses import dataclass

_KINDS = "Nghị định|Thông tư|Luật"
_KIND_NAMES = {kind.casefold(): kind for kind in _KINDS.split("|")}
# The shape of the number each kind carries. A number of another shape belongs to some other document.
_CODE_SHAPES = {
    "Nghị định": re.compile(r"\d+/\d{4}/NĐ-CP"),
    "Thông tư": re.compile(r"\d+/\d{4}/TT(?:LT)?(?:-[A-ZĐ0-9]+)+"),
    "Luật": re.compile(r"\d+/\d{4}/QH\d+"),
}
_OTHER_DOCUMENTS = "Quyết định|Hợp đồng|Công văn|Văn bản|Tờ trình|Biên bản|Nghị quyết|Chỉ thị|Thông báo"
# "khoản 1 Điều 18 của Nghị định số 24/2024/NĐ-CP": the article is optional, the number of the document is not.
_ARTICLE = r"(?P<article>(?:khoản \d+ )?Điều \d+)(?: của)? "
# The name between the kind and the number must not run into the next sentence or the next document: in "Luật
# Đấu thầu và Nghị định số 24/2024/NĐ-CP" the number belongs to the decree.
_NAME = rf"(?:(?!\b(?:{_KINDS}|{_OTHER_DOCUMENTS})\b)[^\d\n.;]){{0,40}}?"
_YEAR = r"(?:19|20)\d\d"
# The PDF reader may leave a space after a hyphen inside a number.
_CODE = r"\d+/\d{4}/[A-ZĐ0-9]+(?:- ?[A-ZĐ0-9]+)*(?!\w)"
_NUMBERED = re.compile(
    rf"(?:{_ARTICLE})?(?P<kind>{_KINDS})(?:{_NAME})?(?: (?:năm )?{_YEAR})?(?: số)? (?P<code>{_CODE})", re.IGNORECASE,
)
# The one law nearly every tender names without a number. A year or a date names an older law, which is another
# document. "pháp luật đấu thầu" is bidding legislation as a whole, not this law.
_BIDDING_LAW = re.compile(
    rf"(?:{_ARTICLE})?(?<!pháp\s)(?<!kỷ\s)Luật Đấu thầu"
    rf"(?P<year>(?:\s+năm)?\s+{_YEAR}\b|\s+ngày\s+\d{{1,2}}(?:/\d{{1,2}}/|\s+tháng\s+\d{{1,2}}\s+năm\s+){_YEAR}\b)?+"
    r"(?!(?:\s+số)?\s+\d+/)",
    re.IGNORECASE,
)
# Fonts and OCR give the capital eth for the Vietnamese D with stroke. One character for one, so spans still fit.
_LOOKALIKES = str.maketrans("\u00d0\u00f0", "\u0110\u0111")


@dataclass(frozen=True)
class LawCitation:
    """code names the document: its number, or its name when the tender gives no number."""

    code: str
    document: str
    article: str
    quote: str


def find_law_citations(text: str) -> list[LawCitation]:
    """Each document once for each article it is named with, in reading order."""
    readable = text.translate(_LOOKALIKES)
    found: dict[tuple[str, str], LawCitation] = {}
    for citation in (*_numbered(text, readable), *_bidding_law(text, readable)):
        found.setdefault((citation.code, citation.article), citation)
    return list(found.values())


def _numbered(text: str, readable: str) -> list[LawCitation]:
    citations = []
    for match in _NUMBERED.finditer(readable):
        kind = _KIND_NAMES[match["kind"].casefold()]
        code = match["code"].replace(" ", "").upper()
        if _CODE_SHAPES[kind].fullmatch(code):
            quote = text[match.start():match.end()]
            citations.append(LawCitation(code, f"{kind} số {code}", match["article"] or "", quote))
    return citations


def _bidding_law(text: str, readable: str) -> list[LawCitation]:
    citations = []
    for match in _BIDDING_LAW.finditer(readable):
        name = f"Luật Đấu thầu năm {match['year'][-4:]}" if match["year"] else "Luật Đấu thầu"
        citations.append(LawCitation(name, name, match["article"] or "", text[match.start():match.end()]))
    return citations
