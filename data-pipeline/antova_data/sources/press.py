"""Crawler tự viết: đọc RSS công khai của Báo Đấu thầu. Chỉ giữ tiêu đề, tóm tắt và đường dẫn, không chép bài."""

from datetime import datetime
from email.utils import parsedate_to_datetime
from typing import Any
from urllib.parse import urlsplit
from urllib.robotparser import RobotFileParser

import httpx
from defusedxml import ElementTree
from defusedxml.common import DefusedXmlException

from antova_data.errors import SourceError
from antova_data.http import USER_AGENT, request


def fetch_articles(feeds: tuple[str, ...], client: httpx.Client) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    for feed in feeds:
        _check_robots(feed, client)
        rows += parse_feed(request(client, "GET", feed).content, feed)
    return rows


def parse_feed(content: bytes, feed: str) -> list[dict[str, Any]]:
    try:
        items = ElementTree.fromstring(content).iter("item")
    except (ElementTree.ParseError, DefusedXmlException):
        raise SourceError(f"RSS không đọc được: {feed}") from None
    rows = [
        {
            "source": "baodauthau", "url": _text(item, "link"), "title": _text(item, "title"),
            "summary": _text(item, "description"), "publishedAt": _iso(_text(item, "pubDate")),
        }
        for item in items
    ]
    return [row for row in rows if row["url"] and row["title"]]


def _check_robots(feed: str, client: httpx.Client) -> None:
    parts = urlsplit(feed)
    robots = RobotFileParser()
    robots.parse(request(client, "GET", f"{parts.scheme}://{parts.netloc}/robots.txt").text.splitlines())
    if not robots.can_fetch(USER_AGENT, feed):
        raise SourceError(f"robots.txt không cho đọc {feed}")


def _text(item: Any, tag: str) -> str:
    return (item.findtext(tag) or "").strip()


def _iso(value: str) -> str | None:
    """RSS của báo ghi múi giờ dạng +07:00, thư viện chuẩn chỉ hiểu +0700."""
    if value[-3:-2] == ":":
        value = value[:-3] + value[-2:]
    try:
        parsed: datetime = parsedate_to_datetime(value)
    except ValueError:
        return None
    return parsed.isoformat()
