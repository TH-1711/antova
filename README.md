# ANTOVA

MVP trợ lý đấu thầu: Spring Boot, React, Tailwind, FastAPI.

## Chạy lần đầu

Cần có Node 22.22 trở lên, JDK 21, Maven (nên dùng `mvnd` cho nhanh), Python 3.12 và Docker Desktop.

```
npm run setup
npm run dev
```

Mở http://127.0.0.1:9005 rồi đăng ký một tài khoản. Backend chạy tại `http://127.0.0.1:8085`. Lần đầu Docker sẽ tải image `pgvector/pgvector:pg17`.

`npm run dev:all` chạy thêm FastAPI, cần khi thử mọi phần có AI: **Trích yêu cầu**, **AI Hub**, **TovaBot**, **Radar Rủi Ro**.

`npm run dev:local` dùng PostgreSQL trong Docker dù `.env` đang trỏ sang Neon. Cần cả AI thì chạy `npm run dev:local -- --ai`.

`npm run seed:tenders` nạp gói thầu trong `data/raw` vào backend đang chạy, cần `ANTOVA_IMPORT_KEY` trong `.env`. Chạy lại chỉ cập nhật theo mã. Chỉ thêm `-- --local` khi backend đang chạy bằng `npm run dev:local`, vì lệnh này không biết backend nối database nào. Database ở máy khác thì phải thêm `-- --db-chung`.

## Hai chế độ AI

| `ANTOVA_AI_MODE` | AI làm gì |
|---|---|
| `mock` (mặc định) | Trả dữ liệu mẫu, không ra mạng, không tốn tiền. Giao diện ghi rõ "Dữ liệu mẫu" |
| `api` | Gọi Claude thật bằng khóa trong `ANTOVA_LLM_API_KEY`. Có tính phí |

Riêng **TovaBot** có thể trả lời bằng VNPT SmartBot, kể cả ở chế độ `mock`: xem [ai-service/README.md](ai-service/README.md).

Đặt trong `.env` rồi chạy lại `npm run dev:all`. Chọn `api` mà thiếu khóa thì FastAPI không khởi động, không tự lùi về mẫu.

Chế độ `api` gửi nội dung HSMT và năng lực công ty tới Anthropic, sau khi che số điện thoại, email, số giấy tờ tùy thân, ngày sinh, mã số thuế và số tài khoản. Giá dự thầu và đơn giá sản phẩm không được gửi. TovaBot chạy bằng SmartBot thì gửi tới VNPT, qua cùng một cửa. Tên người, địa chỉ và các số tiền khác vẫn được gửi. Loại dữ liệu nào được gửi cho việc gì nằm ở [data_routing.yaml](ai-service/app/rules/data_routing.yaml). Ở chế độ này phải nạp HSMT trước, trong trang chi tiết gói thầu. Hiện chỉ nhận chữ (.txt), chưa đọc PDF.

Riêng API đọc PDF: điền khóa `ANTOVA_SMARTREADER_*` thì trang scan được gửi sang VNPT, kể cả ở chế độ `mock`. Xem [api-doc-pdf.md](docs/api-doc-pdf.md).

## Hot reload

- **Frontend:** lưu file là trình duyệt cập nhật.
- **Backend:** lưu file Java thì script biên dịch lại rồi Spring khởi động lại. Biên dịch lỗi thì bản cũ vẫn chạy. Bản dev nằm ở `backend/target-dev`, tách khỏi `target` mà IDE và `npm test` dùng.
- **FastAPI:** Uvicorn tự nạp lại.

## Kiểm tra

- `npm run test:arch`: luật kiến trúc, kích thước mã và golden ref. Cảnh báo không làm lệnh lỗi.
- `npm test`: toàn bộ test, không cần Docker.
- `npm run build`: đóng gói.

## Xử lý sự cố

- **Không tìm thấy JDK 21:** ghi đường dẫn vào `ANTOVA_JAVA_HOME` trong `.env`. JBR 21 đi kèm IntelliJ cũng dùng được.
- **Database chưa chạy:** mở Docker Desktop, chờ sẵn sàng rồi chạy lại.
- **Sai mật khẩu database sau khi xóa `.env`:** mật khẩu mới không khớp dữ liệu cũ. Khôi phục `.env` cũ. Nếu chấp nhận mất dữ liệu dev thì chạy `docker compose down -v`.

- **Báo "AI đang đọc HSMT của gói này":** gói đó đang có một lần trích chạy dở. Tải lại trang để theo dõi. Lần trích bị treo thì sau 5 phút sẽ chạy lại được.

## Tài liệu

| Cần biết | Đọc |
|---|---|
| Luật chung, phạm vi MVP | [AGENTS.md](AGENTS.md) |
| Mẫu chuẩn để viết mã mới | [golden/README.md](golden/README.md) |
| REST API, hợp đồng giữa hai dịch vụ | [api-design](.agent/skills/api-design/SKILL.md) |
| Backend Spring Boot | [spring-boot.md](.agent/skills/api-design/references/spring-boot.md) |
| Phase 1 gồm gì, đạt tới đâu | [docs/phase-1.md](docs/phase-1.md) |
| TovaBot đúng tới đâu, giới hạn gì | [docs/gioi-han-tovabot.md](docs/gioi-han-tovabot.md) |
| Trích yêu cầu từ HSMT dạng PDF bằng dòng lệnh | [ai-service/README.md](ai-service/README.md) |
| AI service FastAPI | [fastapi.md](.agent/skills/api-design/references/fastapi.md) |
| Giao diện | [ui-design](.agent/skills/ui-design/SKILL.md) |
| Đọc PDF thành từng trang, cài phần đọc bản scan | [api-doc-pdf.md](docs/api-doc-pdf.md) |
| Skill cho agent và nguồn tham khảo | [.agent/README.md](.agent/README.md) |
