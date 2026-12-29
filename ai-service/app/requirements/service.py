from app.requirements.schemas import Requirement


def extract(tender_code: str) -> list[Requirement]:
    """GIẢ LẬP: luôn trả hai yêu cầu mẫu, chưa đọc HSMT và chưa gọi LLM.

    Khi làm thật: app.etl đọc file, app.embedding tìm đoạn, app.llm trích,
    rồi đối chiếu từng câu trích với đúng trang trước khi trả về.
    """
    return [
        Requirement(
            name="[Mẫu] Giá trị hợp đồng tương tự",
            condition=">= 900.000.000 VND",
            page=51,
            quote="Có quy mô (giá trị) tối thiểu: 900.000.000 VND",
            severity="Gây loại",
        ),
        Requirement(
            name="[Mẫu] Hiệu lực bảo lãnh dự thầu",
            condition=">= 150 ngày",
            page=23,
            quote=f"Dữ liệu minh họa cho gói {tender_code}",
            severity="Gây loại",
        ),
    ]
