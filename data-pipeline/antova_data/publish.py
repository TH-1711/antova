"""Đẩy gói thầu đã làm sạch vào Spring Boot. Cụm này không ghi thẳng vào database nghiệp vụ."""

from typing import Any

import httpx

from antova_data.config import Settings
from antova_data.errors import MissingKeys
from antova_data.http import read_json, request

BATCH = 200


def publish_tenders(settings: Settings, client: httpx.Client, rows: list[dict[str, Any]]) -> dict[str, int]:
    if not (settings.backend_url and settings.import_key):
        raise MissingKeys("Chưa có ANTOVA_BACKEND_URL và ANTOVA_IMPORT_KEY.")
    total = {"created": 0, "updated": 0}
    for start in range(0, len(rows), BATCH):
        response = request(
            client, "POST", f"{settings.backend_url}/api/v1/tender-imports",
            headers={"X-Import-Key": settings.import_key}, json={"tenders": rows[start:start + BATCH]},
        )
        result = read_json(response)["data"]
        total = {key: total[key] + result[key] for key in total}
    return total
