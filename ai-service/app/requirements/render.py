"""Dựng bản tóm tắt Markdown từ các yêu cầu đã trích. Không gọi mô hình nên không phát sinh câu bịa."""

from collections.abc import Iterable

from app.requirements.criteria import Group, Requirement, Severity, Unit
from app.requirements.severity import has_rule

UNITS: dict[Unit, str] = {
    "VND": "đồng", "phan_tram": "%", "gio": "giờ", "ngay": "ngày", "thang": "tháng", "nam": "năm",
    "nguoi": "người", "hop_dong": "hợp đồng", "khac": "",
}
SEVERITIES: dict[Severity, str] = {
    "gay_loai": "Gây loại",
    "duoc_bo_sung": "Được bổ sung",
    "truoc_ky_hop_dong": "Trước khi ký hợp đồng",
    "can_lam_ro": "Cần làm rõ",
}
OPS = {">=": "tối thiểu ", "<=": "tối đa ", "==": ""}
TITLES = [
    "1. Điều kiện gây loại",
    "2. Năng lực và nhân sự",
    "3. Kỹ thuật và tiến độ",
    "4. Giấy tờ phải nộp",
    "5. Không có trong HSMT, tra E-TBMT",
    "6. Cần người xem",
]
_BLOCKING_GROUPS: set[Group] = {"hop_le", "bao_dam_du_thau", "tai_chinh", "kinh_nghiem"}
_TECHNICAL_GROUPS: set[Group] = {"ky_thuat", "tien_do", "bao_hanh"}
MAX_QUOTE = 160


def render(document: str, requirements: list[Requirement], unread: list[str]) -> str:
    lines = [
        f"# Tóm tắt HSMT: {document}",
        "",
        f"{len(requirements)} yêu cầu do AI trích, chưa có người duyệt. "
        "Mức hậu quả là bản tạm theo bảng quy tắc, cần người xác nhận.",
    ]
    if unread:
        lines += ["", "**Chưa đọc được, bản tóm tắt còn thiếu:**", *(f"- {label}" for label in unread)]
    for number, title in enumerate(TITLES):
        items = [item for item in requirements if _place(item) == number]
        lines += ["", f"## {title} ({len(items)})", ""]
        lines += _table(items, with_notes=number == len(TITLES) - 1) if items else ["Không có."]
    return "\n".join(lines) + "\n"


def _place(item: Requirement) -> int:
    if item.check == "can_nguoi_xem":
        return 5
    if item.check == "khong_co_trong_hsmt":
        return 4
    if item.group == "giay_to":
        return 3
    if item.group in _TECHNICAL_GROUPS:
        return 2
    return 0 if item.severity == "gay_loai" and item.group in _BLOCKING_GROUPS else 1


def _table(items: Iterable[Requirement], with_notes: bool) -> list[str]:
    head = ["Yêu cầu", "Ngưỡng", "Mức", "Trang", "Câu trích"] + (["Lý do"] if with_notes else [])
    rows = [[*_cells(item), *([" ".join(item.notes)] if with_notes else [])] for item in items]
    return [_row(head), _row(["---"] * len(head)), *map(_row, rows)]


def _cells(item: Requirement) -> list[str]:
    more = f" (và {len(item.also_named)} chỗ tương tự)" if item.also_named else ""
    pages = sorted({source.page for source in item.sources})
    return [
        item.name + more, threshold(item), _severity(item),
        ", ".join(map(str, pages)), _shorten(item.sources[0].quote),
    ]


def _severity(item: Requirement) -> str:
    unsure = item.severity != "can_lam_ro" and not has_rule(item.metric)
    return SEVERITIES[item.severity] + (", cần xác nhận" if unsure else "")


def threshold(item: Requirement) -> str:
    if item.check == "khong_co_trong_hsmt":
        return "Không có trong HSMT, tra E-TBMT"
    if item.value is None:
        return "Có hoặc không"
    if item.value == 0 and item.op == "==":
        return "Không có"
    return f"{OPS.get(item.op or '==', '')}{number_text(item.value)} {UNITS.get(item.unit or 'khac', '')}".strip()


def number_text(value: float) -> str:
    """Viết kiểu Việt Nam: 1.900.000.000 hoặc 12,5."""
    return f"{value:,.4f}".rstrip("0").rstrip(".").translate(str.maketrans(",.", ".,"))


def _shorten(quote: str) -> str:
    """Chỉ bỏ phần đuôi, để phần còn lại vẫn tìm thấy nguyên văn trong trang."""
    text = " ".join(quote.split())
    return text if len(text) <= MAX_QUOTE else text[:MAX_QUOTE].rsplit(" ", 1)[0] + " …"


def _row(cells: list[str]) -> str:
    return "| " + " | ".join(cell.replace("|", "\\|").replace("\n", " ") for cell in cells) + " |"
