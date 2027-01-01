FROM python:3.12-alpine
# ZoneInfo cần dữ liệu múi giờ, Alpine không cài sẵn.
RUN apk add --no-cache tzdata
# Trên Vercel chỉ /tmp ghi được. Chạy trên máy thì compose.yml đổi sang volume.
ENV TZ=Asia/Ho_Chi_Minh PYTHONUNBUFFERED=1 PYTHONPATH=/opt/antova ANTOVA_LAKE_DIR=/tmp/lake
WORKDIR /opt/antova
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY antova_data antova_data
# Lịch tự ghi lệnh cần chạy. Chạy image không kèm lệnh thì chỉ in hướng dẫn.
CMD ["python", "-m", "antova_data.run", "--help"]
