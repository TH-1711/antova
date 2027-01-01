from app.requirements.schemas import ExtractedRequirement


def requirements(tender_code: str) -> list[ExtractedRequirement]:
    """GIẢ LẬP: luôn trả hai yêu cầu mẫu, không đọc HSMT."""
    # TODO: dữ liệu mẫu không qua cổng chống bịa, nên luôn được coi là đạt.
    return [
        ExtractedRequirement(
            name="[Mẫu] Giá trị hợp đồng tương tự",
            condition=">= 900.000.000 VND",
            page=51,
            quote="Có quy mô (giá trị) tối thiểu: 900.000.000 VND",
            severity="Gây loại",
            # Ngưỡng cho bộ chấm. Bảo lãnh bên dưới cố ý không có, để còn một dòng "chưa rõ".
            metric="similar_contract_value",
            op=">=",
            value=900_000_000,
            unit="VND",
        ),
        ExtractedRequirement(
            name="[Mẫu] Hiệu lực bảo lãnh dự thầu",
            condition=">= 150 ngày",
            page=23,
            quote=f"Dữ liệu minh họa cho gói {tender_code}",
            severity="Gây loại",
        ),
    ]
