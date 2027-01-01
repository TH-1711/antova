# Kế hoạch làm task "Đang làm" bằng nhiều phiên AI

Đối chiếu với `main` tại `df9bee6`. Bản nháp, chờ duyệt. Task lấy từ sheet WBS, người làm: Hiếu.

## Quyết định đã chốt

| Việc | Quyết định |
|---|---|
| Thứ tự | Sửa nền và deploy trước, rồi module 2, rồi module 1 |
| Phạm vi | 11 task đang làm và phần thiếu của M2-03, DEP-03, DEP-06. Chỗ chờ người khác thì giả lập, gắn `TODO` |
| API chấm | `POST /api/v1/score` ở Spring Boot, chờ `POST /v1/score` của ai-service rồi trả ngay |
| Luật repo | Java được gọi ai-service ngoài lớp `job`, không bao giờ trong transaction. Frontend chỉ gọi Spring Boot |
| Đầu vào chấm | Ngưỡng số của yêu cầu và chỉ số năng lực đã xác nhận. Không gọi LLM. Thiếu thì "Chưa rõ" |
| Cổng mô hình | Giữ Claude và SmartBot, không LiteLLM. Claude mặc định `claude-sonnet-5-6` |
| Giới hạn, log | Ước lượng 65k token theo số ký tự. Bảng `ai.llm_log`, không lưu nội dung |
| Vai trò | `ADMIN` tạo công ty. Đăng ký bằng mã mời thì là `STAFF`. `ADMIN` xem lại mã ở trang hồ sơ người dùng |
| `STAFF` | Không thấy mã mời, không thấy "Năng lực công ty" (chặn cả ở API) |
| Hồ sơ (M2-10) | Là `bid` đã có, không tạo bảng hồ sơ riêng |
| Chat (M2-28) | Dùng API hỏi đáp TovaBot đã có |
| Deploy | Vercel và Neon thay cho VM |

## Việc bạn cần làm

1. ~~Sửa database Neon để bản Vercel chạy lại.~~ Xong: `/api/v1/auth/me` trả 401.
2. Báo Thịnh: đợt 1 có sửa `ai-service/app/llm`.
3. Kiểm trên Vercel: bản Preview có dùng chung database với bản chính không. Nếu chung thì tách trước khi push nhánh có migration.
4. Đồng ý cho các phiên cài thư viện trong worktree (`npm run setup`).
5. Mở PR và merge. Máy chưa có `gh`, nên phiên chỉ commit và push, trừ khi bạn cho cài.

## Các đợt

Mỗi đợt chỉ bắt đầu khi đợt trước đã merge. Tối đa 3 phiên cùng lúc.

| Đợt | Phiên | Nhánh | Task | Vùng file chính | Migration |
|---|---|---|---|---|---|
| 0 | N: sửa nền | `fix/nen` | DEP-03 (một phần) | `application.yml`, `config.py`, `ArchitectureTest`, `AGENTS.md` | không |
| 1 | A: chấm | `feat/cham` | M2-04, M2-09, M2-07 | `ai-service` scoring, `aihub`, `AiClient`, `lib/scores*` | 014 |
| 1 | B: vai trò | `feat/vai-tro` | DEP-02, DEP-07 | `account`, `common/security`, `app/`, `AppShell` | 015 |
| 1 | C: cổng mô hình | `feat/cong-mo-hinh` | M2-29 | `ai-service/app/llm` | bảng `ai.*` |
| 2 | D: hồ sơ | `feat/ho-so` | M2-10 | `forecast`, `screens/dossier-*` | 016 |
| 2 | E: năng lực | `feat/nang-luc` | M2-27 | `screens/company-profile`, `lib/capabilities.ts` | không |
| 2 | F: module 1 | `feat/module-1` | M1-08, M1-06 | `screens/tender-*`, màn khẩu vị mới | không |
| 3 | G: chat | `feat/chat-ho-so` | M2-28 | `screens/dossier-board` | không |
| 3 | H: deploy, tài liệu | `docs/deploy` | M2-03, DEP-03, DEP-06 | `docker-compose.yml`, Dockerfile, `README.md`, `.env.example`, `vercel.json` | không |

Chỗ có thể đụng nhau: `ai-service/app/main.py` (A thêm router, C nối database). Ai merge sau thì gộp `main` vào nhánh mình trước.

## Luật chung cho mọi phiên

- Đọc `AGENTS.md`, chọn mẫu theo `golden/README.md`, dùng skill `api-design` hoặc `ui-design`.
- Chỉ sửa vùng file của mình. Cần sửa ngoài vùng thì dừng và báo.
- Mỗi bước chạy `npm run test:arch`. Trước khi báo xong chạy `npm test` và `npm run build`.
- Chỗ giả lập gắn `TODO` và ghi lại trong báo cáo.
- Dùng PostgreSQL ở máy. Không chép biến `ANTOVA_NEON_*` vào worktree.
- Commit và push nhánh của mình. Không push `main`, không merge.

## Đề bài từng phiên

### N: sửa nền
1. `application.yml`: không có `ANTOVA_NEON_DB_PASSWORD` thì dùng `ANTOVA_DB_PASSWORD`.
2. Không sửa migration 013: database Neon đã được sửa bằng tay.
3. `DEFAULT_MODEL` thành `claude-sonnet-5-6`. Kiểm tham số `effort` và `fallbacks` trong `llm/client.py` còn hợp với mô hình này.
4. Nới luật gọi AI: `ArchitectureTest`, `AGENTS.md`, skill `api-design`.

Xong khi: clone mới chạy `npm run setup` và `npm run dev` được; sau khi merge, `/api/v1/auth/me` trên Vercel vẫn trả 401.

### A: chấm
1. Lưu thêm chỉ số, phép so, giá trị, đơn vị của yêu cầu khi trích.
2. `POST /v1/score` dùng `service/scoring.py`. Thêm mức `sua_duoc`, chạy lại phép kiểm phụ thuộc, `rank(features, weights)`, chữ ký `evaluate(rules, facts)` như sheet Input-Output.
3. Ánh xạ chỉ số yêu cầu (`similar_contract_value`) sang mã năng lực (`contract.similar_value`).
4. `POST /api/v1/score`: lấy chỉ số đã xác nhận theo `company_id` trong token, gọi ai-service ngoài transaction.
5. Frontend bỏ dữ liệu mẫu khi API đã có.

Xong khi: xác nhận yêu cầu có ngưỡng số thì bảng hồ sơ hiện Đạt, Không đạt hoặc Chưa rõ từ máy chủ. Yêu cầu bằng chữ và HSMT ngắn ra "Chưa rõ".

### B: vai trò
1. Cột `role` và mã mời của công ty. Tài khoản cũ thành `ADMIN`.
2. Đăng ký: không có mã thì tạo công ty, thành `ADMIN`; có mã thì vào công ty đó, thành `STAFF`. Mã đủ dài, ngẫu nhiên; mã sai trả một lời báo chung.
3. API `/me` trả vai trò; mã mời chỉ trả cho `ADMIN`.
4. Trang hồ sơ người dùng (chưa có), nơi `ADMIN` xem lại mã.
5. Ẩn menu theo vai trò và chặn `STAFF` ghi vào API năng lực.

Xong khi: hai công ty không thấy dữ liệu nhau; `STAFF` gọi thẳng API bị 403.

### C: cổng mô hình
`ai-service/app/llm/gateway.py`: mọi lời gọi LLM đi qua, có thử lại, timeout, giới hạn 65k token ước lượng, ghi `ai.llm_log` (mô hình, token, thời gian, lỗi). Không có database thì ghi log.

### D: hồ sơ
7 trạng thái thật trên `bid` (tên lấy từ `lib/dossiers.ts`), lưu phép kiểm và kết quả chấm, API dưới `/api/v1/bids/{id}`, file ở màn tải hồ sơ gửi lên qua API file năng lực.

### E: năng lực
Màn `/company` thêm upload giấy tờ, nhập và xác nhận chỉ số, dùng API `/api/v1/capabilities/files` và `/facts` đã có.

### F: module 1
Form khẩu vị (lĩnh vực, địa bàn, khoảng giá), danh sách gói bị loại, GO / NO GO. GO dùng "Thêm vào dự thầu" đã có. `/profile`, gói bị loại và điểm chờ M1-03 (Minh), M1-04 (Thịnh) nên giả lập.

### G: chat
Khung chat trong trang hồ sơ, gọi `/api/v1/bids/{bidId}/questions`.

### H: deploy, tài liệu
`docker compose up` chạy đủ database, backend, ai-service, frontend (tải image thì hỏi trước). Giới hạn upload và timeout trên Vercel. README có phần deploy và sơ đồ. `.env.example` đủ biến.
