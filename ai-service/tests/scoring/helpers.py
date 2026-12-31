"""Short builders for the scoring tests."""

from typing import Any

from app.model.score import Condition, Consequence, FilePage

GUARANTEE = "Thư bảo lãnh dự thầu cho gói IB2600642489.\nGiá trị: 115.000.000 VND. Hiệu lực: 100 ngày kể từ ngày đóng thầu."


def days(**changes: Any) -> Condition:
    values: dict[str, Any] = {
        "id": "R02", "name": "Hiệu lực bảo đảm dự thầu", "op": ">=", "value": 120, "unit": "ngay",
        "file": "hsmt.txt", "page": 4, "quote": "≥ 120 ngày", "consequence": Consequence.REJECTED,
    }
    return Condition(**(values | changes))


def words_only(**changes: Any) -> Condition:
    return days(**({"id": "R06", "name": "Tiến độ cung cấp", "op": None, "value": None, "unit": None,
                    "quote": "Tiến độ cung cấp hàng hóa nộp kèm bản scan"} | changes))


def page(content: str, file: str = "bao_lanh.txt", number: int = 1, scanned: bool = False) -> FilePage:
    return FilePage(file=file, page=number, text=content, scanned=scanned)


def reading(quote: str, value: float | None, **changes: Any) -> dict[str, Any]:
    return {"conditionId": "R02", "finding": "VALUE", "value": value, "file": "bao_lanh.txt", "page": 1,
            "quote": quote} | changes
