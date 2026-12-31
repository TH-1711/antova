from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.llm.access import require_real_ai
from app.llm.client import Llm
from app.risks import mock
from app.risks.schemas import RiskOutput, RiskRequest, RiskResult
from app.shared import Citation

INSTRUCTIONS = (
    "So hồ sơ đang soạn (drafts), năng lực công ty và yêu cầu của gói thầu (context) với các ca trượt cũ "
    "(lossCases). Chỉ nêu cảnh báo khi hồ sơ này có nguy cơ lặp lại lý do trượt của một ca. Mỗi cảnh báo gồm "
    "title, detail nói rõ thiếu gì và cách khắc phục, severity, lossCaseId là id của ca liên quan, "
    "page và quote chép đúng từ requirements. Không có rủi ro nào thì trả warnings rỗng."
)


def scan(request: RiskRequest, llm: Llm | None) -> RiskResult:
    if llm is None:
        return mock.scan(request)
    require_real_ai(request)
    output = llm.ask(INSTRUCTIONS, request, RiskOutput)
    known = {case.id for case in request.loss_cases}
    if any(w.loss_case_id not in known for w in output.warnings):
        raise ModelError("AI dẫn một ca trượt không có trong danh sách. Vui lòng chạy lại.")
    require_grounded(
        [Citation(page=w.page, quote=w.quote) for w in output.warnings],
        as_pages(request.context.requirements),
    )
    return RiskResult(mode="API", warnings=output.warnings)
