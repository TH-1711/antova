from uuid import UUID

from pydantic import Field

from app.shared import ApiModel, Page

# A tender whose instructions were never loaded has hundreds of these. The count says so, the list stays readable.
MAX_LISTED = 50


class IndexRequest(ApiModel):
    """company_id comes from the token on the backend side. This service never reads it from a user."""

    company_id: UUID
    tender_id: UUID
    pages: list[Page] = Field(min_length=1)


class OpenLink(ApiModel):
    """A reference to a part of the tender that is not among the pages, with the words that state it."""

    page: int
    quote: str


class IndexResult(ApiModel):
    clauses: int
    links: int
    unresolved_links: list[OpenLink] = Field(max_length=MAX_LISTED)
    unresolved_link_count: int
    empty_pages: list[int]
    # How many clauses have a vector when this is written. 0 without an embedding model or when it failed: the
    # index is then searched by words and references. Fewer than clauses with a slow model: the rest are made
    # after this response, and until then those clauses are found by words and references only.
    vectors: int
