"""Bảo Spring Boot tạo lời nhắc hạn đóng thầu. Backend chọn gói và ghi database, cụm này chỉ hẹn giờ."""

import httpx

from antova_data.config import Settings
from antova_data.errors import MissingKeys
from antova_data.http import read_json, request


def send_reminders(settings: Settings, client: httpx.Client) -> int:
    if not (settings.backend_url and settings.import_key):
        raise MissingKeys("Chưa có ANTOVA_BACKEND_URL và ANTOVA_IMPORT_KEY.")
    response = request(
        client, "POST", f"{settings.backend_url}/api/v1/deadline-reminders/runs",
        headers={"X-Import-Key": settings.import_key},
    )
    return read_json(response)["data"]["created"]
