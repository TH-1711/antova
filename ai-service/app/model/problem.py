"""A problem found in the input or in a draft. The words shown come from app/text."""

from enum import StrEnum

from app.shared import ApiModel, IssueLevel


class ProblemCode(StrEnum):
    EMPTY_DRAFT = "EMPTY_DRAFT"
    QUOTE_NOT_FOUND = "QUOTE_NOT_FOUND"
    NUMBER_WITHOUT_SOURCE = "NUMBER_WITHOUT_SOURCE"
    REQUIREMENT_FORGOTTEN = "REQUIREMENT_FORGOTTEN"
    MISSING_FACT = "MISSING_FACT"
    BID_PRICE_FOUND = "BID_PRICE_FOUND"
    INSTRUCTION_IN_DOCUMENT = "INSTRUCTION_IN_DOCUMENT"
    INPUT_TOO_LONG = "INPUT_TOO_LONG"
    REVIEWER_NOTE = "REVIEWER_NOTE"


class Problem(ApiModel):
    code: ProblemCode
    level: IssueLevel
    page: int | None = None
    detail: str = ""
