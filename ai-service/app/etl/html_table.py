"""Turns one HTML table into rows of cells. A merged cell keeps its text once and leaves the other places empty."""

from html.parser import HTMLParser

LAYOUT = {"html", "body", "table", "thead", "tbody", "tfoot", "tr", "td", "th", "br", "p", "b", "i", "u", "sup", "sub"}


def table_rows(html: str) -> list[list[str]]:
    parser = _TableParser()
    parser.feed(html)
    parser.close()
    width = max((len(row) for row in parser.rows), default=0)
    return [row + [""] * (width - len(row)) for row in parser.rows]


class _TableParser(HTMLParser):
    """A plain "< 201" in a cell arrives unescaped. HTMLParser keeps it as text, stripping tags with a regex does not."""

    def __init__(self) -> None:
        super().__init__()
        self.rows: list[list[str]] = []
        # Column number to how many more rows a cell from above still covers.
        self._covered: dict[int, int] = {}
        self._in_cell = False

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if tag == "tr":
            # A cell left open by the row before must not take the words of this one.
            self._in_cell = False
            self.rows.append([])
        elif tag in ("td", "th") and self.rows:
            self._open_cell(dict(attrs))
        elif tag == "br":
            self.handle_data("\n")
        elif tag not in LAYOUT:
            # Words such as "<Tên nhà thầu>" look like a tag but belong to the document.
            self.handle_data(self.get_starttag_text() or "")

    def handle_endtag(self, tag: str) -> None:
        if tag in ("td", "th"):
            self._in_cell = False
        elif tag == "tr" and self.rows:
            self._skip_covered()

    def handle_data(self, data: str) -> None:
        if self._in_cell:
            self.rows[-1][self._column] += data

    def _open_cell(self, attrs: dict[str, str | None]) -> None:
        self._skip_covered()
        row, across, down = self.rows[-1], _span(attrs.get("colspan")), _span(attrs.get("rowspan"))
        self._column, self._in_cell = len(row), True
        row += [""] * across
        if down > 1:
            self._covered |= dict.fromkeys(range(self._column, self._column + across), down - 1)

    def _skip_covered(self) -> None:
        row = self.rows[-1]
        while self._covered.get(len(row), 0):
            self._covered[len(row)] -= 1
            row.append("")


def _span(value: str | None) -> int:
    return min(int(value), 100) if value and value.isdecimal() and int(value) else 1
