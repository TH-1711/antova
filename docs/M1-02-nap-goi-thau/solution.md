# M1-02: Làm sạch, khử trùng, nạp gói thầu

## Bài toán

- Vào: `data/raw/IB*.json` (M2-01C), 60 gói lấy một lần từ muasamcong ngày 01/01/2027.
- Ra: ít nhất 50 gói trong bảng `tender`, không trùng mã; lệnh nạp chạy lại được; app hiện và lọc được.

## Cách dùng

```
npm run dev              # backend đọc ANTOVA_IMPORT_KEY trong .env
npm run seed:tenders     # đọc data/raw, làm sạch, gửi vào backend
```

Tham số: `--dir <thư mục>`, `--local`, `--db-chung`.

- `.env` trỏ database ở máy khác (Neon) thì lệnh dừng. Muốn nạp vào đó phải thêm `--db-chung`.
- `--local` chỉ dùng khi backend đang chạy bằng `npm run dev:local`.
- `.env` tạo trước task này chưa có `ANTOVA_IMPORT_KEY`: phải tự thêm (ít nhất 32 byte) rồi khởi động lại backend.

Lệnh không biết backend đang chạy nối vào database nào, nó chỉ đọc biến môi trường và `.env` của mình.

## Cách làm và vì sao

- Dùng lại `POST /api/v1/tender-imports` của nhánh `feat/data-pipeline` (commit `729f050`, của Thịnh). Giữ đúng luật "chỉ Spring Boot ghi bảng nghiệp vụ".
- Làm sạch ở `scripts/tenders/clean.mjs`, là hàm thuần nên test được không cần backend.
- Không lấy `data-pipeline/` (Airflow, Spark, Apify). Actor Apify đi vòng reCAPTCHA của muasamcong nên không dùng.
- Không thêm changeset Liquibase: nạp dữ liệu thật bằng lệnh, không đưa vào migration, để database của test và của demo không đổi.
- Không cho Spring Boot tự đọc thư mục lúc khởi động: sẽ trùng việc với API đã có.

## Quy tắc làm sạch

| Trường app | Lấy từ | Quy tắc |
|---|---|---|
| `code` | `tender_id` | Viết hoa. Thiếu hoặc quá 30 ký tự thì loại |
| `name` | `title` | Bắt buộc, cắt ở 500 |
| `investor` | `buyer` | Bắt buộc, cắt ở 300 |
| `category` | `field` | `phan_mem`, `xay_lap`, `thiet_bi`, `dich_vu` thành nhãn tiếng Việt; còn lại là "Khác" |
| `province` | `province` | Các dạng "Hồ Chí Minh" thành "TP. Hồ Chí Minh"; bỏ tiền tố "Tỉnh", "Thành phố". Quá 100 ký tự thì loại |
| `estimatedPrice` | `price_vnd` | Số lớn hơn 0 và nhỏ hơn 1e18 |
| `closingAt` | `deadline` | Ngày có thật và có múi giờ |

Chuỗi được chuẩn hóa NFC và gộp khoảng trắng. Trùng mã thì giữ bản có `fetched_at` mới nhất.

## Endpoint, bảng, phân quyền

- `POST /api/v1/tender-imports`, header `X-Import-Key`, tối đa 500 gói một lần (lệnh gửi 200). Để trống `ANTOVA_IMPORT_KEY` thì API đóng. Token người dùng không vào được.
- Bảng `tender`, dùng chung mọi công ty nên không có `company_id`.
- Gói trùng mã bị ghi đè `name`, `investor`, `category`, `province`, `estimatedPrice`, `closingAt`. ID giữ nguyên, không xóa gói nào. Dữ liệu cũ nạp sau vẫn đè bản mới hơn, vì không so `fetched_at` với database.

## Kiểm thử

- `scripts/tenders/clean.test.mjs`, `scripts/seed-tenders.test.mjs`: chạy bằng `node --test`, đã nằm trong `npm test`.
- `backend/src/test/java/vn/antova/TenderImportTest.java`: chạy trên H2.
- `npm test` bỏ `ANTOVA_IMPORT_KEY` và `SPRING_DATASOURCE_*` khỏi môi trường để không chạy vào database thật.
- Lỗi có sẵn, không thuộc task: `ai-service/tests/scenarios/test_crash_whole_team.py` dùng `signal.SIGKILL` nên không chạy được trên Windows.

## Chưa làm, chưa kiểm được

- Đã chạy thử trên database H2 trong bộ nhớ (02/01/2027): lần một thêm 60, lần hai thêm 0 và cập nhật 60; app hiện 65 gói (60 gói thật, 5 gói demo), lọc "Khác" ra 4 gói.
- Đã nạp vào Neon dùng chung (02/01/2027): trước đó 5 gói, sau đó 65 gói, 65 mã khác nhau; lần hai không thêm dòng nào, không áp changeset mới. Muốn gỡ thì xóa theo các mã trong `data/raw`, khi chưa có hồ sơ dự thầu trỏ tới.
- Không nạp file HSMT, không lưu `source_url` và `fetched_at` (bảng chưa có cột).
- Không có job cào lại mỗi 6 giờ. 60 gói đóng thầu từ 07/01 đến 22/01/2027.
- API nhập không xóa được. Muốn gỡ gói phải chạy SQL.
