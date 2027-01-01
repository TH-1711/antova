from typing import Literal

from pydantic import Field

from app.shared import ApiModel, Page

# Enough to show a person what moved. A tender rewritten from end to end is read again anyway.
MAX_LISTED = 100


class DiffRequest(ApiModel):
    before: list[Page] = Field(min_length=1)
    after: list[Page] = Field(min_length=1)
    # The quotes of the requirements already extracted from the old pages.
    quotes: list[str] = []


class Change(ApiModel):
    label: str
    page: int
    status: Literal["ADDED", "CHANGED", "REMOVED"]


class DiffResult(ApiModel):
    changes: list[Change] = Field(max_length=MAX_LISTED)
    # The new and changed text, by the page it is on now. Empty when parts were only removed.
    changed_pages: list[Page]
    # One for each quote: its page in the new tender when its text did not change, else null.
    # 0 when neither version holds the quote: it stays on the page it already has.
    kept_pages: list[int | None]
