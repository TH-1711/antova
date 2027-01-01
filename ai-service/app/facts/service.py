"""Đề xuất chỉ số năng lực từ một giấy tờ. Mô hình đọc, mã kiểm câu trích và con số. Người dùng duyệt rồi mới lưu."""

from decimal import Decimal

from app.errors import DocumentTooLong
from app.etl.evidence import Evidence
from app.facts import mock
from app.facts.schemas import FactsOutput, FactsRequest, FactsResult, FoundFact, ProposedFact
from app.llm.client import Llm
from app.model.score import FilePage
from app.service.company_reading import hide_bid_prices
from app.service.numbers import number_in_quote
from app.shared import Page

# Một lượt gọi. Dài hơn thì mô hình không kịp trả lời trước khi backend bỏ chờ.
MAX_CHARS = 40_000
MAX_FACTS = 30
UNITS = {
    "finance.avg_revenue": "VND", "finance.net_worth": "VND", "contract.similar_value": "VND",
    "contract.similar_count": "hợp đồng", "personnel.key_count": "người",
}

INSTRUCTIONS = """
Đọc một giấy tờ của nhà thầu (pages) và ghi các chỉ số năng lực có trong đó vào facts.

- finance.avg_revenue: doanh thu bình quân năm, chỉ khi giấy tờ ghi sẵn số bình quân. Không tự tính.
- finance.net_worth: giá trị tài sản ròng.
- contract.similar_value: giá trị của một hợp đồng đã ký. Mỗi hợp đồng một dòng.
- contract.similar_count: tổng số hợp đồng, chỉ khi giấy tờ ghi rõ con số. Không tự đếm.
- personnel.key_count: số nhân sự chủ chốt, chỉ khi giấy tờ ghi rõ con số. Không tự đếm.
- name: tên ngắn để nhận ra mục này, như số hợp đồng và tên bên mua, hoặc năm tài chính.
- value: con số đúng như giấy tờ ghi.
- quote: chép liền mạch từng ký tự từ đúng một trang, dưới 300 ký tự, có chứa con số.
- Không thấy chỉ số nào thì trả facts rỗng. Không suy đoán.
""".strip()


def extract_facts(request: FactsRequest, llm: Llm | None) -> FactsResult:
    if llm is None:
        return FactsResult(mode="MOCK", facts=mock.facts())
    pages = _without_prices(request.pages)
    if sum(len(page.text) for page in pages) > MAX_CHARS:
        raise DocumentTooLong("Giấy tờ quá dài để trích một lần. Tách riêng các trang có số liệu rồi tải lên lại.")
    found = llm.ask(INSTRUCTIONS, FactsRequest(pages=pages), FactsOutput).facts
    evidence = Evidence(pages)
    scans = {page.page for page in pages if page.scanned}
    checked = [_check(fact, evidence, fact.page in scans) for fact in found]
    kept = {(fact.field, fact.value, fact.page): fact for fact in checked if fact}
    return FactsResult(mode="API", facts=list(kept.values())[:MAX_FACTS], dropped=checked.count(None))


def _without_prices(pages: list[Page]) -> list[Page]:
    """Cổng egress coi trường pages là HSMT công khai, nên giá dự thầu trong giấy tờ phải cắt ở đây."""
    hidden = hide_bid_prices([FilePage(file="-", **page.model_dump()) for page in pages], [])
    return [Page(**page.model_dump(exclude={"file"})) for page in hidden]


def _check(fact: FoundFact, evidence: Evidence, scanned: bool) -> ProposedFact | None:
    """None khi câu trích không có ở trang, hoặc con số không có trong câu trích."""
    if evidence.problem(fact.page, fact.quote):
        return None
    number = number_in_quote(fact.value, fact.quote)
    # Kind khác rỗng là thời hạn hay phần trăm, không phải tiền hay số đếm.
    if number is None or number.key[0]:
        return None
    # Lấy giá trị từ chữ trong giấy tờ: "115 triệu" là 115000000, dù mô hình trả 115.
    value = Decimal(number.key[1])
    if value != value.to_integral_value() or value < 0:
        return None
    return ProposedFact(
        field=fact.field, name=fact.name, value=int(value), unit=UNITS[fact.field], page=fact.page,
        quote=fact.quote, scanned=scanned,
    )
