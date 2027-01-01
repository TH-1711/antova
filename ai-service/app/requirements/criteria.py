"""Dạng một tiêu chí trích từ HSMT để bộ chấm đọc được. File kết quả giữ tên trường snake_case."""

from typing import ClassVar, Literal

from pydantic import Field

from app.core.labels import Label
from app.shared import ApiModel, Citation

Group = Literal[
    "hop_le", "bao_dam_du_thau", "tai_chinh", "kinh_nghiem", "nhan_su", "ky_thuat", "tien_do", "bao_hanh", "giay_to"
]
Metric = Literal[
    "avg_revenue", "net_worth", "tax_compliance", "defaulted_contracts", "similar_contract_value",
    "similar_contract_count", "key_personnel_count", "personnel_experience", "personnel_qualification",
    "bid_validity", "bid_security_value", "bid_security_validity", "contract_duration", "warranty_period",
    "license_term", "response_time", "remote_support_time", "onsite_support_time", "after_sales_commitment",
    "vendor_authorization", "manufacturer_support_letter", "other",
]
Op = Literal[">=", "<=", "=="]
Unit = Literal["VND", "phan_tram", "gio", "ngay", "thang", "nam", "nguoi", "hop_dong", "khac"]
Bidder = Literal["doc_lap", "lien_danh_tong", "lien_danh_thanh_vien"]
Severity = Literal["gay_loai", "duoc_bo_sung", "truoc_ky_hop_dong", "can_lam_ro"]
Check = Literal["ok", "can_nguoi_xem", "khong_co_trong_hsmt"]

# How units and levels are written for a reader.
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


class Criterion(ApiModel):
    """Phần mô hình phải trả. Không có mức hậu quả, vì mức đó do code gán."""

    data_label: ClassVar[Label | None] = Label.PUBLIC

    name: str = Field(min_length=1, max_length=300)
    group: Group
    metric: Metric
    op: Op | None
    value: float | None
    unit: Unit | None
    applies_to: list[Bidder]
    documents: list[str]
    left_blank: bool
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class CriteriaOutput(ApiModel):
    criteria: list[Criterion]


class CheckedCriterion(ApiModel):
    """Một tiêu chí sau cổng chống bịa. first_problem là lỗi ở lần trả lời đầu, kể cả khi lần sau đã sửa được."""

    criterion: Criterion
    check: Check
    problem: str | None = None
    first_problem: str | None = None


class Requirement(ApiModel):
    """Một yêu cầu đã gộp các chỗ nhắc lại. also_named là tên ở các chỗ được gộp vào."""

    name: str
    also_named: list[str] = []
    group: Group
    metric: Metric
    op: Op | None
    value: float | None
    unit: Unit | None
    applies_to: list[Bidder]
    documents: list[str]
    sources: list[Citation]
    severity: Severity
    severity_confirmed: bool = False
    check: Check
    # Lý do trượt cổng chống bịa. notes còn có cả chỗ mâu thuẫn giữa hai câu đều có thật.
    problem: str | None = None
    notes: list[str] = []


def number_text(value: float) -> str:
    """Viết kiểu Việt Nam: 1.900.000.000 hoặc 12,5."""
    return f"{value:,.4f}".rstrip("0").rstrip(".").translate(str.maketrans(",.", ".,"))
