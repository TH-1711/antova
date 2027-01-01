from app.errors import MissingDocument
from app.llm.client import Llm
from app.requirements import mock
from app.requirements.long_document import extract_document
from app.requirements.schemas import ExtractedRequirement, ExtractionRequest, ExtractionResult, Requirement


def extract(request: ExtractionRequest, llm: Llm | None) -> ExtractionResult:
    if llm is None:
        return ExtractionResult(mode="MOCK", requirements=_as_result(mock.requirements(request.tender_code)))
    if not request.pages:
        raise MissingDocument("Chưa có nội dung HSMT. Nạp HSMT cho gói thầu rồi trích lại.")
    return extract_document(request.pages, llm, request.partial)


def _as_result(requirements: list[Requirement]) -> list[ExtractedRequirement]:
    return [ExtractedRequirement(**requirement.model_dump()) for requirement in requirements]
