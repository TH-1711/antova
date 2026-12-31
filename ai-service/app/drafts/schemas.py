from typing import Literal

from pydantic import Field

from app.shared import AiRequest, ApiModel, BidContext, Citation, Mode

DraftKind = Literal["COVER_LETTER", "CAPABILITY", "TECHNICAL"]


class DraftRequest(AiRequest):
    kind: DraftKind
    context: BidContext


class DraftOutput(ApiModel):
    """Độ dài khớp với cột của bảng draft bên Spring Boot."""

    content: str = Field(min_length=1, max_length=20_000)
    citations: list[Citation] = Field(min_length=1)


class DraftResult(DraftOutput):
    mode: Mode
