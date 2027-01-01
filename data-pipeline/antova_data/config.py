"""Nơi duy nhất đọc biến môi trường."""

import os
from collections.abc import Mapping
from dataclasses import dataclass, field
from pathlib import Path

APIFY_URL = "https://api.apify.com"
APIFY_ACTOR = "a-g-d~emerging-tenders"
PRESS_FEEDS = "https://baodauthau.vn/rss/dau-thau-2.rss,https://baodauthau.vn/rss/ho-so-nha-thau-57.rss"
VNSOCIAL_URL = "https://api-vnsocialplus.vnpt.vn"


@dataclass(frozen=True)
class Settings:
    """Khóa để trống thì nguồn tương ứng bị bỏ qua."""

    lake: Path
    apify_token: str = field(default="", repr=False)
    apify_url: str = APIFY_URL
    apify_actor: str = APIFY_ACTOR
    # Actor tính tiền theo từng gói lấy về, nên mỗi lần chạy luôn có trần.
    apify_max_items: int = 50
    apify_max_usd: float = 0.5
    press_feeds: tuple[str, ...] = tuple(PRESS_FEEDS.split(","))
    vnsocial_url: str = VNSOCIAL_URL
    vnsocial_username: str = field(default="", repr=False)
    vnsocial_password: str = field(default="", repr=False)
    backend_url: str = ""
    import_key: str = field(default="", repr=False)


def load_settings(env: Mapping[str, str] = os.environ) -> Settings:
    def read(name: str, default: str = "") -> str:
        return env.get(name, "").strip() or default

    return Settings(
        lake=Path(read("ANTOVA_LAKE_DIR", "lake")),
        apify_token=read("ANTOVA_APIFY_TOKEN"),
        apify_url=read("ANTOVA_APIFY_URL", APIFY_URL).rstrip("/"),
        apify_actor=read("ANTOVA_APIFY_ACTOR", APIFY_ACTOR),
        apify_max_items=int(read("ANTOVA_APIFY_MAX_ITEMS", "50")),
        apify_max_usd=float(read("ANTOVA_APIFY_MAX_USD", "0.5")),
        press_feeds=tuple(url.strip() for url in read("ANTOVA_PRESS_FEEDS", PRESS_FEEDS).split(",") if url.strip()),
        vnsocial_url=read("ANTOVA_VNPT_VNSOCIAL_URL", VNSOCIAL_URL).rstrip("/"),
        vnsocial_username=read("ANTOVA_VNPT_VNSOCIAL_USERNAME"),
        vnsocial_password=read("ANTOVA_VNPT_VNSOCIAL_PASSWORD"),
        backend_url=read("ANTOVA_BACKEND_URL").rstrip("/"),
        import_key=read("ANTOVA_IMPORT_KEY"),
    )
