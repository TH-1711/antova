# Alpine có sẵn crond của busybox: chuyển biến môi trường của container cho việc nó chạy.
FROM python:3.12-alpine
RUN apk add --no-cache tzdata
ENV TZ=Asia/Ho_Chi_Minh PYTHONUNBUFFERED=1 PYTHONPATH=/opt/antova ANTOVA_LAKE_DIR=/lake
WORKDIR /opt/antova
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY crontab /etc/crontabs/root
COPY antova_data antova_data
CMD ["crond", "-f", "-l", "8"]
