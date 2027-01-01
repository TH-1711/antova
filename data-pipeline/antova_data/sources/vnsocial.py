"""Tin báo chí theo chủ đề đã cài trên VNPT vnSocial.

Chỉ lấy nguồn báo chí và bỏ tên người đăng, để kho không chứa dữ liệu cá nhân từ mạng xã hội.
"""

from datetime import datetime, timedelta
from typing import Any

import httpx

from antova_data.config import Settings
from antova_data.errors import MissingKeys, SourceError
from antova_data.http import read_json, request

API = "/social-api/v1"
SOURCE = "baochi"
# Chủ đề theo từ khóa. Chủ đề theo nguồn (PERSONAL_POST) phải đọc bằng API khác.
TOPIC_TYPE = "TOPIC_POLICY"
PAGE_SIZE = 50
MAX_PAGES = 4


def fetch_posts(settings: Settings, client: httpx.Client, until: datetime, days: int = 7) -> list[dict[str, Any]]:
    if not (settings.vnsocial_username and settings.vnsocial_password):
        raise MissingKeys("Chưa có ANTOVA_VNPT_VNSOCIAL_USERNAME và ANTOVA_VNPT_VNSOCIAL_PASSWORD.")
    base = settings.vnsocial_url + API
    login = {"username": settings.vnsocial_username, "password": settings.vnsocial_password}
    token = _object(request(client, "POST", f"{base}/login", json=login)).get("token")
    if not token:
        raise SourceError("Không đăng nhập được vnSocial")
    headers = {"x-access-token": token}
    projects = _object(request(client, "GET", f"{base}/projects", headers=headers, params={"type": TOPIC_TYPE})).get("data") or []
    window = {"start_time": _millis(until - timedelta(days=days)), "end_time": _millis(until)}
    return [
        _to_row(post, project["name"])
        for project in projects if project.get("status")
        for post in _posts(client, f"{base}/projects/posts", headers, {"project_id": project["id"], **window})
    ]


def _posts(client: httpx.Client, url: str, headers: dict[str, str], query: dict[str, Any]) -> list[dict[str, Any]]:
    posts: list[dict[str, Any]] = []
    for page in range(MAX_PAGES):
        body = {**query, "source": SOURCE, "from": page * PAGE_SIZE, "size": PAGE_SIZE, "reactionary": False}
        found = _object(request(client, "POST", url, headers=headers, json=body), list)
        posts += found
        if len(found) < PAGE_SIZE:
            break
    return posts


def _to_row(post: dict[str, Any], topic: str) -> dict[str, Any]:
    return {
        "source": "vnsocial", "url": post.get("postLink"), "title": post.get("title"),
        "summary": post.get("description"), "publishedAt": post.get("createDate"),
        "topic": topic, "sentiment": post.get("senti"), "site": post.get("domain"),
    }


def _object(response: httpx.Response, kind: type = dict) -> Any:
    body = read_json(response)
    path = response.request.url.path
    # Sai mật khẩu hay token thì vnSocial vẫn trả mã 200, chỉ báo ở success.
    if isinstance(body, dict) and body.get("success") is False:
        raise SourceError(f"vnSocial từ chối ở {path}: {body.get('message') or 'không nêu lý do'}")
    if not isinstance(body, dict) or not isinstance(body.get("object"), kind):
        raise SourceError(f"vnSocial trả nội dung sai dạng ở {path}")
    return body["object"]


def _millis(moment: datetime) -> int:
    return int(moment.timestamp() * 1000)
