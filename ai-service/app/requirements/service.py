from app.errors import MissingDocument, ModelError
from app.etl.grounding import require_grounded
from app.llm.client import Llm
from app.requirements import mock
from app.requirements.schemas import ExtractionOutput, ExtractionRequest, ExtractionResult
from app.shared import Citation

INSTRUCTIONS = (
    "Trích mọi yêu cầu mà nhà thầu phải đáp ứng trong các trang HSMT (pages): tư cách hợp lệ, năng lực, "
    "kinh nghiệm, nhân sự, tài chính, kỹ thuật, bảo lãnh, thời hạn. Mỗi yêu cầu gồm tên ngắn (name), "
    "điều kiện đo được (condition), số trang (page), câu trích nguyên văn dưới 500 ký tự (quote) và "
    "hậu quả khi không đạt (severity), chọn một trong: Gây loại, Trừ điểm, Cần làm rõ. "
    "Gắn thêm loại yêu cầu (field) khi yêu cầu nói đúng một trong các việc sau: "
    "bid_security.amount là giá trị bảo đảm dự thầu; "
    "bid_security.days là số ngày hiệu lực của bảo đảm dự thầu; "
    "bid.validity_days là số ngày hiệu lực của hồ sơ dự thầu; "
    "bid.alternative_proposal là được hay không được nộp phương án kỹ thuật thay thế; "
    "doc.business_registration là giấy đăng ký doanh nghiệp hoặc quyết định thành lập; "
    "doc.delivery_schedule là bảng tiến độ cung cấp; "
    "doc.tech_statement là bảng tuyên bố đáp ứng kỹ thuật; "
    "doc.technical_evidence là tài liệu chứng minh đáp ứng kỹ thuật; "
    "company.revenue là doanh thu chung của nhà thầu, không phải doanh thu một lĩnh vực, lợi nhuận hay vốn; "
    "company.similar_contract_amount là giá trị của hợp đồng tương tự, không phải số lượng hợp đồng. "
    "Không khớp hẳn loại nào hoặc không chắc thì để field là null."
)


def extract(request: ExtractionRequest, llm: Llm | None) -> ExtractionResult:
    if llm is None:
        return ExtractionResult(mode="MOCK", requirements=mock.requirements(request.tender_code))
    if not request.pages:
        raise MissingDocument("Chưa có nội dung HSMT. Nạp HSMT cho gói thầu rồi trích lại.")
    output = llm.ask(INSTRUCTIONS, request, ExtractionOutput)
    if not output.requirements:
        raise ModelError("AI không tìm thấy yêu cầu nào trong HSMT đã nạp. Kiểm tra lại nội dung.")
    require_grounded([Citation(page=r.page, quote=r.quote) for r in output.requirements], request.pages)
    return ExtractionResult(mode="API", requirements=output.requirements)
