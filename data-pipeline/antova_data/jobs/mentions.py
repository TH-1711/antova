"""Job Spark: gộp tin Báo Đấu thầu và vnSocial, bỏ trùng, nối với gói thầu mà tin nhắc tới."""

import sys

from pyspark.sql import DataFrame, SparkSession, Window
from pyspark.sql import functions as F

from antova_data.config import load_settings
from antova_data.jobs.spark import clean_text, open_spark, save
from antova_data.lake import raw_file, silver_dir

RAW_SCHEMA = """
    source string, url string, title string, summary string, publishedAt string,
    topic string, sentiment string, site string
"""
TENDER_SCHEMA = "code string, investor string"


def clean_articles(raw: DataFrame) -> DataFrame:
    """Một bài có thể tới từ cả hai nguồn. Giữ bản có cảm xúc do vnSocial chấm."""
    best = Window.partitionBy("url").orderBy(F.col("sentiment").asc_nulls_last(), F.col("source"))
    return (
        raw.select(
            "source", F.regexp_replace(F.trim("url"), r"[?#].*$", "").alias("url"),
            clean_text(F.col("title")).alias("title"), clean_text(F.col("summary")).alias("summary"),
            F.to_timestamp("publishedAt").alias("publishedAt"), "topic", "sentiment",
        )
        .where("url <> '' and title is not null")
        .withColumn("rank", F.row_number().over(best)).where("rank = 1").drop("rank")
    )


def link_tenders(articles: DataFrame, tenders: DataFrame) -> DataFrame:
    """matchedBy: CODE là tin ghi đúng mã gói, INVESTOR là tin chỉ nhắc tên chủ đầu tư."""
    text = F.lower(F.concat_ws(" ", "title", "summary"))
    by_code = F.contains(text, F.lower("code"))
    by_investor = F.contains(text, F.lower("investor"))
    return (
        articles.join(F.broadcast(tenders), by_code | by_investor, "inner")
        .withColumn("matchedBy", F.when(by_code, "CODE").otherwise("INVESTOR"))
        .drop("investor")
    )


def run(spark: SparkSession, day: str) -> dict[str, int]:
    lake = load_settings().lake
    files = [raw_file(lake, source, day) for source in ("press", "vnsocial")]
    articles = clean_articles(spark.read.schema(RAW_SCHEMA).json([str(f) for f in files if f.exists()])).cache()
    tender_folder = silver_dir(lake, "tenders", day) / "json"
    tenders = (
        spark.read.schema(TENDER_SCHEMA).json(str(tender_folder)) if tender_folder.exists()
        else spark.createDataFrame([], TENDER_SCHEMA)
    )
    links = link_tenders(articles, tenders).cache()
    save(articles, silver_dir(lake, "articles", day))
    save(links, silver_dir(lake, "tender_mentions", day))
    return {"articles": articles.count(), "mentions": links.count()}


if __name__ == "__main__":
    session = open_spark("antova-mentions")
    print("Kết quả:", run(session, sys.argv[1]))
    session.stop()
