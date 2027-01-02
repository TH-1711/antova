# Handoff: AI Hub theo từng gói

Viết ngày 02/01/2027, sau khi viết mã bước 1.1. Người dùng hết token nên chuyển sang tài khoản Claude khác trên cùng máy.

## 1. Người dùng yêu cầu gì

Nguyên văn yêu cầu đang làm:

> Sửa và làm tuần tự các đợt, sau các bước của từng đợt thì commit, sau mỗi đợt thì test sơ qua port 9005. RỒi sau khi xong hết thì làm 1 html report cho tôi

Kết quả cần có:

1. Làm đủ 6 đợt, 36 bước trong [ke-hoach-hub-theo-goi.md](ke-hoach-hub-theo-goi.md).
2. Commit sau các bước của từng đợt. Người dùng chưa nói gì về push, PR hay gộp vào `main`.
3. Sau mỗi đợt mở app, thử sơ giao diện ở cổng 9005.
4. Cuối cùng làm một báo cáo HTML, bug ghi vào một file HTML riêng.

Người dùng viết tiếng Việt, trả lời bằng tiếng Việt, câu ngắn.

## 2. Đang ở đâu

| | |
|---|---|
| Thư mục làm việc | `C:\Users\Hieu\Desktop\antova\.claude\worktrees\hub-theo-goi` (git worktree) |
| Nhánh | `feat/hub-theo-goi`, tách từ `main` tại `fcacfb9` |
| Đã commit | `148b0d5`: sửa `solution.md`, viết `sequence.md`, kế hoạch. Sau đó là mã bước 1.1 và file này, xem `git log` |
| Chưa push, chưa PR, chưa gộp | |

Thư mục chính `C:\Users\Hieu\Desktop\antova` đang do phiên khác dùng, nhánh `feat/vnsocial-d1-d3-viec-8`, có file sửa dở. Worktree này tách riêng để hai bên không đụng nhau.

### Bước 1.1: đã viết, đã commit. ArchUnit đạt, migration chạy được trên H2, chưa thử trên PostgreSQL

| File | Nội dung |
|---|---|
| `backend/src/main/resources/db/changes/036-bid-agent.sql` | Bảng `bid_agent`, unique `(bid_id, department_id)`, cột `in_team`. Thư mục `changes/` tự nạp, không cần khai thêm |
| `backend/src/main/java/vn/antova/agents/entity/BidAgent.java` | Entity, nhúng lại `AgentProfile`. Hàm `configure`, `setInTeam` |
| `.../agents/entity/BidOwner.java` | Record chiếu: gói, phòng, người đại diện, còn trong đội không |
| `.../agents/entity/TeamTemplate.java` | Ba mẫu đội FULL, GOODS, SERVICE |
| `.../agents/repo/BidAgentRepo.java` | `findByCompanyIdAndBidId`, `findOwners(companyId)` |

Các bước 1.2 đến 6.5 chưa có dòng mã nào.

### Mốc test trước khi sửa

- Đạt: script test, kiểu dữ liệu frontend, ESLint, kích thước mã.
- Backend: lần đầu lỗi vì Maven daemon khởi động quá hạn khi máy bận, không phải lỗi mã. Chạy lại thì đạt hết, 148 giây.
- FastAPI: chưa chạy.

## 3. Đọc theo thứ tự này

1. `AGENTS.md` và `C:\Users\Hieu\.claude\CLAUDE.md`: luật dự án và luật của người dùng về tải, cài đặt.
2. [ke-hoach-hub-theo-goi.md](ke-hoach-hub-theo-goi.md): nguồn chuẩn. Có bảng "Đã chốt", dữ liệu, API, từng bước kèm file và điều kiện xong. Đọc lại phần của đợt trước khi làm đợt đó.
3. [solution.md](solution.md), [sequence.md](sequence.md).
4. `golden/README.md`. Sửa backend thì thêm `.agent/skills/api-design/SKILL.md`, sửa frontend thì thêm `.agent/skills/ui-design/SKILL.md`.
5. Ghi nhớ: `C:\Users\Hieu\.claude\projects\C--Users-Hieu-Desktop-antova\memory\` (`MEMORY.md` và các file nó trỏ tới). Nằm trên máy, đổi tài khoản vẫn còn.
6. Mockup: `docs/ANTOVA-AI-Hub-Prototype.html`, so sánh: `docs/bao-cao-so-sanh-ai-hub.html`. Không thấy trong worktree thì xem ở thư mục chính.

## 4. Quyết định dễ làm sai

Bảng đầy đủ ở kế hoạch. Mấy điểm người dùng đã đính chính hoặc nhấn mạnh:

- Không có "người phụ trách gói". Bid Manager (`ADMIN`) nắm mọi gói. Mỗi **agent trong mỗi gói** có một người đại diện, phải thuộc phòng đó.
- Mỗi phòng đúng một agent, quyền vẫn theo phòng.
- Người đại diện sửa cấu hình agent của mình trong gói, không đổi được người đại diện, không sửa phòng khác hay gói khác.
- Đổi số liệu chung thì chỉ hiện "Cần xem lại". Người dùng tự bấm chạy lại, kể cả task đã duyệt.
- Mục hồ sơ của task được để trống khi giao. Người làm chọn sau. Tới lúc duyệt còn trống thì 409, phải chọn mục hoặc "Không đưa vào hồ sơ". Riêng việc bắt buộc chọn lúc duyệt là đề xuất của Claude, người dùng chưa xác nhận: nêu lại trong báo cáo.
- Đơn dự thầu do Bid Manager soạn bằng AI có sẵn, giá để trống, không phụ thuộc phòng Pháp chế.
- File kèm câu trả lời không vào hồ sơ. Giá: AI không đọc.
- Gói chưa tạo Hub chạy y như cũ, kể cả cách băm manifest.
- Khung 12 mục hồ sơ chưa được người làm thầu xem. Cứ làm theo khung, nêu rõ điều này trong báo cáo.

## 5. Thiết kế bước 1.2 đến 1.5 (chưa viết mã)

Phần này chưa có trong kế hoạch. Đường dẫn tính từ `backend/src/main/java/vn/antova/`.

### 1.2 Tạo Hub, đọc đội

- Tạo `agents/logic/HubLogic.java`, `agents/service/HubService.java`, `agents/controller/HubController.java`, DTO `HubRequest`, `HubResponse`, `TeamTemplateResponse`, test `HubApiTest.java`.
- `POST /api/v1/hubs` nhận `{bidId, agents: [{departmentId, config?}]}`. `config` là `AgentRequest` có sẵn, trống thì chép mẫu qua `AgentLogic.saved` và `profileOrDefault`. Danh sách rỗng trả 400.
- Thêm `GET /api/v1/hubs/templates` (ngoài bảng API của kế hoạch) để frontend biết mẫu nào gồm phòng nào, không chép lại danh sách.
- Thứ tự kiểm: `BidService.get` (công ty khác: 404), trạng thái khác `PREPARING` trả 409, `DossierLockService.requireUnlocked` trả 409 và giữ khóa dòng bid để hai lệnh tạo chạy lần lượt, đã có dòng `bid_agent` thì 409 `hub_exists`.
- Người đại diện khác phòng: 400. Chép từ mẫu mà người phụ trách của mẫu không thuộc phòng đó thì để trống, trưởng phòng đại diện.
- `GET /api/v1/hubs/{bidId}` trả `{bidId, created, members: [{agent: AgentResponse, inTeam}]}`. Chưa có Hub thì `created=false` và đội lấy từ mẫu, để frontend chỉ có một đường đọc.
- Dùng lại `AgentService.toResponse`, `toProfile` (đổi thành hàm tĩnh trong gói) và `AgentLogic.requireKnown` (tách thành một hàm kiểm cả `AgentProfile`).
- Quyền: thêm `POST /api/v1/hubs` và `DELETE /api/v1/hubs/*/agents/*` vào `common/security/SecurityConfig.java` với `hasRole("ADMIN")`.

### 1.3 Sửa đội

- `PUT /hubs/{bidId}/agents/{departmentId}` nhận `AgentRequest`. Bid Manager thêm hoặc sửa, đặt `inTeam=true`. Người đại diện chỉ sửa dòng của mình, `ownerUserId` khác giá trị đang lưu thì 403.
- `DELETE` chỉ đặt `inTeam=false`. Còn một phòng cuối thì 409.
- Mọi lệnh ghi gọi `requireUnlocked` trước. Test: `HubPolicyTest.java`.

### 1.4 Chạy theo đội của gói (rủi ro nhất)

- `agents/entity/TaskActor.java`: `represents(department)` đang hiểu cho cả công ty. Đổi thành `represents(bidId, department)`: gói có Hub thì dùng người đại diện của gói, trống thì trưởng phòng; gói chưa có Hub thì như cũ.
- Nạp bằng `BidAgentRepo.findOwners` một lần trong `TaskService.actor`. Người đại diện đã chuyển phòng thì không tính nữa. `ownerUserId` có thể null nên không dùng `Collectors.toMap`.
- Sửa theo: `TaskPolicyLogic.canApprove`, `TaskService.representativeEmail` (thêm `bidId`), `TaskWorkflowService`.
- `TaskRunService.agent`: lấy cấu hình trong `bid_agent` nếu gói có Hub. Phòng đã ra khỏi đội vẫn phải tra được tên agent khi ghi kết quả. Danh sách phòng gửi AI và phòng nhận đề xuất chỉ gồm phòng trong đội, cộng phòng của chính task.
- `TaskPlanService.propose`, `TaskService.propose`, `TaskWorkflowService.queue`: phòng không trong đội thì 409 `not_in_team` (với `propose` của AI Manager thì bỏ qua, bước 3.5 mới báo ra).
- Test hai gói, cùng phòng, hai người đại diện.

### 1.5 Danh sách Hub

- `GET /api/v1/hubs` có phân trang như `GET /bids`, gồm mọi gói trừ `SAVED`, kể cả gói chưa có Hub (`created=false`) để bấm tạo.
- Thêm hàm lấy gói đã tham gia ở `BidLogic`, `BidService`, dùng lại `BidRepo.search`.
- Đếm task: một câu `group by` gói, phòng nhận, phòng giao, trạng thái trong `TaskRepo`, rồi lọc theo quyền xem bằng `TaskPolicyLogic`. Kẹt là `FAILED` hoặc `BLOCKED`.

## 6. Chỗ cần xem cho các đợt sau

| Đợt | Xem trước khi sửa |
|---|---|
| 2 | `frontend/src/app/App.tsx` (route AI Hub), `screens/ai-hub/`, `screens/agent-builder/`, `lib/agents.ts`, `lib/agentApi.ts`, `lib/tasks.ts`, `lib/bidStage.ts`, `components/TaskTodo.tsx`, `screens/bid-workspace/WorkspaceBody.tsx`. Hộp thoại mẫu: `components/DeclineDialog.tsx`. `useBidChoice` còn dùng ở TovaBot và risk-radar nên giữ lại |
| 3 | `TaskContextService.build` (chỗ thay năng lực bằng số đã chốt), `RequirementRoutingLogic`, `TaskPlanService` |
| 4 | `TaskStatus.targets()` (`DONE` chưa cho chạy lại), `TaskWorkflowService.rerun`, `frontend` `TaskDecision.tsx` (nút chạy lại chỉ hiện khi kẹt), `BidFileLogic`, ràng buộc `bid_file_one_per_name`, `AiClient.readPdf` |
| 5 | `TaskDossierService` (bảng SECTIONS), `ManifestService`, `DossierService.stage`, `DossierArchiveService`, `RiskScanService.latestDrafts`, `DraftLogic`, `frontend/src/lib/dossierGates.ts`, `screens/dossier-approval/` |
| 6 | `BidFileService`, `BidFileLogic`, `BidFileController`, `DossierArchiveService` |

Số migration: 036 `bid_agent`, 037 `bid_fact`, 038 `task_run`, 039 file trả lời, 040 `dossier_item`, 041 `bid_price_viewer`. VnSocial giữ 033 đến 035.

Bẫy đã gặp: SQL phải chạy cả H2 và PostgreSQL. Test backend kế thừa `ApiTestSupport` hoặc `RoleTestSupport`, không tự ghi `@SpringBootTest`. Module chỉ gọi `service` và `dto` của nhau, `agents` gọi được `aihub` và `forecast`, không ngược lại.

## 7. Lệnh

Chạy từ thư mục worktree, dùng PowerShell. PowerShell 5.1 không có `&&`.

| Lệnh | Khi nào |
|---|---|
| `node scripts/check.mjs arch lint rules` | Sau mỗi bước, tương đương `npm run test:arch` |
| `node scripts/check.mjs be fe scripts rules` và `node scripts/check.mjs ai` | Cuối mỗi đợt |
| `node scripts/check.mjs build` | Cuối mỗi đợt |

`frontend/node_modules` đã chép từ thư mục chính. `ai-service/.venv` trong worktree là môi trường rỗng trỏ sang gói của thư mục chính. Chưa phải tải gì.

Commit mẫu theo lịch sử: `feat(agents): ...`, `docs(agents): ...`, tiếng Việt.

## 8. Mở app để thử

Cổng `127.0.0.1:9005` và `127.0.0.1:8085` đang do app của thư mục chính dùng, không phải phiên này mở. Cách đã định, chưa làm:

1. Tạo database `antova_hub` trong container `antova-db-1` đang chạy (cổng 5434), để migration mới không đụng database `antova`.
2. Backend: `SERVER_ADDRESS=127.0.0.2`, cổng 8085, `SPRING_PROFILES_ACTIVE=dev`, `ANTOVA_NEON_DB_URL=jdbc:postgresql://localhost:5434/antova_hub` kèm `ANTOVA_NEON_DB_USER`, `ANTOVA_NEON_DB_PASSWORD`. Mật khẩu và `ANTOVA_JWT_SECRET` nằm trong `.env` của thư mục chính: cho script tự đọc, không in ra. Cách dựng classpath xem `scripts/dev.mjs`.
3. Frontend: vite ở `127.0.0.2:9005`, config tạm đặt ngoài repo, proxy `/api` sang `http://127.0.0.2:8085` vì `frontend/vite.config.ts` ghi cứng `127.0.0.1:8085`.
4. AI: theo ghi nhớ thì test giao diện không chạy `ai-service`. Dự định viết một máy chủ HTTP giả ở `127.0.0.2:8000` trả gói việc mẫu, trỏ `ANTOVA_AI_URL` vào đó. Ghi rõ trong báo cáo. Chế độ `api` tốn tiền.

Có script chụp ảnh bằng Chrome headless ở `C:\Users\Hieu\AppData\Local\Temp\claude\s\097038717676\scratchpad\cap\` (`cdp.mjs`, `verify.mjs`, `mock-api.mjs`). Thư mục tạm, có thể đã mất.

## 9. Báo cáo cuối

- Một file HTML: đã làm gì theo từng đợt, ảnh khoanh đỏ, kết quả test, luồng nào chưa test và vì sao, khung 12 mục cần người làm thầu xem, nhánh và trạng thái push.
- Một file HTML riêng cho bug: mô tả, bước tái hiện, ảnh, nguyên nhân.
- Chỗ nào giả lập thì có `TODO(<ticket>)` trong mã và ghi vào `.antova-local/mock-agent-hub.md` ở thư mục chính.
- Cập nhật ghi nhớ `ai-hub-theo-goi.md`.

## 10. Chi tiết hơn

Toàn bộ hội thoại cũ: `C:\Users\Hieu\.claude\projects\C--Users-Hieu-Desktop-antova\ea1075cd-1a47-46ad-acab-e7fe05286dad.jsonl`. File lớn, chỉ tìm theo từ khóa khi cần.