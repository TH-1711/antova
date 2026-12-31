from datetime import date
from typing import Literal, Self

from pydantic import Field, model_validator

from app.shared import ApiModel

Kind = Literal["LAW"]


class KnowledgeItem(ApiModel):
    """A legal document as the backend holds it. code is how a tender names it: "24/2024/NĐ-CP", "Luật Đấu thầu".

    Only the days it is in force are kept. What the document requires stays with the people who read it.
    """

    kind: Kind
    code: str = Field(min_length=1, max_length=100)
    title: str = Field(min_length=1, max_length=500)
    valid_from: date
    valid_to: date | None = None

    @model_validator(mode="after")
    def ends_after_it_begins(self) -> Self:
        if self.valid_to is not None and self.valid_to < self.valid_from:
            raise ValueError("validTo must not be before validFrom")
        return self


class KnowledgeItemResult(ApiModel):
    id: str
    kind: Kind
    code: str
