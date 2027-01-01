"""Reads the public RSS of Báo Đấu thầu. Only the title, the summary and the link are kept, never the article."""

import html
import logging
import re
from datetime import datetime
from email.utils import parsedate_to_datetime
from urllib.parse import urlsplit
from xml.etree import ElementTree

import httpx
from pydantic import BaseModel

LOG = logging.getLogger(__name__)
HOST = "baodauthau.vn"
# Tenders, then contractor profiles. The first holds about 3 days of news, the second a few weeks.
FEEDS = (f"https://{HOST}/rss/dau-thau-2.rss", f"https://{HOST}/rss/ho-so-nha-thau-57.rss")
# Both feeds and SmartBot must fit in the 60 seconds the backend waits.
FEED_SECONDS = 4
_TAG = re.compile(r"<[^>]+>")


class PressError(Exception):
    """No feed could be read. Holds no text of the reply."""


class Article(BaseModel):
    title: str
    summary: str
    url: str
    published_at: datetime


class PressClient:
    def __init__(self, transport: httpx.BaseTransport | None = None) -> None:
        self._http = httpx.Client(
            timeout=FEED_SECONDS, transport=transport, headers={"User-Agent": "antova-ai-service/0.1"},
        )

    def close(self) -> None:
        self._http.close()

    def latest(self) -> list[Article]:
        """Newest first, each link once. One broken feed is skipped, all of them broken is an error."""
        found: dict[str, Article] = {}
        broken = 0
        for feed in FEEDS:
            try:
                articles = _parse(self._read(feed))
            except PressError as error:
                broken += 1
                LOG.warning("Press feed skipped: %s %s", urlsplit(feed).path, error)
                continue
            for article in articles:
                found.setdefault(article.url, article)
        if broken == len(FEEDS):
            raise PressError("every feed failed")
        return sorted(found.values(), key=lambda article: article.published_at, reverse=True)

    def _read(self, feed: str) -> str:
        try:
            response = self._http.get(feed)
        except httpx.HTTPError as error:
            raise PressError(type(error).__name__) from None
        if not response.is_success:
            raise PressError(f"status {response.status_code}")
        return response.text


def _parse(content: str) -> list[Article]:
    # A feed needs no document type. Refusing it also refuses entities that grow without end.
    if "<!DOCTYPE" in content:
        raise PressError("document type not allowed")
    try:
        items = ElementTree.fromstring(content.encode()).iter("item")
        return [article for article in map(_article, items) if article]
    except ElementTree.ParseError:
        raise PressError("not XML") from None


def _article(item: ElementTree.Element) -> Article | None:
    """None when the item lacks a title or a date, or links to another site."""
    title, url = _text(item, "title"), _text(item, "link")
    link = urlsplit(url)
    if not title or link.scheme != "https" or link.hostname != HOST:
        return None
    try:
        # The feed writes +07:00, the mail format that this function reads wants +0700.
        published_at = parsedate_to_datetime(re.sub(r"([+-]\d\d):(\d\d)$", r"\1\2", _text(item, "pubDate")))
    except ValueError:
        return None
    if published_at.tzinfo is None:
        return None
    return Article(title=title, summary=_text(item, "description"), url=url, published_at=published_at)


def _text(item: ElementTree.Element, tag: str) -> str:
    return " ".join(html.unescape(_TAG.sub(" ", item.findtext(tag) or "")).split())
