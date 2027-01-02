# Kế hoạch code: AI Hub theo phòng ban

Theo thiết kế ở [solution.md](solution.md). Phác thảo đã duyệt ngày 02/01/2027. Chưa sửa mã.

## Quyết định kỹ thuật

- **Module mới `vn.antova.agents`** (phòng ban, agent, task, thảo luận). Không đặt trong `aihub` để tránh vòng phụ thuộc với `riskradar`. Thêm tên module vào luật `moduleChiCoLopQuyDinh`.
- **Backend giữ trạng thái task.** `ai-service` thêm một endpoint không lưu trạng thái: nhận cấu hình agent và ngữ cảnh, trả gói việc (checklist, bản nháp, căn cứ, thứ còn thiếu, task đề xuất).
- **Không dùng `/v1/agent-runs`** đang có: nó cố định 4 agent và mỗi gói một lượt, không khớp task giao lẻ. Giữ nguyên mã đó, dùng lại phần kiểm (`guardrail`, `grounding`). Cần báo Thịnh.
- Gửi mail là một interface, bản hiện có chỉ ghi log và có `TODO`.
- Migration bắt đầu từ `025`.

Theo mẫu: [aihub](../../backend/src/main/java/vn/antova/aihub/) và luồng trích yêu cầu trong [golden](../../golden/README.md). Khác mẫu: trạng thái task chờ người nhiều giờ nên không kế thừa `BidRun`.

## Các bước

Mỗi bước chạy đạt `npm run test:arch` mới sang bước sau. Dừng sau đợt nào thì app vẫn chạy được.

### Đợt 1: Phân quyền và phòng ban

| Bước | Việc | Phần chính | Xong khi |
|---|---|---|---|
| 1 | Bảng phòng ban, 8 phòng mẫu, thêm vai trưởng phòng và phòng của người dùng | `025`, `Role`, `AppUser`, entity và repo phòng ban | Tài khoản cũ vẫn đăng nhập được |
| 2 | Vai và phòng lấy từ token | `TokenIssuer`, `CurrentUser`, `SecurityConfig` | Gọi sai quyền nhận 403, công ty khác nhận 404 |
| 3 | API quản lý phòng, gán người và vai | logic, service, controller, `ApiTest` | Chỉ admin làm được |
| 4 | Màn gán phòng và vai | `api.ts`, screen mới, menu theo vai | Xem ở 390px và 1440px |

### Đợt 2: Agent và task

| Bước | Việc | Phần chính | Xong khi |
|---|---|---|---|
| 5 | Bảng cấu hình agent, mỗi phòng một agent | `026`, entity, repo, logic | Có sẵn 8 agent |
| 6 | API đọc, sửa agent theo quyền | service, controller, test | Trưởng phòng chỉ sửa agent phòng mình |
| 7 | Bảng task, thảo luận, trạng thái | `027`, entity, repo, logic | Chuyển trạng thái sai trả 409 |
| 8 | Đề xuất, duyệt gửi, đóng, trả lại | service, controller, test quyền | Người giao mới duyệt được. Giới hạn 2 tầng, 3 task con, không giao ngược |
| 9 | Interface gửi mail, bản giả lập | `agents`, test | Gửi task thì có lời gọi mail |

### Đợt 3: AI chuẩn bị gói việc

| Bước | Việc | Phần chính | Xong khi |
|---|---|---|---|
| 10 | Endpoint gói việc, chế độ `mock` có `TODO` | `ai-service` router, service, schemas, mock, test | Trả đúng dạng, có `aiMode` |
| 11 | Chế độ `api`: workflow, tool theo cấu hình, kiểm căn cứ, lọc giá | prompts, service, test | Câu trích bịa bị loại, giá không vào mô hình |
| 12 | Job chạy nền sau khi task được gửi | `AiClient`, job, logic | Lỗi thì task sang Lỗi, chạy lại được |
| 13 | AI Manager đề xuất task từ yêu cầu HSMT | service, endpoint, test | Đề xuất nằm chờ, chưa gửi |
| 14 | Kết quả đã duyệt ghi vào `draft` | `agents`, `aihub`, test | Cổng 3, 4, khóa hồ sơ và zip chạy như cũ |

### Đợt 4: Giao diện Hub

| Bước | Việc | Phần chính | Xong khi |
|---|---|---|---|
| 15 | Token màu phòng ban, icon mới, thẻ agent | `tokens.css`, `Icon`, component | Đạt tương phản 4.5:1 |
| 16 | Trang Hub: sơ đồ, cảnh báo, việc cần xử lý | `screens/ai-hub/` | Hỏi lại khi có agent đang chạy. Đủ trạng thái tải, trống, lỗi |
| 17 | Chi tiết task: gói việc, thảo luận, duyệt | screen mới | Đi hết bằng bàn phím |
| 18 | Builder `/ai-hub/agents` | screen mới | Lưu và đọc lại đúng cấu hình |
| 19 | Bỏ ba mục soạn tay, sửa test giao diện | `screens/ai-hub/`, `lib/agents.ts` | `npm test` đạt |

### Đợt 5: Hỏi phòng ban

| Bước | Việc | Phần chính | Xong khi |
|---|---|---|---|
| 20 | Kho nghiệp vụ: tải, duyệt, phiên bản, hết hiệu lực | `028`, backend | Chỉ bản đã duyệt được đọc |
| 21 | Lọc dữ liệu theo phòng và công tắc chia sẻ | backend, test | Nhân viên phòng khác không lấy được dữ liệu kín |
| 22 | Trả lời có dẫn nguồn, không có căn cứ thì nói không | `ai-service`, test | Câu trích không khớp thì bỏ câu trả lời |
| 23 | Màn chat, soạn task từ cuộc trò chuyện | screen mới | Nhân viên chỉ đề xuất được |
| 24 | Bộ câu hỏi kiểm thử, gồm câu gài | `ai-service/tests` | 0 lần lộ dữ liệu trên bộ này |

## Lưu ý trước khi code

- Cây làm việc đang có thay đổi chưa commit không thuộc phần này: `tokens.css`, `AuthCard.tsx`, `index.html`, logo, `golden/frontend.md`. Bước 15 đụng `tokens.css`, cần chờ phần đó xong hoặc thống nhất.
- Đang ở `main`: tạo nhánh trước khi sửa. Chỉ commit khi được yêu cầu.
- Chưa bàn: tài khoản `STAFF` đang có được gán vào phòng nào. Đề xuất: để trống phòng, admin gán ở bước 4, chưa gán thì không thấy task nào.
