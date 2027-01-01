"""Ba việc còn lại của lịch: nhắc hạn đóng thầu, thu luật, làm gợi ý. Hai việc sau chưa có mã."""

from datetime import timedelta

import pendulum
from airflow.sdk import dag, task
from airflow.sdk.exceptions import AirflowSkipException

from antova_data.config import load_settings
from antova_data.errors import MissingKeys

ZONE = "Asia/Ho_Chi_Minh"
START = pendulum.datetime(2026, 12, 31, tz=ZONE)
RETRY = {"retries": 2, "retry_delay": timedelta(minutes=2)}


@dag(schedule="0 7 * * *", start_date=START, catchup=False, default_args=RETRY, tags=["antova"])
def nhac_han() -> None:
    @task
    def nhac_han_dong_thau() -> int:
        from antova_data.http import open_client
        from antova_data.reminders import send_reminders

        with open_client() as client:
            try:
                return send_reminders(load_settings(), client)
            except MissingKeys as e:
                raise AirflowSkipException(str(e)) from None

    nhac_han_dong_thau()


@dag(schedule=None, start_date=START, catchup=False, tags=["antova", "chua-lam"])
def thu_luat() -> None:
    @task
    def thu_van_ban_luat() -> None:
        # TODO(DEP-09): chưa có nguồn văn bản luật được chọn, nên việc này chỉ bỏ qua.
        raise AirflowSkipException("Chưa làm: chưa có nguồn văn bản luật.")

    thu_van_ban_luat()


@dag(schedule=None, start_date=START, catchup=False, tags=["antova", "chua-lam"])
def lam_goi_y() -> None:
    @task
    def tinh_goi_y() -> None:
        # TODO(DEP-09): chưa chốt gợi ý gồm gì và backend chưa có đường nhận.
        raise AirflowSkipException("Chưa làm: chưa có đường nhận gợi ý.")

    tinh_goi_y()


nhac_han()
thu_luat()
lam_goi_y()
