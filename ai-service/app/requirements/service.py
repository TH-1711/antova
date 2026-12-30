from app.errors import MissingDocument, ModelError
from app.etl.grounding import require_grounded
from app.llm.client import Llm
from app.requirements import mock
from app.requirements.long_document import extract_long
from app.requirements.scan import scan_reason, split_scanned
from app.requirements.schemas import (
    ExtractedRequirement,
    ExtractionOutput,
    ExtractionRequest,
    ExtractionResult,
    Requirement,
    Unproven,
)
from app.shared import Citation

# Dài hơn mức này thì đọc theo từng phần, vì một lượt gọi vừa chậm vừa dễ sót.
MAX_SINGLE_CALL = 12_000

INSTRUCTIONS = (
    "Trích mọi yêu cầu mà nhà thầu phải đáp ứng trong các trang HSMT (pages): tư cách hợp lệ, năng lực, "
    "kinh nghiệm, nhân sự, tài chính, kỹ thuật, bảo lãnh, thời hạn. Mỗi yêu cầu gồm tên ngắn (name), "
    "điều kiện đo được (condition), số trang (page), câu trích nguyên văn dưới 500 ký tự (quote) và "
    "hậu quả khi không đạt (severity), chọn một trong: Gây loại, Trừ điểm, Cần làm rõ."
)


def extract(request: ExtractionRequest, llm: Llm | None) -> ExtractionResult:
    if llm is None:
        return ExtractionResult(mode="MOCK", requirements=_as_result(mock.requirements(request.tender_code)))
    if not request.pages:
        raise MissingDocument("Chưa có nội dung HSMT. Nạp HSMT cho gói thầu rồi trích lại.")
    if sum(len(page.text) for page in request.pages) > MAX_SINGLE_CALL:
        return extract_long(request.pages, llm)
    output = llm.ask(INSTRUCTIONS, request, ExtractionOutput)
    if not output.requirements:
        raise ModelError("AI không tìm thấy yêu cầu nào trong HSMT đã nạp. Kiểm tra lại nội dung.")
    require_grounded([Citation(page=r.page, quote=r.quote) for r in output.requirements], request.pages)
    from_text, from_scan = split_scanned(output.requirements, request.pages, lambda item: item.page)
    result = ExtractionResult(mode="API", requirements=_as_result(from_text))
    if from_scan:
        # Set only when needed, so documents without scans keep the old response.
        result.needs_review = [Unproven(name=item.name, page=item.page, quote=item.quote, reason=scan_reason(item.page))
                               for item in from_scan]
    return result


def _as_result(requirements: list[Requirement]) -> list[ExtractedRequirement]:
    return [ExtractedRequirement(**requirement.model_dump()) for requirement in requirements]
