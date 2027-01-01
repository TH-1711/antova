"""GIẢ LẬP: chỉ số mẫu cho chế độ mock, không đọc giấy tờ gửi lên.

TODO: dữ liệu giả, chỉ để thử giao diện. Đọc thật cần ANTOVA_AI_MODE=api.
"""

from app.facts.schemas import ProposedFact


def facts() -> list[ProposedFact]:
    return [
        ProposedFact(
            field="contract.similar_value", name="[Mẫu] Hợp đồng cung cấp phần mềm", value=1_200_000_000, unit="VND",
            page=1, quote="[Mẫu] Giá trị hợp đồng: 1.200.000.000 VND",
        ),
        ProposedFact(
            field="personnel.key_count", name="[Mẫu] Danh sách nhân sự chủ chốt", value=5, unit="người",
            page=1, quote="[Mẫu] Tổng số nhân sự chủ chốt: 5 người",
        ),
    ]
