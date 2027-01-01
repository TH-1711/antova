# ANTOVA

Trợ lý AI cho nhà thầu nhỏ và vừa: tìm gói thầu, đọc HSMT, soạn hồ sơ, cảnh báo rủi ro. Đây là bản MVP.

| Thư mục | Là gì |
|---|---|
| `backend/` | Spring Boot 4.2, Java 21. Backend chính: tài khoản, nghiệp vụ, database |
| `frontend/` | React 19, Vite, TypeScript, Tailwind 4. Chia theo screen |
| `ai-service/` | FastAPI nội bộ: ETL, pipeline, trích yêu cầu, embedding, LLM |
| `data-pipeline/` | Cron và Python: lấy gói thầu và tin tức mỗi ngày. Lịch nằm trong `vercel.json`, gửi gói thầu qua API của backend |
| `golden/` | Golden ref: mẫu chuẩn theo bốn cấp |
| `scripts/` | Các lệnh `npm run` ở thư mục gốc |

## Trước khi viết mã

- Chọn mẫu theo [golden/README.md](golden/README.md), rồi nêu một dòng: `Theo mẫu: ... Khác mẫu: ... vì ...`.
- Sửa `backend/` hoặc `ai-service/`: đọc [.agent/skills/api-design/SKILL.md](.agent/skills/api-design/SKILL.md).
- Sửa `frontend/`: đọc [.agent/skills/ui-design/SKILL.md](.agent/skills/ui-design/SKILL.md).

## Chia nhỏ việc

Việc chạm từ hai lớp hoặc hơn ba file thì liệt kê các bước trước khi sửa. Mỗi bước:

- Có một mục đích, nói được trong một câu.
- Sửa tối đa khoảng năm file.
- Chạy đạt `npm run test:arch` rồi mới sang bước sau.

Chỉ commit khi người dùng yêu cầu.

## Kích thước mã

| | Nên đạt | Trần |
|---|---|---|
| File | 200 dòng | 400 dòng |
| Hàm, component | 40 dòng | 80 dòng |
| Độ phức tạp của hàm | 8 | 12 |

- Đếm cả dòng trống và chú thích, áp dụng cho cả test và script. Con số nằm ở `scripts/rules/limits.mjs`.
- `test:arch` cảnh báo khi vượt trần. Tách phần mình vừa làm vượt, hoặc nêu lý do giữ lại khi báo xong.
- Tách theo trách nhiệm, không cắt đôi cho đủ số.

## Luật không được phá

1. Backend đi đúng `controller → service → logic → repo`. Service, logic và repo đều có `@Transactional`.
2. Chỉ Spring Boot ghi bảng nghiệp vụ. FastAPI chỉ được ghi schema `ai`.
3. Chỉ lớp `controller` hoặc `job` gọi FastAPI, và luôn ngoài transaction. Frontend chỉ gọi Spring Boot.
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
| `npm run test:arch` | Sau mỗi lần sửa, chạy ArchUnit, ESLint, kiểm tra kích thước mã và golden ref |
| `npm test` | Trước khi báo xong việc |
| `npm run build` | Kiểm tra bản đóng gói |

## Phạm vi MVP

- Có thật: đăng ký, đăng nhập, gói thầu, quản lý dự thầu, năng lực công ty, ca trượt thầu, và luồng AI qua job.
- Hai chế độ AI, chọn bằng `ANTOVA_AI_MODE`: `mock` trả mẫu trong `mock.py` của từng feature, `api` gọi Claude thật. Kết quả luôn kèm `aiMode` để giao diện ghi rõ dữ liệu mẫu.
- Giả lập: gói thầu là dữ liệu minh họa, chưa lấy từ nguồn thật. HSMT nạp bằng chữ, chưa đọc PDF.
- Token không hết hạn, không có refresh, MFA hay quên mật khẩu. Phải thêm hạn trước khi có người dùng thật.
