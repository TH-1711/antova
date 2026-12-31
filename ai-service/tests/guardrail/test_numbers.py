"""Every number of a draft needs a source with the same value and unit."""

import pytest

from app.service.numbers import without_source

SOURCES = [
    "Doanh thu bình quân 3 năm (2023, 2024, 2025) tối thiểu 1.900.000.000 VND",
    "Hợp đồng tương tự: 900 triệu, nghiệm thu 15/01/2026",
    "Bảo hành 112 tháng, hiệu lực 150 ngày, phạt 0,5% mỗi tuần, từ 5 đến 7 năm kinh nghiệm",
    "Nhân sự: 5 người. Gói thầu IB2600642489",
    "Thời gian thực hiện (tháng) | 24", "Bảo trì 48 tháng",
]


@pytest.mark.parametrize("text", [
    "Doanh thu 1,9 tỷ đồng, tức 1.900.000.000 VND, 1900 triệu hoặc 1 tỷ 900 triệu",
    "Hợp đồng 0,9 tỷ (900.000.000 đồng) ký năm 2024",
    "Nghiệm thu ngày 15 tháng 01 năm 2026, tức tháng 1/2026, năm 2026",
    "Bảo hành 112 (một trăm mười hai) tháng, phạt 0.5 %, hiệu lực 150 ngày",
    "Kinh nghiệm 5 - 7 năm, có 05 người, thực hiện trong 24 tháng, bảo trì 4 năm",
    "1. Giới thiệu\n2. Tỷ giá quy đổi\n1.2 Phạm vi\n(3) Nhân sự\n- 4) Khác",
    "Theo Điều 12, khoản 3 Mục 2.1 Chương V, các trang 51, 52 và Mẫu số 08A",
    "Theo Luật Đấu thầu số 22/2023/QH15 và Nghị định 214/2025/NĐ-CP",
    "Gói IB2600642489, khổ A4, mạng 5G",
    "Doanh thu 2023-2025. [Cần bổ sung: doanh thu 2022 và 45 tỷ còn thiếu]",
])
def test_numbers_with_a_source_pass(text: str) -> None:
    assert without_source(text, SOURCES) == []


@pytest.mark.parametrize(("text", "wrong"), [
    ("Doanh thu 2,9 tỷ", ["2,9 tỷ"]),
    ("Doanh thu 900 tỷ", ["900 tỷ"]),
    ("Bảo hành 12 tháng", ["12 tháng"]),  # cut from 112
    ("Giá trị 1.900 triệu và 190.000.000 VND", ["190.000.000"]),
    ("Có 5 năm và 3 người, 7 kỹ sư", ["3", "7"]),
    ("Phạt 5% mỗi tuần", ["5%"]),
    ("Nghiệm thu 16/01/2026", ["16/01/2026"]),
    ("Gói IB2600999999", ["IB2600999999"]),
    ("12 kỹ sư\n1.5 tỷ doanh thu", ["12", "1.5 tỷ"]),
    ("Đạt mức 45 tỷ, bảng 10 triệu", ["45 tỷ", "10 triệu"]),
    ("Chứng chỉ ISO 27001, hỗ trợ 24/7", ["24/7", "27001"]),
    ("Hợp đồng số 12/2024/HĐ-ABC", ["12/2024/HĐ-ABC"]),
    ("Năm 2021", ["2021"]),
])
def test_invented_numbers_are_listed(text: str, wrong: list[str]) -> None:
    assert without_source(text, SOURCES) == wrong
