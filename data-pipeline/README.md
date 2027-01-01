# Cụm dữ liệu ANTOVA

Mỗi ngày 6 giờ sáng, Airflow lấy dữ liệu từ ba nguồn, Spark làm sạch, rồi đẩy gói thầu vào backend. Chạy bằng Docker, tách khỏi Vercel.

```
Apify (muasamcong) ──────► spark_tenders ──► publish ──► POST /api/v1/tender-imports
                                │
Crawler RSS Báo Đấu thầu ──►  spark_mentions   tin tức nối với gói thầu, nằm trong kho file
VNPT vnSocial ───────────►      ▲
```

| Thư mục | Là gì |
|---|---|
| `antova_data/sources/` | Ba nguồn: `apify.py`, `press.py` (crawler tự viết), `vnsocial.py` |
| `antova_data/jobs/` | Hai job Spark: `tenders.py`, `mentions.py` |
| `dags/tender_pipeline.py` | Lịch và thứ tự chạy |

## Chạy

1. Điền các biến ở cuối `.env`, theo `.env.example`. `ANTOVA_IMPORT_KEY` tạo bằng `openssl rand -hex 32`, backend và cụm này dùng cùng một khóa.
2. `npm run data:up`, rồi mở http://localhost:8091. Tài khoản là `admin`, mật khẩu nằm trong container, ở file `/opt/airflow/simple_auth_manager_passwords.json.generated`.
3. Bật DAG `tender_pipeline`. **Vừa bật là chạy ngay một lần** cho mốc 6 giờ gần nhất, và có tính phí Apify nếu đã điền token.

Dừng: `npm run data:down`. Test: `npm run data:test`. Docker cần còn trống khoảng 3 GB RAM.

## Lịch khác

`dags/scheduled_jobs.py` có `nhac_han` (7 giờ sáng, gọi backend tạo lời nhắc hạn đóng thầu), còn `thu_luat` và `lam_goi_y` chưa có mã nên chỉ bỏ qua.

## Cần biết

- **Thiếu khóa thì bỏ qua nguồn đó**, bước hiện "skipped". Không có dữ liệu giả thay vào.
- **Apify tính tiền theo gói lấy về.** Mỗi lần chạy có trần 50 gói và 0,5 USD, không tự chạy lại khi lỗi.
- **Không vượt captcha.** Trang tìm kiếm của muasamcong đòi reCAPTCHA, nên crawler tự viết không đọc trang đó.
- **Gói thiếu dữ liệu bắt buộc**, ví dụ chưa có giá, được giữ ở `silver/tenders_held` kèm lý do và không vào app.
- **Chạy lại an toàn:** gói đã có được cập nhật theo mã, không sinh bản thứ hai, không xóa gói nào.
- **Lĩnh vực** về bốn loại app đang lọc: tên có "phần mềm" là Phần mềm, hàng hóa là Thiết bị, tư vấn và phi tư vấn là Dịch vụ, xây lắp giữ nguyên. Còn lại là "Khác".
- **vnSocial** chỉ lấy nguồn báo chí và bỏ tên người đăng. Chủ đề phải cài trước trên trang vnSocial. Cần tên đăng nhập và mật khẩu riêng, access token của SmartBot và SmartReader không dùng được.
- Airflow chạy kiểu `standalone` trong một container và Spark chạy local. Đủ cho bản thi, chưa phải cấu hình production.
