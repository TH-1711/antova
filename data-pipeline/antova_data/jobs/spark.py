"""Phiên Spark dùng chung. Chạy local trong một container, đủ cho dữ liệu của bản thi."""

from pathlib import Path

from pyspark.sql import Column, DataFrame, SparkSession
from pyspark.sql import functions as F

# Nguồn không ghi múi giờ thì hiểu là giờ Việt Nam.
TIMEZONE = "Asia/Ho_Chi_Minh"


def open_spark(name: str) -> SparkSession:
    return (
        SparkSession.builder.master("local[2]").appName(name)
        .config("spark.driver.memory", "1g")
        .config("spark.sql.shuffle.partitions", "4")
        .config("spark.sql.session.timeZone", TIMEZONE)
        .config("spark.sql.ansi.enabled", "false")
        .config("spark.ui.enabled", "false")
        .getOrCreate()
    )


def clean_text(column: Column) -> Column:
    """Bỏ thẻ HTML và khoảng trắng thừa. Chuỗi rỗng thành null."""
    text = F.regexp_replace(column, r"<[^>]*>", " ")
    text = F.regexp_replace(text, r"&nbsp;|\u00a0", " ")
    text = F.trim(F.regexp_replace(text, r"\s+", " "))
    return F.when(text != "", text)


def shorten(column: Column, size: int) -> Column:
    return F.when(F.length(column) > size, F.concat(F.left(column, F.lit(size - 1)), F.lit("…"))).otherwise(column)


def save(frame: DataFrame, folder: Path) -> None:
    """Parquet để phân tích tiếp, JSON để bước đẩy vào backend đọc không cần Spark."""
    frame.cache()
    frame.write.mode("overwrite").parquet(str(folder / "parquet"))
    frame.coalesce(1).write.mode("overwrite").option("ignoreNullFields", "false").json(str(folder / "json"))
