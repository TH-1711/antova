from app.requirements.schemas import Requirement


def requirements(tender_code: str) -> list[Requirement]:
    """GIẢ LẬP: luôn trả hai yêu cầu mẫu, không đọc HSMT."""
    return [
        Requirement(
            name="[Mẫu] Giá trị hợp đồng tương tự",
            condition=">= 900.000.000 VND",
            page=51,
            quote="Có quy mô (giá trị) tối thiểu: 900.000.000 VND",
            severity="Gây loại",
            field="company.similar_contract_amount",
        ),
        Requirement(
            name="[Mẫu] Hiệu lực bảo lãnh dự thầu",
            condition=">= 150 ngày",
            page=23,
            quote=f"Dữ liệu minh họa cho gói {tender_code}",
            severity="Gây loại",
            field="bid_security.days",
        ),
    ]
