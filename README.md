# ANTOVA

MVP trợ lý đấu thầu: Spring Boot, React, Tailwind, FastAPI.

## Chạy lần đầu

Cần có Node 22.22 trở lên, JDK 21, Maven (nên dùng `mvnd` cho nhanh), Python 3.12 và Docker Desktop.

```
npm run setup
npm run dev
```

Mở http://127.0.0.1:5173 rồi đăng ký một tài khoản. Lần đầu Docker sẽ tải image `pgvector/pgvector:pg17`.

`npm run dev:all` chạy thêm FastAPI, cần khi thử nút **Trích yêu cầu**.

## Hot reload

- **Frontend:** lưu file là trình duyệt cập nhật.
- **Backend:** lưu file Java thì script biên dịch lại rồi Spring khởi động lại. Biên dịch lỗi thì bản cũ vẫn chạy. Bản dev nằm ở `backend/target-dev`, tách khỏi `target` mà IDE và `npm test` dùng.
- **FastAPI:** Uvicorn tự nạp lại.

## Kiểm tra

- `npm run test:arch`: chỉ luật kiến trúc.
- `npm test`: toàn bộ test, không cần Docker.
- `npm run build`: đóng gói.

## Xử lý sự cố

- **Không tìm thấy JDK 21:** ghi đường dẫn vào `ANTOVA_JAVA_HOME` trong `.env`. JBR 21 đi kèm IntelliJ cũng dùng được.
- **Database chưa chạy:** mở Docker Desktop, chờ sẵn sàng rồi chạy lại.
- **Sai mật khẩu database sau khi xóa `.env`:** mật khẩu mới không khớp dữ liệu cũ. Khôi phục `.env` cũ. Nếu chấp nhận mất dữ liệu dev thì chạy `docker compose down -v`.

Quy ước viết mã: [AGENTS.md](AGENTS.md).
