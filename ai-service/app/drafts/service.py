from app.drafts import mock
from app.drafts.schemas import DraftOutput, DraftRequest, DraftResult
from app.etl.grounding import as_pages, require_grounded
from app.llm.access import require_real_ai
from app.llm.client import Llm

SECTIONS = {
    "COVER_LETTER": "đơn dự thầu gửi chủ đầu tư, văn phong trang trọng",
    "CAPABILITY": "phần năng lực và kinh nghiệm, đối chiếu từng yêu cầu với năng lực công ty",
    "TECHNICAL": "đề xuất kỹ thuật: phạm vi, giải pháp, kế hoạch và nhân sự thực hiện",
}
INSTRUCTIONS = (
    "Soạn {section}, dưới 700 từ, dạng chữ thường, xuống dòng giữa các ý, không dùng Markdown. "
    "Chỉ dùng thông tin trong context. Chỗ còn thiếu thì ghi [Cần bổ sung: ...], không tự nghĩ ra số liệu, "
    "tên người hay hợp đồng. citations liệt kê các yêu cầu đã dùng, chép đúng page và quote từ requirements."
)


def write(request: DraftRequest, llm: Llm | None) -> DraftResult:
    if llm is None:
        return mock.draft(request)
    require_real_ai(request)
    output = llm.ask(INSTRUCTIONS.format(section=SECTIONS[request.kind]), request, DraftOutput)
    require_grounded(output.citations, as_pages(request.context.requirements))
    return DraftResult(mode="API", content=output.content, citations=output.citations)
