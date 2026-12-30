"""Gán mức hậu quả bằng bảng quy tắc. Mô hình không được gán.

Bảng này là bản tạm, dựa trên một HSMT và chưa có người chuyên môn duyệt, nên mọi mức đều ghi là chưa xác nhận.
"""

from app.requirements.criteria import Metric, Severity

RULES: dict[Metric, Severity] = {
    # Bảng năng lực và kinh nghiệm: phải đạt mọi nội dung.
    "avg_revenue": "gay_loai",
    "net_worth": "gay_loai",
    "tax_compliance": "gay_loai",
    "defaulted_contracts": "gay_loai",
    "similar_contract_value": "gay_loai",
    "similar_contract_count": "gay_loai",
    # Điều kiện để hồ sơ hợp lệ.
    "bid_validity": "gay_loai",
    "bid_security_value": "gay_loai",
    "bid_security_validity": "gay_loai",
    # Được bổ sung hoặc thay thế một lần trong lúc đánh giá.
    "key_personnel_count": "duoc_bo_sung",
    "personnel_experience": "duoc_bo_sung",
    "personnel_qualification": "duoc_bo_sung",
    "after_sales_commitment": "duoc_bo_sung",
    # Thiếu thì chưa bị loại, nhưng phải có trước khi ký hợp đồng.
    "vendor_authorization": "truoc_ky_hop_dong",
}
DEFAULT: Severity = "gay_loai"


def has_rule(metric: Metric) -> bool:
    return metric in RULES


def severity_of(metric: Metric) -> Severity:
    return RULES.get(metric, DEFAULT)
