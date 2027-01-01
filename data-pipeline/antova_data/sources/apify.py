"""Gói thầu đang mở trên muasamcong, lấy qua actor Apify.

Trang tìm kiếm của muasamcong đòi reCAPTCHA nên ta không tự gọi. Actor này công bố là không vượt captcha:
gặp trang xác minh thì dừng.
"""

import time
from typing import Any

import httpx

from antova_data.config import Settings
from antova_data.errors import MissingKeys, SourceError
from antova_data.http import read_json, request

POLL_SECONDS = 10
# Cả lượt chỉ có 300 giây trên Vercel, phải chừa chỗ cho các bước sau.
RUN_SECONDS = 180
RUNNING = ("READY", "RUNNING", "TIMING-OUT", "ABORTING")


def fetch_tenders(settings: Settings, client: httpx.Client, since: str, sleep: Any = time.sleep) -> list[dict[str, Any]]:
    """since: ngày ISO, chỉ lấy gói đăng từ ngày này."""
    if not settings.apify_token:
        raise MissingKeys("Chưa có ANTOVA_APIFY_TOKEN.")
    headers = {"Authorization": f"Bearer {settings.apify_token}"}
    run = _start(settings, client, headers, since)
    for _ in range(RUN_SECONDS // POLL_SECONDS):
        if run["status"] not in RUNNING:
            break
        sleep(POLL_SECONDS)
        run = _data(request(client, "GET", f"{settings.apify_url}/v2/actor-runs/{run['id']}", headers=headers))
    if run["status"] != "SUCCEEDED":
        raise SourceError(f"Lần chạy Apify {run['id']} kết thúc ở trạng thái {run['status']}")
    url = f"{settings.apify_url}/v2/datasets/{run['defaultDatasetId']}/items"
    rows = read_json(request(client, "GET", url, headers=headers, params={"format": "json", "clean": "true"}))
    if not isinstance(rows, list):
        raise SourceError("Apify trả danh sách gói thầu sai dạng")
    return rows


def _start(settings: Settings, client: httpx.Client, headers: dict[str, str], since: str) -> dict[str, Any]:
    actor_input = {
        "recordType": "tenders", "countries": ["VN"], "publishedSince": since,
        "maxItemsPerCountry": settings.apify_max_items,
    }
    params = {"maxTotalChargeUsd": settings.apify_max_usd, "timeout": RUN_SECONDS}
    url = f"{settings.apify_url}/v2/actors/{settings.apify_actor}/runs"
    return _data(request(client, "POST", url, headers=headers, params=params, json=actor_input))


def _data(response: httpx.Response) -> dict[str, Any]:
    body = read_json(response)
    data = body.get("data") if isinstance(body, dict) else None
    if not isinstance(data, dict) or not {"id", "status", "defaultDatasetId"} <= data.keys():
        raise SourceError("Apify trả thông tin lần chạy sai dạng")
    return data
