from app.errors import MissingDocument, ModelError
from app.etl.grounding import require_grounded
from app.llm.access import require_real_ai
from app.llm.client import Llm
from app.requirements import mock
from app.requirements.schemas import ExtractionOutput, ExtractionRequest, ExtractionResult
from app.shared import Citation

INSTRUCTIONS = (
    "Trích mọi yêu cầu mà nhà thầu phải đáp ứng trong các trang HSMT (pages): tư cách hợp lệ, năng lực, "
    "kinh nghiệm, nhân sự, tài chính, kỹ thuật, bảo lãnh, thời hạn. Mỗi yêu cầu gồm tên ngắn (name), "
    "điều kiện đo được (condition), số trang (page), câu trích nguyên văn dưới 500 ký tự (quote) và "
    "hậu quả khi không đạt (severity), chọn một trong: Gây loại, Trừ điểm, Cần làm rõ."
)


def extract(request: ExtractionRequest, llm: Llm | None) -> ExtractionResult:
    if llm is None:
        return ExtractionResult(mode="MOCK", requirements=mock.requirements(request.tender_code))
    require_real_ai(request)
    if not request.pages:
        raise MissingDocument("Chưa có nội dung HSMT. Nạp HSMT cho gói thầu rồi trích lại.")
    output = llm.ask(INSTRUCTIONS, request, ExtractionOutput)
    if not output.requirements:
        raise ModelError("AI không tìm thấy yêu cầu nào trong HSMT đã nạp. Kiểm tra lại nội dung.")
    require_grounded([Citation(page=r.page, quote=r.quote) for r in output.requirements], request.pages)
    return ExtractionResult(mode="API", requirements=output.requirements)
