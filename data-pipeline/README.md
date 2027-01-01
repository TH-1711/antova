# Cụm dữ liệu ANTOVA

Mỗi ngày 6 giờ sáng, Vercel lấy dữ liệu từ ba nguồn, làm sạch bằng Python, rồi đẩy gói thầu vào backend. 7 giờ sáng thì gọi backend tạo lời nhắc hạn đóng thầu.

```
Apify (muasamcong) ──► làm sạch gói thầu ──► POST /api/v1/tender-imports
                              │
RSS Báo Đấu thầu ──►  nối tin với gói thầu   ghi ra file
VNPT vnSocial ─────►
```

| Thư mục, file | Là gì |
|---|---|
| `schedules` trong `vercel.json` ở gốc | Lịch. Đến giờ, Vercel chạy một lệnh trong image dựng từ `Dockerfile` |
| `antova_data/run.py` | Lệnh mà lịch gọi, thứ tự các bước, việc thử lại |
| `antova_data/sources/` | Ba nguồn: `apify.py`, `press.py` (crawler tự viết), `vnsocial.py` |
| `antova_data/jobs/` | Làm sạch: `tenders.py`, `mentions.py` |

## Chạy trên Vercel

Đặt các biến này trong Settings, Environment Variables của dự án, rồi deploy lại:

| Biến | Cần cho |
|---|---|
| `ANTOVA_IMPORT_KEY` | Đẩy gói thầu và nhắc hạn. Backend đọc cùng biến này, tạo bằng `openssl rand -hex 32` |
| `ANTOVA_APIFY_TOKEN` | Lấy gói thầu |
| `ANTOVA_VNPT_VNSOCIAL_USERNAME`, `ANTOVA_VNPT_VNSOCIAL_PASSWORD` | Lấy tin vnSocial |

`ANTOVA_BACKEND_URL` do Vercel tự điền. Xem lịch và từng lượt chạy ở Observability, Schedules. Nút **Run Schedule** chạy ngay một lượt, có tính phí Apify nếu đã điền token. Lịch ở bản xem thử (preview) mặc định tắt.

## Chạy trên máy

Điền các biến ở cuối `.env`, theo `.env.example`.

| Lệnh | Làm gì |
|---|---|
| `npm run data:run` | Chạy một lượt ngay, giữ file lại trong volume `lake` |
| `npm run data:test` | Chạy test |

## Cần biết

- **Thiếu khóa thì bỏ qua nguồn đó**, log ghi "bỏ qua". Không có dữ liệu giả thay vào.
- **Bước lỗi được thử lại 2 lần**, cách nhau 15 giây, rồi chạy tiếp các nguồn khác. Riêng Apify không thử lại vì mỗi lần đều tính tiền, có trần 50 gói, 0,5 USD và 180 giây.
- **Mỗi lượt trên Vercel tối đa 300 giây** ở gói miễn phí, và có thể bắt đầu trễ tới 15 phút. Lượt lỗi không được chạy lại. Mỗi lượt chỉ lấy gói đăng từ hôm trước, nên phải bấm Run Schedule ngay trong ngày để bù.
- **Vercel không giữ file giữa các lượt.** Gói thầu đã vào backend thì còn, còn tin tức và gói bị giữ lại thì mất khi lượt chạy kết thúc.
- **Không vượt captcha.** Trang tìm kiếm của muasamcong đòi reCAPTCHA, nên crawler tự viết không đọc trang đó.
- **Gói thiếu dữ liệu bắt buộc**, ví dụ chưa có giá, được giữ ở `silver/tenders_held` kèm lý do và không vào app.
- **Chạy lại an toàn:** gói đã có được cập nhật theo mã, không sinh bản thứ hai, không xóa gói nào.
- **Lĩnh vực** về bốn loại app đang lọc: tên có "phần mềm" là Phần mềm, hàng hóa là Thiết bị, tư vấn và phi tư vấn là Dịch vụ, xây lắp giữ nguyên. Còn lại là "Khác".
- **vnSocial** chỉ lấy nguồn báo chí và bỏ tên người đăng. Chủ đề phải cài trước trên trang vnSocial. Cần tên đăng nhập và mật khẩu riêng, access token của SmartBot và SmartReader không dùng được.
- **Chưa làm:** thu văn bản luật (chưa chọn nguồn) và làm gợi ý (chưa chốt gồm gì, backend chưa có đường nhận).

Chưa dùng Airflow và Spark vì mỗi ngày chỉ có vài chục gói. Nên xem lại khi nạp lịch sử kết quả trúng thầu nhiều năm, hoặc khi có nhiều luồng phụ thuộc nhau.
