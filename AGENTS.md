# ANTOVA

Trợ lý AI cho nhà thầu nhỏ và vừa: tìm gói thầu, đọc HSMT, soạn hồ sơ, cảnh báo rủi ro. Đây là bản MVP.

| Thư mục | Là gì |
|---|---|
| `backend/` | Spring Boot 4.2, Java 21. Backend chính: tài khoản, nghiệp vụ, database |
| `frontend/` | React 19, Vite, TypeScript, Tailwind 4. Chia theo screen |
| `ai-service/` | FastAPI nội bộ: ETL, pipeline, trích yêu cầu, embedding, LLM |
| `scripts/` | Các lệnh `npm run` ở thư mục gốc |

## Trước khi viết mã

- Sửa `backend/` hoặc hợp đồng với `ai-service/`: đọc [.agent/skills/api-design/SKILL.md](.agent/skills/api-design/SKILL.md).
- Sửa `frontend/`: đọc [.agent/skills/ui-design/SKILL.md](.agent/skills/ui-design/SKILL.md).

## Luật không được phá

1. Backend đi đúng `controller → service → logic → repo`. Service, logic và repo đều có `@Transactional`.
2. Chỉ Spring Boot ghi bảng nghiệp vụ. FastAPI chỉ được ghi schema `ai`.
3. Chỉ lớp `job` gọi FastAPI, và luôn ngoài transaction.
4. Dữ liệu riêng của công ty phải có `company_id`, lấy từ token, không lấy từ request.
5. Frontend chia theo screen. Phần dùng từ hai screen trở lên nằm trong `components/`.
6. Chỉ dùng mẫu và token có trong repo này, không đọc hay chép từ thư mục bên ngoài.
7. ArchUnit hoặc ESLint báo lỗi thì sửa mã. Không nới luật, không tắt rule, trừ khi người dùng yêu cầu.

## Lệnh

| Lệnh | Khi nào |
|---|---|
| `npm run setup` | Một lần sau khi clone |
| `npm run dev` | Chạy backend và frontend, có hot reload |
| `npm run dev:all` | Như trên, thêm FastAPI |
| `npm run test:arch` | Sau mỗi lần sửa, chạy ArchUnit và ESLint |
| `npm test` | Trước khi báo xong việc |
| `npm run build` | Kiểm tra bản đóng gói |

## Phạm vi MVP

- Có thật: đăng ký, đăng nhập, danh sách và chi tiết gói thầu, luồng trích yêu cầu qua job.
- Giả lập: `ai-service/app/requirements/service.py` luôn trả hai yêu cầu mẫu. Gói thầu là dữ liệu minh họa.
- Token không hết hạn, không có refresh, MFA hay quên mật khẩu. Phải thêm hạn trước khi có người dùng thật.
