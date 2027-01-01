"""Gọi HTTP: hạn chờ chung, đổi mọi lỗi thành SourceError. Việc thử lại nằm ở run.py."""

from typing import Any

import httpx

from antova_data.errors import SourceError

USER_AGENT = "antova-data-pipeline/0.1"


def open_client(timeout: float = 30, transport: httpx.BaseTransport | None = None) -> httpx.Client:
    limits = httpx.Timeout(timeout, connect=10)
    return httpx.Client(timeout=limits, transport=transport, headers={"User-Agent": USER_AGENT})


def request(client: httpx.Client, method: str, url: str, **options: Any) -> httpx.Response:
    """Lời báo chỉ có tên máy, đường dẫn và mã lỗi. Không ghi header và nội dung vì có khóa."""
    place = f"{method} {httpx.URL(url).host}{httpx.URL(url).path}"
    try:
        response = client.request(method, url, **options)
    except httpx.HTTPError as e:
        raise SourceError(f"{place}: {type(e).__name__}") from None
    if not response.is_success:
        raise SourceError(f"{place} trả mã {response.status_code}")
    return response


def read_json(response: httpx.Response) -> Any:
    try:
        return response.json()
    except ValueError:
        raise SourceError(f"{response.request.url.host} trả nội dung không phải JSON") from None
