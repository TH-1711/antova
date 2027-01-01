"""Trích tiêu chí từ một phần của HSMT: hỏi một lượt, qua cổng, rồi hỏi lại đúng một lần các câu bị chặn."""

from collections.abc import Callable, Sequence
from typing import ClassVar

from app.core.labels import Label, Purpose
from app.etl.evidence import Evidence
from app.llm.client import Llm
from app.requirements.criteria import CheckedCriterion, CriteriaOutput, Criterion
from app.requirements.gate import check
from app.shared import ApiModel, Page

RULES = """
Mỗi dòng của trang là một đoạn văn hoặc một hàng của bảng, các ô cách nhau bằng dấu |.

Lấy: điều kiện mà nhà thầu, hồ sơ dự thầu hoặc hàng hóa, dịch vụ phải đáp ứng; giấy tờ phải nộp; thời hạn.
Bỏ qua:
- Ví dụ minh họa, công thức mẫu, và lời hướng dẫn chủ đầu tư cách lập HSMT, kể cả chữ trong ngoặc vuông.
- Việc của chủ đầu tư hoặc bên mời thầu, cách so giá, ưu đãi, thông tin chung về gói thầu.
- Câu chỉ dẫn chiếu sang mục khác mà không nêu điều kiện.

Cách ghi:
- name: tên ngắn, đọc riêng vẫn hiểu. Yêu cầu gắn với một hàng hóa thì nêu tên hàng hóa đó.
- Một câu có nhiều điều kiện đo được thì tách thành nhiều tiêu chí, ví dụ số lượng người và số năm hợp đồng.
- Các tính năng của cùng một hàng hóa thì gộp vào một tiêu chí.
- metric: chọn đúng chỉ tiêu trong danh sách, không khớp thì để other.
- op, value, unit: chỉ điền khi câu trích ghi rõ con số. Tiền ghi đủ bằng đồng. Không có số thì để null cả ba.
  Câu "không có hợp đồng ..." được ghi là == 0.
- applies_to: theo cột của bảng: nhà thầu độc lập (doc_lap), tổng các thành viên liên danh (lien_danh_tong),
  từng thành viên liên danh (lien_danh_thanh_vien). Cột ghi "Không áp dụng" thì không đưa vào.
  HSMT không phân biệt thì để rỗng.
- documents: tên mẫu hoặc giấy tờ phải nộp mà HSMT ghi, không có thì để rỗng.
- left_blank: true khi HSMT để trống con số cho hệ thống tự điền, như ____ hay [Hệ thống trích xuất].
  Khi đó op, value, unit là null.
- quote: chép liền mạch từng ký tự từ một trang, dưới 300 ký tự, đủ để thấy điều kiện và con số.
  Không sửa lỗi chính tả, không bỏ chữ ở giữa, không bỏ chữ phủ định đứng trước.
""".strip()

INSTRUCTIONS = f"Trích mọi yêu cầu đối với nhà thầu trong một phần của HSMT (pages).\n{RULES}"
RETRY_INSTRUCTIONS = (
    "Các tiêu chí trong rejected đã trích từ pages nhưng bị chặn vì lý do ở problem. Đọc lại pages và sửa. "
    "Trả lại index kèm tiêu chí đã sửa. Tiêu chí không có căn cứ thật trong pages thì bỏ hẳn, không trả lại.\n"
    f"{RULES}"
)


class SectionInput(ApiModel):
    data_label: ClassVar[Label | None] = Label.PUBLIC
    sent_for: ClassVar[Purpose | None] = Purpose.EXTRACT

    section: str
    pages: list[Page]


class Rejected(ApiModel):
    data_label: ClassVar[Label | None] = Label.PUBLIC

    index: int
    problem: str
    criterion: Criterion


class RetryInput(SectionInput):
    rejected: list[Rejected]


class Fix(ApiModel):
    index: int
    criterion: Criterion


class RetryOutput(ApiModel):
    fixes: list[Fix]


def extract_section(
    llm: Llm, section: str, pages: Sequence[Page], evidence: Evidence, may_retry: Callable[[], bool] = lambda: True,
) -> list[CheckedCriterion]:
    """may_retry trả False khi không còn đủ thời gian hỏi lại. Khi đó câu bị chặn vẫn được giữ."""
    output = llm.ask(INSTRUCTIONS, SectionInput(section=section, pages=list(pages)), CriteriaOutput)
    results = [check(criterion, evidence) for criterion in output.criteria]
    rejected = [
        Rejected(index=index, problem=result.problem, criterion=result.criterion)
        for index, result in enumerate(results) if result.problem
    ]
    if not rejected or not may_retry():
        return results
    request = RetryInput(section=section, pages=list(pages), rejected=rejected)
    fixes = {fix.index: fix.criterion for fix in llm.ask(RETRY_INSTRUCTIONS, request, RetryOutput).fixes}
    for item in rejected:
        # Không sửa được thì giữ câu cũ ở "Cần người xem", không để biến mất.
        fixed = check(fixes[item.index], evidence) if item.index in fixes else results[item.index]
        results[item.index] = fixed.model_copy(update={"first_problem": item.problem})
    return results
