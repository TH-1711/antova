from app.errors import ModelError
from app.etl.evidence import is_quoted, normalize
from app.llm.client import Llm
from app.llm.masking import MASK
from app.llm.outbound import outbound_text
from app.reasons import mock
from app.reasons.schemas import ReasonOutput, ReasonRequest, ReasonResult, ReasonSignal, Topic
from app.service.bid_price import hide_amounts

INSTRUCTIONS = (
    "Người dùng vừa quyết định không tham gia một gói thầu (tender) và ghi lý do (reason). "
    "Tách reason thành các tín hiệu (signals). Mỗi tín hiệu gồm topic và quote. "
    "quote chép nguyên văn phần của reason nói lên điều đó, không sửa chữ, không chép từ tender. "
    "topic là một trong: "
    "PROVINCE: chê địa bàn, ở xa, khó đi lại. "
    "CATEGORY: không làm lĩnh vực hay loại việc này. "
    "INVESTOR: không muốn làm với chủ đầu tư này, ví dụ chậm thanh toán. "
    "PRICE_LOW: giá gói thấp hoặc gói nhỏ quá. "
    "PRICE_HIGH: giá gói cao hoặc gói lớn quá sức. "
    "CAPABILITY: công ty thiếu chứng chỉ, nhân sự, kinh nghiệm hay thiết bị. "
    "TEMPORARY: lý do chỉ đúng lúc này, như đang bận, kín việc, sát hạn nộp. "
    "OTHER: lý do khác. "
    "Chỗ ghi [đã che] là số tiền hay thông tin riêng đã được giấu, cứ chép nguyên như vậy. "
    "Chỉ nêu điều là lý do từ chối. Điều người dùng khen hoặc nói là không sao thì bỏ qua. "
    "Một ý chỉ thuộc một topic. Phân vân giữa sở thích lâu dài và TEMPORARY thì chọn TEMPORARY. "
    "Không có lý do nào rõ ràng thì trả signals rỗng."
)


def read(request: ReasonRequest, llm: Llm | None) -> ReasonResult:
    if llm is None:
        return mock.read(request)
    # People may write what they plan to bid. The topic does not need the figure, so no amount leaves at all.
    sent = request.model_copy(update={"reason": hide_amounts(request.reason, MASK)})
    found = llm.ask(INSTRUCTIONS, sent, ReasonOutput).signals
    # Compared with the text the model really saw, so a quote with a hidden part still counts.
    source = normalize(outbound_text(sent.reason))
    quoted = [signal for signal in found if is_quoted(source, signal.quote)]
    # One invented quote only loses that signal. When none is real, the whole reading cannot be trusted.
    if found and not quoted:
        raise ModelError("AI đọc lý do chưa đúng mẫu: câu trích không có trong lý do.")
    return ReasonResult(mode="API", signals=_one_per_topic(quoted))


def _one_per_topic(signals: list[ReasonSignal]) -> list[ReasonSignal]:
    """One sentence is one vote, even when the model says the same thing twice."""
    first: dict[Topic, ReasonSignal] = {}
    for signal in signals:
        first.setdefault(signal.topic, signal)
    return list(first.values())
