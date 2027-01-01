"""Gộp tin Báo Đấu thầu và vnSocial, bỏ trùng, nối với gói thầu mà tin nhắc tới."""

import re
from pathlib import Path

from antova_data.jobs.text import ZONE, clean_text, parse_time
from antova_data.lake import Row, raw_file, read_rows, silver_file, write_rows

SOURCES = ("press", "vnsocial")


def clean_articles(raw: list[Row]) -> list[Row]:
    """Một bài có thể tới từ cả hai nguồn. Giữ bản có cảm xúc do vnSocial chấm."""
    best: dict[str, Row] = {}
    for row in sorted(map(_to_article, raw), key=lambda r: (r["sentiment"] is None, r["sentiment"] or "", r["source"] or "")):
        if row["url"] and row["title"]:
            best.setdefault(row["url"], row)
    return list(best.values())


def link_tenders(articles: list[Row], tenders: list[Row]) -> list[Row]:
    """matchedBy: CODE là tin ghi đúng mã gói, INVESTOR là tin chỉ nhắc tên chủ đầu tư."""
    links = []
    for article in articles:
        text = f"{article['title']} {article['summary'] or ''}".lower()
        for tender in tenders:
            by_code = tender["code"].lower() in text
            if by_code or tender["investor"].lower() in text:
                links.append({**article, "code": tender["code"], "matchedBy": "CODE" if by_code else "INVESTOR"})
    return links


def run(lake: Path, day: str) -> dict[str, int]:
    articles = clean_articles([row for source in SOURCES for row in read_rows(raw_file(lake, source, day))])
    links = link_tenders(articles, read_rows(silver_file(lake, "tenders", day)))
    write_rows(silver_file(lake, "articles", day), articles)
    write_rows(silver_file(lake, "tender_mentions", day), links)
    return {"articles": len(articles), "mentions": len(links)}


def _to_article(source: Row) -> Row:
    published = parse_time(source.get("publishedAt"))
    sentiment = source.get("sentiment")
    return {
        "source": source.get("source"),
        # Bỏ tham số theo dõi, để cùng một bài từ hai nguồn có cùng đường dẫn.
        "url": re.sub(r"[?#].*$", "", str(source.get("url") or "").strip()),
        "title": clean_text(source.get("title")),
        "summary": clean_text(source.get("summary")),
        "publishedAt": published.astimezone(ZONE).isoformat() if published else None,
        "topic": source.get("topic"),
        "sentiment": None if sentiment is None else str(sentiment),
    }
