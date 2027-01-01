# Airflow và Spark trong một image. Spark chạy local, dùng chung container với Airflow.
FROM apache/airflow:slim-3.4.1-python3.12
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends default-jre-headless procps \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /opt/antova /lake && chown airflow:0 /opt/antova /lake
USER airflow
COPY requirements.txt /opt/antova/requirements.txt
RUN pip install --no-cache-dir -r /opt/antova/requirements.txt
COPY --chown=airflow:0 antova_data /opt/antova/antova_data
COPY --chown=airflow:0 dags /opt/airflow/dags
ENV PYTHONPATH=/opt/antova ANTOVA_LAKE_DIR=/lake
