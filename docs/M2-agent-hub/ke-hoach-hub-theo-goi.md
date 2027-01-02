# Kế hoạch: AI Hub theo từng gói

Đã duyệt ngày 02/01/2027. Tiến độ: xem [handoff.md](handoff.md). Lập trên `main` tại `fcacfb9`.

Nguồn: [mockup](../ANTOVA-AI-Hub-Prototype.html), [báo cáo so sánh](../bao-cao-so-sanh-ai-hub.html), 18 câu đã chốt. Bản này nối tiếp [plan.md](plan.md), là kế hoạch của phần đã làm xong.

## Kết quả cần đạt

Mỗi gói đã tham gia có một Hub riêng: đội agent riêng, cấu hình riêng, người đại diện riêng, bộ hồ sơ riêng.

1. Bid Manager mở danh sách Hub, thấy mọi gói và chỗ đang kẹt.
2. Tạo Hub: chọn gói, chọn mẫu đội, chỉnh cấu hình, chọn người đại diện của từng agent.
3. Chốt số liệu chung, xem lại các task, gửi một lần. Tối đa 4 agent chạy cùng lúc, còn lại xếp hàng.
4. Agent thiếu thông tin thì hỏi. Phòng trả lời bằng chữ hoặc kèm file.
5. Bid Manager duyệt kết quả từng agent.
6. Bid Manager duyệt cả bộ, khóa, tải về.

## Đã chốt

| Chủ đề | Quyết định |
|---|---|
| Agent | Mỗi phòng đúng một agent. Vẫn thuộc phòng ban, quyền vẫn theo phòng ban |
| Cấu hình | Màn `/ai-hub/agents` thành thư viện mẫu. Tạo Hub thì chép ra bản riêng, sửa mẫu không đổi Hub đang chạy |
| Người đại diện | Mỗi agent trong mỗi gói có một người, phải thuộc phòng đó. Gói khác có thể là người khác |
| Bid Manager | Nắm mọi gói. Chọn phòng tham gia, chọn người đại diện, gửi task, duyệt kết quả. Không có "người phụ trách gói" |
| Người đại diện được làm gì | Sửa cấu hình agent của mình trong gói đó, nhận thông báo |
| Người khác trong phòng | Vẫn trả lời agent và sửa nháp được. Lịch sử ghi ai làm |
| Số liệu chung | Bản gọn: AI chỉ nhận các mục đã chốt cho gói. Lệch số thì cảnh báo, không tự chạy lại |
| Sửa đội sau khi chạy | Được, áp dụng từ lần chạy sau. Mỗi lần chạy lưu cấu hình và kết quả |
| Bộ hồ sơ | Khung 12 mục, thêm bớt theo gói |
| Giá | Tải file lên, AI không đọc. Quyền xem theo từng gói. Không có quyền thì vẫn tải được bộ hồ sơ, thiếu bảng giá và có ghi chú |
| Kết thúc | Khóa và tải về. Không thêm trạng thái bàn giao |
| Gói đang làm dở, chưa có Hub | Chạy tiếp như cũ với cấu hình mẫu và 3 mục cũ, tới khi Bid Manager bấm tạo Hub |
| Đổi số liệu sau khi agent đã chạy | Task chạy bằng số cũ có dấu "Cần xem lại". Người dùng tự bấm chạy lại, kể cả task đã duyệt |
| File gửi kèm câu trả lời | Không vào bộ hồ sơ. Chỉ người xem được task mới tải được. Muốn nộp thì tải vào mục hồ sơ |
| Chưa chốt số liệu | Không gửi được task. Chốt bảng trống thì được, sau khi xác nhận |
| Đơn dự thầu | Bid Manager soạn bằng AI có sẵn, không phụ thuộc Pháp chế |
| Mục hồ sơ của task | Mỗi task soạn tối đa một mục. Được để trống khi giao, người làm task chọn sau |

## Mục hồ sơ của task

Người giao có thể chưa biết bài này thuộc mục nào, nên ô này không bắt buộc khi giao.

| Lúc nào | Ai chọn | Quy tắc |
|---|---|---|
| Giao task | Hệ thống điền sẵn mục của phòng nhận, người giao sửa được | Được để trống |
| Đang làm | Người của phòng nhận, hoặc người giao | Chọn hay đổi được. Lịch sử ghi ai đổi |
| Duyệt kết quả | Người duyệt | Còn trống thì phải chọn một mục, hoặc chọn "Không đưa vào hồ sơ" |
| Đã duyệt | Bid Manager | Đổi được khi hồ sơ chưa khóa. Bài chuyển hẳn sang mục mới |

- Để trống không chặn agent chạy, chỉ chặn bước duyệt. Nhờ vậy không có bài đã duyệt mà lặng lẽ thiếu trong hồ sơ.
- Hai task cùng một mục thì ghép thành một bản, như cách ghép các phòng hiện nay.
- Task con luôn để trống, vì kết quả của nó là đầu vào của task cha.

## Khi một phòng không có trong đội

Màn kiểm tra liệt kê mục và yêu cầu HSMT chưa có ai nhận. Với từng mục, Bid Manager chọn một cách:

| Cách | Kết quả |
|---|---|
| Giao phòng khác trong đội | Phòng đó có thêm một task. Agent vẫn chỉ đọc dữ liệu phòng mình được đọc |
| Tải file có sẵn lên | Mục đủ khi có file, không cần agent |
| Bỏ mục | Phải ghi lý do |

Mục bắt buộc chưa chọn cách nào thì vẫn gửi được các task khác, nhưng không khóa được hồ sơ. Hiện nay [TaskPlanService](../../backend/src/main/java/vn/antova/agents/service/TaskPlanService.java) bỏ qua yêu cầu của phòng đã tắt mà không báo.

## Dữ liệu

Năm bảng mới, đúng như chi phí đã báo. Bảng nào cũng có `company_id`.

| Bảng | Giữ gì | Module | Đợt |
|---|---|---|---|
| `bid_agent` | Gói, phòng, bản chép cấu hình, người đại diện, còn trong đội không. Mỗi gói mỗi phòng một dòng | `agents` | 1 |
| `bid_fact` | Số liệu đã chốt: loại, tên, giá trị, lấy từ mục năng lực nào (trống là nhập tay), phiên bản bảng | `agents` | 3 |
| `task_run` | Mỗi lần chạy: số thứ tự, cấu hình đã dùng, phiên bản số liệu, kết quả, ai làm (AI hay người) | `agents` | 4 |
| `dossier_item` | Mục hồ sơ của gói: tên, thứ tự, kiểu (chữ, file, giá), phòng soạn, bắt buộc không | `aihub` | 5 |
| `bid_price_viewer` | Gói và người được xem giá | `forecast` | 6 |

Cột thêm vào bảng cũ: `bid_file.purpose` và `task_message.file_id` (đợt 4), `dossier_item_id` ở `task`, `draft` và `bid_file` (đợt 5).

- **Số migration bắt đầu từ 036.** VnSocial đã giữ 033 đến 035, xem [hop-dong-d2-d5.md](../vnsocial/hop-dong-d2-d5.md). Kiểm lại ngay trước khi gộp.
- `bid_fact` chép giá trị, không chỉ trỏ tới kho năng lực. Kho đổi sau đó thì số của gói không tự đổi.
- `agents` được gọi `aihub` và `forecast`, không được ngược lại. Vì vậy danh mục hồ sơ ở `aihub`, quyền xem giá ở `forecast`, cạnh `bid_file`.
- `draft.kind` giữ bốn giá trị cũ làm nhóm, `dossier_item_id` mới chỉ đúng mục. Nhờ vậy không đổi hợp đồng với `ai-service`.

### Khung 12 mục

Lấy từ [tong-hop-dau-thau.html](../tong-hop-dau-thau.html) và các HSMT trong `seed/hsmt`. Chưa đối chiếu được với văn bản luật, nên **cần người làm thầu xem lại trước đợt 5**.

| # | Mục | Kiểu | Ai lo | Khi nào có |
|---|---|---|---|---|
| 1 | Đơn dự thầu và cam kết | Chữ | Bid Manager | Luôn có |
| 2 | Bảo đảm dự thầu | File | Tài chính | Từ 50 triệu. Dưới mức đó thì cam kết trong đơn |
| 3 | Hồ sơ pháp lý, chứng nhận | Chữ và file | Pháp chế | Luôn có |
| 4 | Năng lực tài chính | Chữ và file | Tài chính | Luôn có |
| 5 | Hợp đồng tương tự | Chữ và file | Kinh doanh | Luôn có |
| 6 | Nhân sự chủ chốt | Chữ và file | Nhân sự | HSMT yêu cầu |
| 7 | Thiết bị | Chữ và file | Kho thiết bị | HSMT yêu cầu |
| 8 | Tài liệu của hãng | Chữ và file | Mua hàng | Gói có hàng hóa, bản quyền |
| 9 | Đề xuất kỹ thuật, bảng đáp ứng | Chữ | Kỹ thuật | Luôn có |
| 10 | Tiến độ thực hiện | Chữ | Quản lý dự án | Luôn có |
| 11 | Bảng giá | Giá | Người có quyền xem giá | Luôn có |
| 12 | Thỏa thuận liên danh | File | Pháp chế | Khi liên danh |

### Ba mẫu đội

Danh sách nằm trong mã, chưa cho tự tạo mẫu.

| Mẫu | Phòng tham gia |
|---|---|
| ICT/SI đầy đủ | Cả 8 phòng |
| Mua sắm hàng hóa | Không có Nhân sự |
| Dịch vụ kỹ thuật | Không có Tài chính |

Cả ba mẫu đều có thể thiếu người soạn cho một mục, nhất là khi Bid Manager bỏ bớt phòng. Ví dụ mẫu Dịch vụ kỹ thuật không có ai soạn Năng lực tài chính. Xử lý theo phần "Khi một phòng không có trong đội".

## API

| Đường | Việc | Ai |
|---|---|---|
| `GET /api/v1/hubs` | Danh sách Hub, kèm số task theo trạng thái và số chỗ kẹt | Ai cũng được, chỉ đếm task mình xem được |
| `POST /api/v1/hubs` | Tạo Hub: gói, mẫu đội, cấu hình, người đại diện | Bid Manager |
| `GET /api/v1/hubs/{bidId}` | Đội của gói | Ai cũng được |
| `PUT /api/v1/hubs/{bidId}/agents/{departmentId}` | Sửa agent, thêm phòng vào đội | Bid Manager. Người đại diện chỉ sửa cấu hình của mình |
| `DELETE /api/v1/hubs/{bidId}/agents/{departmentId}` | Cho phòng ra khỏi đội, giữ task cũ | Bid Manager |
| `GET`, `PUT /api/v1/hubs/{bidId}/facts` | Đọc, chốt số liệu chung | Đọc: người trong đội. Chốt: Bid Manager |
| `POST /api/v1/hubs/{bidId}/dispatches` | Gửi cả loạt task, trả `202` | Bid Manager |
| `GET /api/v1/tasks/{id}/runs` | Các lần chạy | Người xem được task |
| `PATCH /api/v1/tasks/{id}` | Chọn mục hồ sơ của task | Người giao, người của phòng nhận |
| `POST /api/v1/tasks/{id}/answers` | Trả lời kèm file | Người của phòng nhận |
| `GET`, `POST /api/v1/bids/{bidId}/dossier-items` | Danh mục hồ sơ | Đọc: ai cũng được. Thêm: Bid Manager |
| `PATCH`, `DELETE /api/v1/bids/{bidId}/dossier-items/{id}` | Sửa, bỏ mục | Bid Manager |
| `GET`, `PUT /api/v1/bids/{bidId}/price-viewers` | Người được xem giá | Bid Manager |

Gói đang khóa hồ sơ thì mọi lệnh ghi ở trên trả 409, dùng [DossierLockService](../../backend/src/main/java/vn/antova/forecast/service/DossierLockService.java). Gói của công ty khác trả 404.

## Các đợt

Sáu đợt, 36 bước. Mỗi bước chạy đạt `npm run test:arch` mới sang bước sau. Hết mỗi đợt chạy `npm test` và `npm run build`. Dừng sau đợt nào thì app vẫn dùng được.

Theo mẫu: [golden/README.md](../../golden/README.md), luồng xuyên suốt. Khác mẫu: chưa thấy chỗ nào cần khác, từng bước nêu lại trước khi viết mã.

### Đợt 1: Đội theo gói (backend)

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 1.1 | Bảng `bid_agent`, ba mẫu đội | `036-bid-agent.sql`, `BidAgent.java`, `BidAgentRepo.java`, `TeamTemplate.java` (mới) | Migration chạy trên cả H2 và PostgreSQL |
| 1.2 | Tạo Hub và đọc đội. Cấu hình chép từ [AgentLogic](../../backend/src/main/java/vn/antova/agents/logic/AgentLogic.java) | `HubLogic.java`, `HubService.java`, `HubController.java`, DTO, `HubApiTest.java` (mới) | Gói chưa quyết định tham gia trả 409. Tạo lần hai trả 409. Người đại diện khác phòng trả 400. Sửa mẫu không đổi Hub |
| 1.3 | Sửa đội theo quyền | `HubLogic.java`, `HubService.java`, `HubController.java`, `HubPolicyTest.java` (mới) | Người đại diện sửa được cấu hình của mình, không đổi được người đại diện, không sửa được phòng khác hay gói khác |
| 1.4 | Chạy, duyệt và báo tin theo đội của gói | [TaskRunService](../../backend/src/main/java/vn/antova/agents/service/TaskRunService.java), [TaskService](../../backend/src/main/java/vn/antova/agents/service/TaskService.java), [TaskPlanService](../../backend/src/main/java/vn/antova/agents/service/TaskPlanService.java), [TaskWorkflowService](../../backend/src/main/java/vn/antova/agents/service/TaskWorkflowService.java), test | Hai gói, cùng một phòng, hai người đại diện: mỗi người chỉ đại diện ở gói của mình. Chỉ phòng trong đội được đề xuất task. Gói chưa có Hub chạy như cũ |
| 1.5 | Danh sách Hub kèm số đếm | `HubController.java`, `HubService.java`, [TaskRepo](../../backend/src/main/java/vn/antova/agents/repo/TaskRepo.java), test | Đếm bằng một câu truy vấn gom nhóm, không lặp theo gói |

Bước 1.4 rủi ro nhất: [TaskActor](../../backend/src/main/java/vn/antova/agents/entity/TaskActor.java) đang hiểu "đại diện phòng" cho cả công ty, nay phải hiểu theo từng gói. Sửa sai thì người này duyệt được task của gói khác.

### Đợt 2: Danh sách Hub, chi tiết và tạo Hub (giao diện)

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 2.1 | Màn danh sách ở `/ai-hub` | `lib/hubs.ts`, `screens/hub-list/` (mới), [App.tsx](../../frontend/src/app/App.tsx) | Đủ trạng thái tải, trống, lỗi |
| 2.2 | Chi tiết chuyển sang `/ai-hub/:bidId`, link cũ `?bid=` tự chuyển | [AiHubScreen](../../frontend/src/screens/ai-hub/AiHubScreen.tsx), [Office](../../frontend/src/screens/ai-hub/Office.tsx), [DocumentList](../../frontend/src/screens/ai-hub/DocumentList.tsx), [DraftBoard](../../frontend/src/screens/ai-hub/DraftBoard.tsx), [DraftSection](../../frontend/src/screens/ai-hub/DraftSection.tsx) | Mọi link trong màn đi đúng. Hết cảnh chọn nhầm gói chưa quyết định |
| 2.3 | Một cách đếm chỗ kẹt cho cả app, sửa link còn lại | [bidStage.ts](../../frontend/src/lib/bidStage.ts), [BidManagementScreen](../../frontend/src/screens/bid-management/BidManagementScreen.tsx), [PortfolioTable](../../frontend/src/screens/bid-management/PortfolioTable.tsx), [WorkspaceBody](../../frontend/src/screens/bid-workspace/WorkspaceBody.tsx), [TaskTodo](../../frontend/src/components/TaskTodo.tsx) | Quản lý dự thầu và AI Hub ra cùng một số. Chỗ kẹt là task Lỗi hoặc Đang kẹt |
| 2.4 | Đưa form cấu hình agent vào phần dùng chung | `components/agent-form/` (mới), chuyển từ [agent-builder](../../frontend/src/screens/agent-builder/) | Màn thư viện mẫu chạy như trước, chỉ đổi tên và lời dẫn |
| 2.5 | Màn tạo Hub: gói, mẫu đội, cấu hình, người đại diện | `screens/hub-setup/` (mới), `lib/hubs.ts` | Ô người đại diện chỉ hiện người của phòng đó. Đi hết bằng bàn phím |
| 2.6 | Tab Đội agent trong chi tiết Hub | `screens/ai-hub/TeamTab.tsx` (mới), [AiHubScreen](../../frontend/src/screens/ai-hub/AiHubScreen.tsx) | Ghi rõ "áp dụng từ lần chạy sau" |

Nút "Thêm domain riêng" của mockup dẫn sang màn phòng ban.

### Đợt 3: Số liệu chung và gửi cả loạt

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 3.1 | Bảng `bid_fact` | `037-bid-fact.sql`, `BidFact.java`, `BidFactRepo.java`, `BidFactLogic.java` (mới) | Mỗi lần chốt tăng phiên bản |
| 3.2 | API đọc và chốt | `HubFactController.java`, `HubFactService.java`, DTO, `HubFactTest.java` (mới) | Mục nhập tay phải chọn một trong 5 loại năng lực có sẵn. Công ty khác nhận 404 |
| 3.3 | AI chỉ nhận số đã chốt | [TaskContextService](../../backend/src/main/java/vn/antova/agents/service/TaskContextService.java), test | Mục không chốt không có trong dữ liệu gửi AI. Hỏi phòng ban và quét rủi ro không đổi |
| 3.4 | Gửi cả loạt | `TaskBatchService.java` (mới), `HubController.java`, test | Bấm hai lần không chạy hai lần. Một task không thuộc gói thì không gửi task nào. Chưa chốt số liệu trả 409 |
| 3.5 | Yêu cầu của phòng vắng mặt | [TaskPlanService](../../backend/src/main/java/vn/antova/agents/service/TaskPlanService.java), DTO, [TaskPlanTest](../../backend/src/test/java/vn/antova/TaskPlanTest.java) | Đội không có Pháp chế: các yêu cầu pháp lý được trả về là chưa ai nhận, không bị mất. Bid Manager giao được cho phòng khác |
| 3.6 | Bid Manager soạn Đơn dự thầu | [DraftSection](../../frontend/src/screens/ai-hub/DraftSection.tsx), [lib/aiHub.ts](../../frontend/src/lib/aiHub.ts), [drafts/prompts.py](../../ai-service/app/drafts/prompts.py), [TaskDossierService](../../backend/src/main/java/vn/antova/agents/service/TaskDossierService.java), test | Đội không có Pháp chế vẫn có đơn. Kết quả của Pháp chế không còn đè lên đơn, tạm vào mục Năng lực tới đợt 5. Phần giá để trống, có dòng nhắc người điền |
| 3.7 | Hai màn cuối của bước tạo Hub: số liệu, kiểm tra và gửi | `screens/hub-setup/` | Chọn sẵn mọi task, bỏ bớt được. Liệt kê yêu cầu chưa ai nhận |

Cảnh báo lệch số đã có trong [agent.py](../../ai-service/app/work_packages/agent.py), chỉ chạy ở chế độ `api`. Chế độ `mock` ghi `TODO(M2-AI)` và ghi chú theo quy ước.

### Đợt 4: Lịch sử lần chạy và trả lời kèm file

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 4.1 | Bảng `task_run`, ghi mỗi lần chạy và mỗi lần người nộp | `038-task-run.sql`, `TaskRun.java`, `TaskRunRepo.java`, `TaskRunLogic.java` (mới), [TaskRunService](../../backend/src/main/java/vn/antova/agents/service/TaskRunService.java) | Trả lại rồi chạy tiếp thì bản trước vẫn đọc được |
| 4.2 | API các lần chạy | [TaskController](../../backend/src/main/java/vn/antova/agents/controller/TaskController.java), service, DTO, test | Người không xem được task thì không xem được lịch sử |
| 4.3 | Xem bản cũ, dấu "Cần xem lại" | [TaskDetail](../../frontend/src/screens/ai-hub/TaskDetail.tsx), `RunHistory.tsx` (mới), [lib/tasks.ts](../../frontend/src/lib/tasks.ts) | Đổi số liệu thì task chạy bằng số cũ có dấu |
| 4.4 | Tự bấm chạy lại | [TaskStatus](../../backend/src/main/java/vn/antova/agents/entity/TaskStatus.java), [TaskWorkflowService](../../backend/src/main/java/vn/antova/agents/service/TaskWorkflowService.java), [TaskDecision](../../frontend/src/screens/ai-hub/TaskDecision.tsx), test | Chạy lại được khi đang chờ duyệt hoặc đã duyệt, hỏi xác nhận trước vì tốn một lượt AI. Task đã duyệt thì chỉ người duyệt bấm được. Bản đã duyệt vẫn nằm trong hồ sơ tới khi bản mới được duyệt, trong lúc đó không khóa được. Hồ sơ đang khóa trả 409 |
| 4.5 | Trả lời kèm file | `039-answer-file.sql` (mới), [BidFile](../../backend/src/main/java/vn/antova/forecast/entity/BidFile.java), [BidFileLogic](../../backend/src/main/java/vn/antova/forecast/logic/BidFileLogic.java), [TaskController](../../backend/src/main/java/vn/antova/agents/controller/TaskController.java), test | File đính kèm không hiện trong danh sách hồ sơ, không vào file zip, không thay file hồ sơ trùng tên. Migration đổi ràng buộc "mỗi gói một tên file" thành tính riêng theo `purpose` |
| 4.6 | Ô chọn file khi trả lời | [TaskThread](../../frontend/src/screens/ai-hub/TaskThread.tsx), [lib/tasks.ts](../../frontend/src/lib/tasks.ts) | Chỉ nhận PDF và TXT, báo rõ trang không đọc được |

Chữ trong PDF đọc bằng `readPdf` có sẵn của [AiClient](../../backend/src/main/java/vn/antova/common/ai/AiClient.java). Controller gọi trước khi vào service, nên không giữ transaction. Khi có khóa SmartReader thì trang scan được gửi sang VNPT, màn hình phải nói điều này.

### Đợt 5: Bộ hồ sơ theo danh mục

Bắt đầu sau khi người làm thầu xem lại khung 12 mục.

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 5.1 | Bảng `dossier_item`, khung 12 mục | `040-dossier-item.sql`, `DossierItem.java`, `DossierItemRepo.java`, `DossierItemLogic.java`, `DossierFrame.java` (mới) | Bản nháp và task cũ vẫn đọc được |
| 5.2 | API danh mục, tạo sẵn khi tạo Hub | `DossierItemService.java`, `DossierItemController.java`, DTO, test (mới), `HubService.java` | Bỏ mục bắt buộc phải ghi lý do. Đổi được phòng soạn của mục |
| 5.3 | Kết quả task vào đúng mục | [TaskDossierService](../../backend/src/main/java/vn/antova/agents/service/TaskDossierService.java), [DraftService](../../backend/src/main/java/vn/antova/aihub/service/DraftService.java), [DraftLogic](../../backend/src/main/java/vn/antova/aihub/logic/DraftLogic.java), [Draft](../../backend/src/main/java/vn/antova/aihub/entity/Draft.java), [TaskDossierTest](../../backend/src/test/java/vn/antova/TaskDossierTest.java) | Mỗi task ghi vào đúng mục của nó. Một phòng làm hai mục thì ra hai bản riêng |
| 5.4 | Chọn mục cho task, bắt buộc khi duyệt | [TaskController](../../backend/src/main/java/vn/antova/agents/controller/TaskController.java), [TaskWorkflowService](../../backend/src/main/java/vn/antova/agents/service/TaskWorkflowService.java), [TaskDetail](../../frontend/src/screens/ai-hub/TaskDetail.tsx), [TaskDecision](../../frontend/src/screens/ai-hub/TaskDecision.tsx), test | Để trống vẫn gửi và chạy được. Người của phòng nhận chọn được mục. Duyệt khi còn trống trả 409 và báo rõ. Chọn "Không đưa vào hồ sơ" thì đóng được task |
| 5.5 | Duyệt, khóa và zip theo danh mục | [ManifestService](../../backend/src/main/java/vn/antova/aihub/service/ManifestService.java), [DossierService](../../backend/src/main/java/vn/antova/aihub/service/DossierService.java), [DossierArchiveService](../../backend/src/main/java/vn/antova/aihub/service/DossierArchiveService.java), [ApprovalTest](../../backend/src/test/java/vn/antova/ApprovalTest.java) | Thiếu mục bắt buộc thì không khóa được. Gói cũ giữ nguyên mã băm, lượt duyệt cũ còn hiệu lực |
| 5.6 | Quét rủi ro đọc đủ các mục | [RiskScanService](../../backend/src/main/java/vn/antova/riskradar/service/RiskScanService.java), test | Hai mục cùng nhóm đều được quét. Hiện mỗi nhóm chỉ lấy một bản |
| 5.7 | Giao diện theo danh mục | [lib/agents.ts](../../frontend/src/lib/agents.ts), [dossierGates.ts](../../frontend/src/lib/dossierGates.ts), [DocumentList](../../frontend/src/screens/ai-hub/DocumentList.tsx), [DocumentsGate](../../frontend/src/screens/dossier-approval/DocumentsGate.tsx), test | Tiến độ ở Quản lý dự thầu tính theo danh mục thật |

### Đợt 6: Bảng giá và quyền xem giá

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 6.1 | Bảng `bid_price_viewer` và API | `041-price-viewer.sql`, `PriceViewer.java`, `PriceViewerRepo.java`, `PriceAccessLogic.java`, `PriceViewerController.java` (mới) | Chỉ Bid Manager đổi được. Người công ty khác trả 400 |
| 6.2 | Chặn file giá ở mọi chỗ | [BidFileService](../../backend/src/main/java/vn/antova/forecast/service/BidFileService.java), [BidFileLogic](../../backend/src/main/java/vn/antova/forecast/logic/BidFileLogic.java), [BidFileController](../../backend/src/main/java/vn/antova/forecast/controller/BidFileController.java), `PriceAccessTest.java` (mới) | Không có quyền thì không xem, không tải, không thay, không xóa được. Gỡ quyền có hiệu lực ngay |
| 6.3 | Zip bỏ bảng giá khi không có quyền | [DossierArchiveService](../../backend/src/main/java/vn/antova/aihub/service/DossierArchiveService.java), [ManifestService](../../backend/src/main/java/vn/antova/aihub/service/ManifestService.java), test | Zip có file ghi chú. Danh sách mã băm dùng tên cố định, không lộ tên file giá |
| 6.4 | Tải bảng giá, chọn người xem | `screens/ai-hub/PricePanel.tsx` (mới), [lib/dossiersApi.ts](../../frontend/src/lib/dossiersApi.ts) | Người không có quyền thấy "Đã có bảng giá, bạn không có quyền xem" |
| 6.5 | Test giữ giá ngoài AI | test ở `backend` | Không lệnh AI nào nhận file của gói. Hiện đang đúng, test để sau này không hỏng |

## Sửa trong solution.md

Làm trước đợt 1, sau khi bản này được duyệt.

| Chỗ trong [solution.md](solution.md) | Đang ghi | Sửa thành |
|---|---|---|
| Dòng 3 | "Chưa có mã" | Đã có mã, nêu phần nào đã chạy |
| Dòng 13, 14 | Cấu hình dùng chung toàn công ty | Cấu hình công ty là mẫu, mỗi gói có bản riêng |
| Dòng 18 | "A10 (giá) làm tay" | Tải bảng giá lên, quyền xem theo gói, AI không đọc |
| Dòng 25 | Duyệt gửi từng task | Xem lại rồi gửi cả loạt. Task phát sinh vẫn gửi từng cái |
| Dòng 38 | Trưởng phòng sửa agent phòng mình | Thêm: trong một gói thì người đại diện sửa |
| Dòng 44 | Một người phụ trách mỗi phòng | Người đại diện theo từng gói |
| Dòng 65 | Trang Hub là một gói | Danh sách Hub, rồi chi tiết từng gói |
| Dòng 67 | Bản duyệt lưu vào `draft` theo ba mục | Theo danh mục của gói |

Cập nhật thêm `docs/M2-agent-hub/sequence.md` (chưa có) cho luồng tạo Hub và gửi cả loạt.

## Rủi ro

| Rủi ro | Cách giữ |
|---|---|
| Lộ giá qua một đường quên chặn | Kiểm quyền ở `BidFileLogic`, không ở từng controller. Test đủ bốn thao tác và zip |
| Đổi cách tính mã băm làm mất lượt duyệt cũ | Gói chưa có danh mục thì tính y như cũ, có test |
| Hàng đợi nằm trong bộ nhớ, backend tắt giữa chừng thì task dừng ở "Chờ chạy" | Nút chạy lại đã có. Hàng đợi bền là `TODO(M2-30)`, không làm ở đây |
| Gửi cả loạt ở chế độ `api` tốn tiền một lượt nhiều task | Màn kiểm tra ghi số task sắp chạy |
| Trùng file với việc VnSocial | VnSocial sửa `tender` và `riskradar`. Chỗ gần nhất là bước 5.6 và số migration |

## Để sau

Tải thư mục skill, agent tự chạy lại khi lệch số, nhiều Bid Manager, tự tạo mẫu đội, gửi mail thật, hàng đợi bền.

## Trước khi bắt đầu

- Tạo nhánh mới từ `main`. Chỉ commit khi được yêu cầu.
- Chạy `npm test` một lần để có mốc. Lúc viết bản này chưa chạy test nào, và ảnh trong báo cáo chụp bằng dữ liệu mẫu.
- Báo cáo so sánh lập trước khi gộp `f3ed52b`. Lỗi "lượt duyệt cổng 2 và 4 chỉ lưu trên trình duyệt" trong báo cáo **đã được sửa**, không nằm trong kế hoạch.
