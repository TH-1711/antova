"""Hợp đồng /v1/consultations. Backend đã lọc: tài liệu gửi sang đây là tài liệu người hỏi được nghe."""

from typing import Annotated, ClassVar

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, Mode


class Document(ApiModel):
    id: str
    title: str
    text: str = Field(max_length=40_000)


class ConsultationRequest(ApiModel):
    department: str
    question: str = Field(min_length=1, max_length=1000)
    documents: list[Document] = Field(max_length=60)


class Passage(ApiModel):
    """Một đoạn tài liệu đã chọn cho câu hỏi. number để mô hình dẫn nguồn."""

    data_label: ClassVar[Label | None] = Label.COMPANY

    number: int
    document_id: str = Field(exclude=True)
    title: str
    text: str


class ConsultationPrompt(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.CONSULT

    department: Annotated[str, Label.COMPANY]
    question: Annotated[str, Label.FREE_TEXT]
    passages: list[Passage]


class ModelCitation(ApiModel):
    passage: int
    quote: str = Field(min_length=1, max_length=2000)


class ModelAnswer(ApiModel):
    """found là false khi các đoạn không trả lời được câu hỏi."""

    found: bool
    answer: str = Field(max_length=4000)
    citations: list[ModelCitation]


class ConsultationCitation(ApiModel):
    document_id: str
    quote: str


class ConsultationResult(ApiModel):
    """found false thì answer rỗng, backend tự viết lời báo."""

    mode: Mode
    found: bool
    answer: str
    citations: list[ConsultationCitation]
