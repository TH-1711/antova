"""GIẢ LẬP: tin mẫu cho chế độ mock, không đọc RSS và không gọi mô hình.

TODO: dữ liệu giả, chỉ để thử giao diện. Tin thật cần ANTOVA_LLM_TOVABOT=smartbot hoặc ANTOVA_AI_MODE=api.
"""

from datetime import UTC, datetime

from app.news.schemas import NewsItem, NewsResult

SITE = "https://baodauthau.vn/"


def news() -> NewsResult:
    late, moved = datetime(2026, 12, 30, 2, tzinfo=UTC), datetime(2026, 12, 29, 2, tzinfo=UTC)
    return NewsResult(
        mode="MOCK", scanned=2, since=moved, until=late,
        items=[
            NewsItem(
                title="[Mẫu] Nhà thầu phản ánh chậm thanh toán đợt 2", url=f"{SITE}#mau-1", published_at=late,
                mention="INVESTOR", label="LATE_PAYMENT", quote="[Mẫu] Khoản thanh toán đợt 2 đã quá hạn 45 ngày",
            ),
            NewsItem(
                title="[Mẫu] Gia hạn đóng thầu hai gói thiết bị", url=f"{SITE}#mau-2", published_at=moved,
                mention="PROVINCE", label="SCHEDULE_CHANGE", quote="[Mẫu] Thời điểm đóng thầu được lùi thêm 10 ngày",
            ),
        ],
    )
