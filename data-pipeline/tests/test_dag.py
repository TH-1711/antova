from datetime import datetime, timezone
from types import SimpleNamespace

import pytest

pytest.importorskip("airflow")

from dags.tender_pipeline import DAY, tender_pipeline  # noqa: E402


def test_day_is_vietnam_date_of_a_plain_datetime() -> None:
    """23:00 UTC ngày 30 là 06:00 sáng 31 ở Việt Nam."""
    run = SimpleNamespace(run_after=datetime(2026, 12, 30, 23, tzinfo=timezone.utc))
    dag = tender_pipeline()
    assert dag.get_template_env().from_string(DAY).render(dag_run=run) == "2026-12-31"


def test_paid_source_is_never_retried() -> None:
    dag = tender_pipeline()
    assert dag.get_task("fetch_apify").retries == 0
    assert dag.get_task("spark_mentions").upstream_task_ids == {"crawl_press", "fetch_vnsocial", "spark_tenders"}
