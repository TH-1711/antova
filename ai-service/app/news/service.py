"""News about the investor of a tender. Code finds the articles and keeps the links, the model only labels them."""

import re
from typing import ClassVar

from app.clients.press import Article, PressClient, PressError
from app.core.labels import Purpose
from app.errors import SourceUnavailable
from app.etl.evidence import Evidence, normalize
from app.llm.client import Llm
from app.news import mock
from app.news.schemas import LabelledPage, Mention, NewsItem, NewsLabel, NewsOutput, NewsRequest, NewsResult
from app.shared import ApiModel, Page

MAX_ARTICLES = 10
# Everyday news. It goes below the labels that point to a risk.
CALM: tuple[NewsLabel, ...] = ("AWARD", "OTHER")
# The press shortens this one name in several ways. Every other province is written in full.
SHORT_NAMES = {"hồ chí minh": ("hồ chí minh", "tp.hcm", "tphcm", "tp hcm")}
# SmartBot copies "(EVN) vừa" as "EVN vừa". Words, numbers and their order must still match.
_BRACKETS = str.maketrans("", "", "()")
_CITY = re.compile(r"^(?:tp\.?|thành phố|tỉnh)\s+")

INSTRUCTIONS = """
Mỗi trang trong pages là tiêu đề và tóm tắt của một bài báo về đấu thầu. Trả đúng một dòng trong items cho mỗi trang.

- page: số trang của bài.
- label: chọn một trong các nhãn sau theo nội dung chính của bài.
  LATE_PAYMENT: chủ đầu tư chậm thanh toán, nợ nhà thầu.
  CANCELLED: hủy thầu, dừng gói thầu hoặc dự án.
  SCHEDULE_CHANGE: một mốc đã định bị đổi, như gia hạn hay lùi đóng thầu. Mời thầu lần đầu không phải đổi lịch.
  COMPLAINT: kiến nghị, tranh chấp, vi phạm, bị xử phạt.
  AWARD: mời thầu, mở thầu, chỉ định thầu, kết quả chọn nhà thầu, trúng thầu.
  OTHER: không thuộc các nhãn trên, hoặc không chắc.
- quote: chép từ 6 tới 20 chữ liền nhau từ đúng trang đó, là chỗ cho thấy vì sao chọn nhãn. Giữ cả dấu câu.
  Đủ chữ thì dừng, kể cả khi chưa hết câu. Không bỏ chữ ở giữa, không ghép hai đoạn.
""".strip()


class NewsPages(ApiModel):
    """What the model reads: articles as numbered pages, so the quote check for tender pages also fits them."""

    sent_for: ClassVar[Purpose | None] = Purpose.LABEL_NEWS

    pages: list[Page]


def find_news(request: NewsRequest, press: PressClient, llm: Llm | None) -> NewsResult:
    if llm is None:
        return mock.news()
    try:
        articles = press.latest()
    except PressError as error:
        raise SourceUnavailable("Chưa đọc được tin từ Báo Đấu thầu. Thử lại sau ít phút.") from error
    chosen = _choose(articles, request)
    items = _label(chosen, llm) if chosen else []
    days = [article.published_at for article in articles]
    return NewsResult(
        mode="API", items=items, scanned=len(articles), since=min(days, default=None), until=max(days, default=None),
    )


def _choose(articles: list[Article], request: NewsRequest) -> list[tuple[Article, Mention]]:
    """Articles that name the investor come first. Each group keeps the order of the feed, newest first."""
    investor, province = _names([normalize(request.investor)]), _names(_province_names(request.province))
    texts = [(article, normalize(f"{article.title} {article.summary}")) for article in articles]
    named: list[tuple[Article, Mention]] = [(a, "INVESTOR") for a, text in texts if investor.search(text)]
    nearby: list[tuple[Article, Mention]] = [
        (a, "PROVINCE") for a, text in texts if province.search(text) and not investor.search(text)
    ]
    return (named + nearby)[:MAX_ARTICLES]


def _province_names(province: str) -> tuple[str, ...]:
    name = _CITY.sub("", normalize(province))
    return SHORT_NAMES.get(name, (name,))


def _names(names: list[str] | tuple[str, ...]) -> re.Pattern[str]:
    """Whole words only. No name at all matches nothing."""
    words = "|".join(re.escape(name) for name in names if name)
    return re.compile(rf"(?<!\w)(?:{words})(?!\w)" if words else r"(?!)")


def _label(chosen: list[tuple[Article, Mention]], llm: Llm) -> list[NewsItem]:
    pages = [Page(page=i, text=f"{a.title}\n{a.summary}") for i, (a, _) in enumerate(chosen, start=1)]
    evidence = Evidence([page.model_copy(update={"text": page.text.translate(_BRACKETS)}) for page in pages])
    # An article without a proven label stays, unlabelled: dropping it would hide real news about the investor.
    labels: dict[int, LabelledPage] = {}
    for found in llm.ask(INSTRUCTIONS, NewsPages(pages=pages), NewsOutput).items:
        if evidence.problem(found.page, found.quote.translate(_BRACKETS)) is None:
            labels.setdefault(found.page, found)
    items = [
        NewsItem(
            title=article.title, url=article.url, published_at=article.published_at, mention=mention,
            label=labels[page].label if page in labels else None, quote=labels[page].quote if page in labels else None,
        )
        for page, (article, mention) in enumerate(chosen, start=1)
    ]
    # Stable, so the newest still comes first among articles of the same rank.
    return sorted(items, key=lambda item: (item.mention != "INVESTOR", item.label in CALM))
