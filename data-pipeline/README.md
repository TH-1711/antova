# Cụm dữ liệu ANTOVA

Mỗi ngày 6 giờ sáng, cron lấy dữ liệu từ ba nguồn, làm sạch bằng Python, rồi đẩy gói thầu vào backend. Chạy trong một container Docker nhỏ, tách khỏi Vercel.

```
Apify (muasamcong) ──► làm sạch gói thầu ──► POST /api/v1/tender-imports
                              │
RSS Báo Đấu thầu ──►  nối tin với gói thầu   nằm trong kho file
VNPT vnSocial ─────►
```

| Thư mục, file | Là gì |
|---|---|
| `crontab` | Lịch: 6 giờ lấy dữ liệu, 7 giờ nhắc hạn đóng thầu |
| `antova_data/run.py` | Lệnh cron gọi, thứ tự các bước, việc thử lại |
| `antova_data/sources/` | Ba nguồn: `apify.py`, `press.py` (crawler tự viết), `vnsocial.py` |
| `antova_data/jobs/` | Làm sạch: `tenders.py`, `mentions.py` |

## Chạy

Điền các biến ở cuối `.env`, theo `.env.example`. `ANTOVA_IMPORT_KEY` tạo bằng `openssl rand -hex 32`, backend và cụm này dùng cùng một khóa.

| Lệnh | Làm gì |
|---|---|
| `npm run data:up` | Bật lịch. Chỉ chờ tới giờ, không chạy ngay |
| `npm run data:run` | Chạy một lượt ngay. Có tính phí Apify nếu đã điền token |
| `npm run data:down` | Tắt lịch |
| `npm run data:test` | Chạy test |
| `docker logs antova-data-cron-1` | Xem các lượt do lịch chạy, và bước nào lỗi |

## Cần biết

- **Thiếu khóa thì bỏ qua nguồn đó**, log ghi "bỏ qua". Không có dữ liệu giả thay vào.
- **Bước lỗi được thử lại 2 lần**, cách nhau 2 phút, rồi chạy tiếp các nguồn khác. Riêng Apify không thử lại vì mỗi lần đều tính tiền, có trần 50 gói và 0,5 USD.
- **Máy tắt lúc 6 giờ thì lượt đó mất**, cron không chạy bù. Mỗi lượt chỉ lấy gói đăng từ hôm trước, nên chạy `npm run data:run` ngay trong ngày để bù.
- **Không vượt captcha.** Trang tìm kiếm của muasamcong đòi reCAPTCHA, nên crawler tự viết không đọc trang đó.
- **Gói thiếu dữ liệu bắt buộc**, ví dụ chưa có giá, được giữ ở `silver/tenders_held` kèm lý do và không vào app.
- **Chạy lại an toàn:** gói đã có được cập nhật theo mã, không sinh bản thứ hai, không xóa gói nào.
- **Lĩnh vực** về bốn loại app đang lọc: tên có "phần mềm" là Phần mềm, hàng hóa là Thiết bị, tư vấn và phi tư vấn là Dịch vụ, xây lắp giữ nguyên. Còn lại là "Khác".
- **vnSocial** chỉ lấy nguồn báo chí và bỏ tên người đăng. Chủ đề phải cài trước trên trang vnSocial. Cần tên đăng nhập và mật khẩu riêng, access token của SmartBot và SmartReader không dùng được.
- **Chưa làm:** thu văn bản luật (chưa chọn nguồn) và làm gợi ý (chưa chốt gồm gì, backend chưa có đường nhận).

Chưa dùng Airflow và Spark vì mỗi ngày chỉ có vài chục gói. Nên xem lại khi nạp lịch sử kết quả trúng thầu nhiều năm, hoặc khi có nhiều luồng phụ thuộc nhau.
