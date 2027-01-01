"""Lịch chạy mỗi ngày: lấy ba nguồn song song, Spark làm sạch, đẩy gói thầu vào backend.

Nguồn chưa có khóa thì bước đó hiện "skipped", các nguồn khác vẫn chạy.
"""

from collections.abc import Callable
from datetime import datetime, timedelta
from typing import Any
from zoneinfo import ZoneInfo

import pendulum
from airflow.providers.standard.operators.bash import BashOperator
from airflow.sdk import TaskGroup, dag, task
from airflow.sdk.exceptions import AirflowSkipException

from antova_data.config import load_settings
from antova_data.errors import MissingKeys

ZONE = "Asia/Ho_Chi_Minh"
# Khi chạy bằng tay, Airflow không có logical_date, nên lấy theo run_after.
DAY = "{{ local_day(dag_run.run_after) }}"
# Một nguồn bị bỏ qua thì vẫn chạy tiếp, miễn là không nguồn nào lỗi và có ít nhất một nguồn xong.
SOME_SOURCE = "none_failed_min_one_success"


def local_day(moment: datetime) -> str:
    return moment.astimezone(ZoneInfo(ZONE)).date().isoformat()


def skip_without_keys(action: Callable[[], Any]) -> Any:
    try:
        return action()
    except MissingKeys as e:
        raise AirflowSkipException(str(e)) from None


def spark_job(name: str, **options: Any) -> BashOperator:
    """Chạy ở tiến trình riêng, xong việc là trả lại bộ nhớ của Java."""
    command = f"cd /opt/antova && python -m antova_data.jobs.{name} {DAY}"
    return BashOperator(task_id=f"spark_{name}", bash_command=command, **options)


@dag(
    schedule="0 6 * * *", start_date=pendulum.datetime(2026, 12, 31, tz=ZONE), catchup=False, max_active_runs=1,
    default_args={"retries": 2, "retry_delay": timedelta(minutes=2)}, tags=["antova"],
    user_defined_macros={"local_day": local_day},
)
def tender_pipeline() -> None:
    # Mỗi lần chạy actor đều tính tiền, nên không tự chạy lại.
    @task(retries=0)
    def fetch_apify(day: str) -> int:
        from antova_data.http import open_client
        from antova_data.lake import write_raw
        from antova_data.sources.apify import fetch_tenders

        settings = load_settings()
        since = (datetime.fromisoformat(day) - timedelta(days=1)).date().isoformat()
        with open_client() as client:
            return write_raw(settings.lake, "apify", day, skip_without_keys(lambda: fetch_tenders(settings, client, since)))

    @task
    def crawl_press(day: str) -> int:
        from antova_data.http import open_client
        from antova_data.lake import write_raw
        from antova_data.sources.press import fetch_articles

        settings = load_settings()
        with open_client() as client:
            return write_raw(settings.lake, "press", day, fetch_articles(settings.press_feeds, client))

    @task
    def fetch_vnsocial(day: str) -> int:
        from antova_data.http import open_client
        from antova_data.lake import write_raw
        from antova_data.sources.vnsocial import fetch_posts

        settings = load_settings()
        until = pendulum.parse(day, tz=ZONE).add(days=1)
        with open_client() as client:
            return write_raw(settings.lake, "vnsocial", day, skip_without_keys(lambda: fetch_posts(settings, client, until)))

    @task
    def publish(day: str) -> dict[str, int]:
        from antova_data.http import open_client
        from antova_data.lake import read_json_rows, silver_dir
        from antova_data.publish import publish_tenders

        settings = load_settings()
        rows = read_json_rows(silver_dir(settings.lake, "tenders", day) / "json")
        with open_client() as client:
            return skip_without_keys(lambda: publish_tenders(settings, client, rows))

    # Hai nhóm thu_goi_thau và lam_sach giữ nguyên tên từng bước, chỉ gom lại trên giao diện Airflow.
    with TaskGroup("thu_goi_thau", prefix_group_id=False):
        apify, press, social = fetch_apify(DAY), crawl_press(DAY), fetch_vnsocial(DAY)
    with TaskGroup("lam_sach", prefix_group_id=False):
        tenders = spark_job("tenders")
        mentions = spark_job("mentions", trigger_rule=SOME_SOURCE)
    apify >> tenders >> publish(DAY)
    [press, social, tenders] >> mentions


tender_pipeline()
