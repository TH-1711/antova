"""Job Spark: làm sạch gói thầu, bỏ trùng, tách riêng gói thiếu dữ liệu bắt buộc kèm lý do."""

import sys

from pyspark.sql import Column, DataFrame, SparkSession, Window
from pyspark.sql import functions as F

from antova_data.config import load_settings
from antova_data.jobs.spark import clean_text, open_spark, save, shorten
from antova_data.lake import raw_file, silver_dir

# raw giữ dạng chữ: actor không cam kết cấu trúc bên trong.
RAW_SCHEMA = """
    referenceNo string, title string, buyer string, category string, estimatedValue decimal(18,0),
    deadlineAt string, publishedAt string, detailUrl string, fetchedAt string, raw string
"""
OUTPUT = ["code", "name", "investor", "category", "province", "estimatedPrice", "closingAt"]
UNKNOWN_PROVINCE = "Chưa rõ"


def clean_tenders(raw: DataFrame) -> DataFrame:
    """Mỗi mã gói một dòng, bản lấy sau cùng thắng. Cột problem khác null là gói chưa dùng được."""
    newest = Window.partitionBy("code").orderBy(F.col("fetched").desc_nulls_last(), F.col("closing").desc_nulls_last())
    rows = raw.select(
        F.upper(clean_text(F.col("referenceNo"))).alias("code"),
        shorten(clean_text(F.col("title")), 500).alias("name"),
        shorten(clean_text(F.col("buyer")), 300).alias("investor"),
        _category().alias("category"),
        _province().alias("province"),
        F.col("estimatedValue").alias("estimatedPrice"),
        F.to_timestamp("deadlineAt").alias("closing"),
        F.to_timestamp("fetchedAt").alias("fetched"),
        F.col("detailUrl").alias("url"),
    )
    keyed = rows.where("code is not null").withColumn("rank", F.row_number().over(newest)).where("rank = 1")
    unkeyed = rows.where("code is null").withColumn("rank", F.lit(1))
    return (
        keyed.unionByName(unkeyed)
        .withColumn("problem", _problem())
        .withColumn("closingAt", F.date_format(F.to_utc_timestamp("closing", F.current_timezone()), "yyyy-MM-dd'T'HH:mm:ss'Z'"))
        .select(*OUTPUT, "url", "problem")
    )


def _problem() -> Column:
    return (
        F.when(F.col("code").isNull() | (F.length("code") > 30), "MISSING_CODE")
        .when(F.col("name").isNull(), "MISSING_NAME")
        .when(F.col("investor").isNull(), "MISSING_INVESTOR")
        .when(F.col("closing").isNull(), "MISSING_CLOSING")
        .when(F.col("estimatedPrice").isNull() | (F.col("estimatedPrice") <= 0), "MISSING_PRICE")
    )


def _category() -> Column:
    """Về bốn lĩnh vực app đang lọc. Tên gói nói rõ phần mềm thì ưu tiên hơn loại do cổng ghi."""
    title = F.lower(F.coalesce("title", F.lit("")))
    kind = F.lower(F.trim(F.coalesce("category", F.lit(""))))
    return (
        F.when(title.contains("phần mềm"), "Phần mềm")
        .when(kind.isin("xl", "works") | kind.contains("xây lắp"), "Xây lắp")
        .when(kind.isin("hh", "goods") | kind.contains("hàng hóa"), "Thiết bị")
        .when(kind.isin("tv", "ptv", "services") | kind.contains("tư vấn"), "Dịch vụ")
        .otherwise("Khác")
    )


def _province() -> Column:
    found = F.coalesce(
        F.get_json_object("raw", "$.locations[0].provName"), F.get_json_object("raw", "$.location[0].provName"),
    )
    return shorten(F.coalesce(clean_text(found), F.lit(UNKNOWN_PROVINCE)), 100)


def run(spark: SparkSession, day: str) -> dict[str, int]:
    lake = load_settings().lake
    raw = spark.read.schema(RAW_SCHEMA).json(str(raw_file(lake, "apify", day)))
    cleaned = clean_tenders(raw).cache()
    ready, held = cleaned.where("problem is null"), cleaned.where("problem is not null")
    save(ready.drop("problem", "url"), silver_dir(lake, "tenders", day))
    save(held, silver_dir(lake, "tenders_held", day))
    return {"raw": raw.count(), "ready": ready.count(), "held": held.count()}


if __name__ == "__main__":
    session = open_spark("antova-tenders")
    print("Kết quả:", run(session, sys.argv[1]))
    session.stop()
