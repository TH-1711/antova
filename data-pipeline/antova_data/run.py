"""Lệnh mà lịch trong vercel.json gọi: `python -m antova_data.run daily` hoặc `reminders`.

Nguồn thiếu khóa thì bỏ qua, nguồn lỗi không chặn nguồn khác. Có bước lỗi thì lệnh trả mã 1.
"""

import argparse
import logging
import sys
import time
from collections.abc import Callable
from dataclasses import dataclass, field
from datetime import date, datetime, timedelta
from typing import Any

import httpx

from antova_data.config import Settings, load_settings
from antova_data.errors import MissingKeys, SourceError
from antova_data.http import open_client
from antova_data.jobs import mentions, tenders
from antova_data.jobs.text import ZONE
from antova_data.lake import raw_file, read_rows, silver_file, write_rows
from antova_data.publish import publish_tenders
from antova_data.reminders import send_reminders
from antova_data.sources.apify import fetch_tenders
from antova_data.sources.press import fetch_articles
from antova_data.sources.vnsocial import fetch_posts

log = logging.getLogger("antova_data")
TRIES = 3
# Vercel dừng một lượt sau 300 giây, nên chờ ngắn. Vẫn đủ để backend kịp thức dậy.
WAIT_SECONDS = 15


@dataclass
class Steps:
    """Chạy từng bước và nhớ bước nào lỗi, để một bước hỏng không làm dừng cả lượt."""

    sleep: Callable[[float], None] = time.sleep
    failed: list[str] = field(default_factory=list)

    def run(self, name: str, action: Callable[[], Any], tries: int = TRIES) -> bool:
        """True khi bước chạy xong. Chỉ lỗi của nguồn ngoài mới đáng thử lại."""
        for left in range(tries - 1, -1, -1):
            try:
                log.info("%s: xong, %s", name, action())
                return True
            except MissingKeys as e:
                log.info("%s: bỏ qua, %s", name, e)
                return False
            except SourceError as e:
                if left:
                    log.warning("%s: %s. Thử lại sau %s giây", name, e, WAIT_SECONDS)
                    self.sleep(WAIT_SECONDS)
                else:
                    log.error("%s: lỗi, %s", name, e)
            except Exception:
                log.exception("%s: lỗi ngoài dự kiến", name)
                break
        self.failed.append(name)
        return False


def daily(settings: Settings, client: httpx.Client, steps: Steps, day: date) -> None:
    """Lấy ba nguồn, làm sạch, đẩy gói thầu vào backend, nối tin tức với gói thầu."""
    lake, label = settings.lake, day.isoformat()
    until = datetime(day.year, day.month, day.day, tzinfo=ZONE) + timedelta(days=1)

    def save(source: str, rows: list[dict[str, Any]]) -> int:
        return write_rows(raw_file(lake, source, label), rows)

    def fetch_apify() -> int:
        return save("apify", fetch_tenders(settings, client, (day - timedelta(days=1)).isoformat()))

    # Mỗi lần chạy actor đều tính tiền, nên không tự chạy lại.
    fetched = steps.run("lay_goi_thau", fetch_apify, tries=1)
    if fetched and steps.run("lam_sach_goi_thau", lambda: tenders.run(lake, label)):
        steps.run("day_vao_backend", lambda: publish_tenders(settings, client, read_rows(silver_file(lake, "tenders", label))))

    press = steps.run("lay_bao_dau_thau", lambda: save("press", fetch_articles(settings.press_feeds, client)))
    social = steps.run("lay_vnsocial", lambda: save("vnsocial", fetch_posts(settings, client, until)))
    if press or social:
        steps.run("noi_tin_voi_goi_thau", lambda: mentions.run(lake, label))


def reminders(settings: Settings, client: httpx.Client, steps: Steps, day: date) -> None:
    """Backend tự tính theo giờ hiện tại, nên không dùng day."""
    steps.run("nhac_han_dong_thau", lambda: send_reminders(settings, client))


JOBS = {"daily": daily, "reminders": reminders}


def main(arguments: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="python -m antova_data.run")
    parser.add_argument("job", choices=JOBS)
    job = parser.parse_args(arguments).job
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    # httpx ghi cả URL ở mức INFO, không cần trong log của lịch.
    logging.getLogger("httpx").setLevel(logging.WARNING)
    steps = Steps()
    with open_client() as client:
        JOBS[job](load_settings(), client, steps, datetime.now(ZONE).date())
    log.info("%s: %s", job, f"có lỗi ở {', '.join(steps.failed)}" if steps.failed else "xong, không có lỗi")
    return 1 if steps.failed else 0


if __name__ == "__main__":
    sys.exit(main())
