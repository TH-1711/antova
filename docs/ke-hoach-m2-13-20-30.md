# Kế hoạch M2-13, M2-30, M2-20

Bản nháp, chờ duyệt. Lập trên nhánh `main`. Nguồn yêu cầu: sheet WBS và Input-Output chung.

Thứ tự: **M2-13 → M2-30 → M2-20**. Giờ công trong WBS là 2, 1 và 2 giờ. Phạm vi dưới đây của M2-20 lớn hơn mức đó.

## Cần duyệt thêm

Ba điểm này phát sinh khi viết kế hoạch, chưa được hỏi:

| # | Điểm | Đề xuất trong bản này |
|---|---|---|
| A | Đổi file hoặc chỉ số năng lực có làm mất duyệt bản nháp không? | Không. Chỉ mất duyệt cuối (cổng 4). Đổi bản nháp hoặc HSMT mới mất duyệt cổng 3. Hẹp hơn câu chốt Q12, khớp Q13 |
| B | M2-30 tự chạy lại cho những việc nào? | Chỉ trích yêu cầu. Soạn nháp, hỏi đáp, quét rủi ro chỉ được giới hạn số việc chạy cùng lúc |
| C | Kết quả chấm là "chưa nộp được" thì có cho khóa không? | Cho khóa, trả kèm cảnh báo |

## Đã chốt

| Câu | Quyết định |
|---|---|
| Cổng chống bịa | Mở rộng `gate.py` và `evidence.py`, không tạo `ai/guard.py` |
| Câu trượt | Vẫn lưu, `guard_passed=false`. Phải sửa mới xác nhận được, chưa sửa thì không chấm |
| HSMT ngắn | Đi cùng luồng với HSMT dài, kiểm cả con số |
| Chạy nền | `@Async` giới hạn số việc, trạng thái ở database, chạy lại tối đa 2 lần khi lỗi mạng hoặc quá giờ |
| Tiến độ | Giao diện hỏi lại mỗi giây, % theo bước thật |
| Đường API trạng thái | `GET /api/v1/bids/{bidId}/status`. Người dùng vẫn tự bấm "Trích yêu cầu" |
| Cổng duyệt | Làm cổng 3 (bản nháp) và 4 (duyệt cuối, khóa). Cổng 2 ghi `TODO`. Số thứ tự cổng 3, 4 là suy ra, sheet không định nghĩa |
| Người duyệt | Chỉ `ADMIN` |
| Khóa | Bản ghi riêng, có phiên bản. Mở bất cứ lúc nào, phải ghi lý do, giữ lịch sử |
| Bản cũ | Chỉ lưu mã SHA-256 và danh sách, không lưu bản sao file |
| Cấp quyền, người sửa không được duyệt | Chưa làm, ghi `TODO` |

## M2-13: Cổng chống bịa

Theo mẫu: [ExtractionLogic](../backend/src/main/java/vn/antova/aihub/logic/ExtractionLogic.java), [009-requirement-review](../backend/src/main/resources/db/changes/009-requirement-review.sql). Khác mẫu: không.

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 13.1 | Bỏ nhánh riêng cho HSMT ngắn. Mỗi yêu cầu mang `guardPassed`, `guardReason` | `requirements/service.py`, `schemas.py`, `long_document.py`, test | HSMT ngắn có một câu sai thì các câu còn lại vẫn được trả về |
| 13.2 | Test câu sai cố ý. Bắt thêm trường hợp mất "không được", "không phải" | `etl/evidence.py`, `tests/test_criteria.py` | Mỗi chốt trong 4 chốt có ít nhất một test trượt |
| 13.3 | Migration 017: `guard_passed`, `guard_reason`. Lưu cả câu trong `needsReview` | `017-requirement-guard.sql`, `Requirement.java`, `RequirementData.java`, `AiClient.java`, `ExtractionJob.java` | Câu trượt có trong database, không còn bị bỏ mất |
| 13.4 | Chặn dùng câu trượt | `RequirementLogic.java`, `BidContextService.java`, `RequirementResponse.java`, `RequirementService.java`, test | Xác nhận câu trượt chưa sửa trả 409. Câu trượt không vào ngữ cảnh soạn nháp, hỏi đáp, quét rủi ro |
| 13.5 | Hiện dấu "không đạt cổng" và lý do | `lib/api.ts`, `screens/requirement-review/` | Người dùng thấy câu nào trượt và vì sao |

Lưu ý:
- **13.4 là bắt buộc.** Các bước AI sau coi câu trích của yêu cầu là nguồn thật. Lưu câu trượt mà không lọc thì chính nó thành "căn cứ".
- Câu trượt đã sửa và xác nhận được đưa lại vào ngữ cảnh. Câu trích của nó vẫn chưa được chứng minh, giao diện giữ dấu cảnh báo.
- Màn `requirement-review` thuộc M2-12 của Minh. Báo trước khi sửa.
- `requirements/` là vùng Thịnh đang làm. Báo trước khi sửa.
- Hợp đồng EXTRACT có trường `file`. Hiện mỗi gói chỉ có một HSMT nên chưa thêm.

## M2-30: Chạy nền

Theo mẫu: [ExtractionJob](../backend/src/main/java/vn/antova/aihub/job/ExtractionJob.java), [BidRunLogic](../backend/src/main/java/vn/antova/common/persistence/BidRunLogic.java). Khác mẫu: job có giới hạn số việc và tự chạy lại.

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 30.1 | Bộ chạy nền có hàng đợi, tối đa 4 việc cùng lúc | cấu hình mới trong `common`, các `job` | Gửi 10 việc thì không quá 4 việc gọi AI cùng lúc |
| 30.2 | Migration 018: bước hiện tại, số lần thử, giờ cập nhật | `018-extraction-progress.sql`, `Extraction.java`, `ExtractionLogic.java` | Trạng thái đọc được: chờ, đang đọc, đang lưu, xong, lỗi |
| 30.3 | Chạy lại khi mất kết nối, quá giờ, 502/503/504. Việc bị bỏ dở được chạy lại khi có người hỏi trạng thái | `AiException.java`, `AiClient.java`, `ExtractionJob.java`, `ExtractionService.java`, test | Lỗi mạng giả lập được thử lại đúng 2 lần. Lỗi nội dung không thử lại |
| 30.4 | `GET /api/v1/bids/{bidId}/status`, thêm bước và % vào `ExtractionResponse` | `DossierController.java`, `DossierService.java`, DTO, test | Công ty khác gọi thì nhận 404 |
| 30.5 | Thanh tiến độ hiện bước và % | `lib/api.ts`, `ReadingBar.tsx`, `useExtraction.ts` | Bước "đang đọc" vẫn có thanh chạy |

Phần trăm: chờ 0, đang đọc 20, đang lưu 90, xong 100.

Lưu ý:
- Giành việc bằng câu cập nhật có điều kiện, để hai instance không cùng chạy một việc.
- Backend quá giờ không có nghĩa ai-service đã dừng. Chạy lại có thể trả tiền mô hình hai lần.
- Test không được bật chế độ AI `api`.

## M2-20: Duyệt, khóa, mã băm

Theo mẫu: [BidFileLogic](../backend/src/main/java/vn/antova/forecast/logic/BidFileLogic.java), [ExtractionController](../backend/src/main/java/vn/antova/aihub/controller/ExtractionController.java). Khác mẫu: không.

**Hiệu lực duyệt:** mỗi lần duyệt lưu mã băm của thứ được duyệt. Duyệt còn hiệu lực khi mã băm hiện tại vẫn khớp. Không cần móc vào từng chỗ sửa dữ liệu nên không bỏ sót.

| Lần duyệt | Mã băm gồm |
|---|---|
| Cổng 3, từng bản nháp | Nội dung bản nháp, HSMT |
| Cổng 4, cả hồ sơ | HSMT, yêu cầu, file, các duyệt cổng 3, kết quả chấm, chỉ số năng lực |

**Chỗ đặt:** khóa nằm ở module `forecast` (bảng `dossier_lock`), duyệt nằm ở `aihub` (bảng `approval`). `aihub` đang phụ thuộc `forecast`, không được ngược lại.

**API:**

| Đường | Việc |
|---|---|
| `GET /api/v1/approvals?bidId=` | Danh sách duyệt, kèm còn hiệu lực hay không |
| `POST /api/v1/approvals` | Duyệt cổng 3 hoặc 4 |
| `POST /api/v1/bids/{bidId}/locks` | Khóa, cần duyệt cổng 4 còn hiệu lực |
| `PATCH /api/v1/bids/{bidId}/locks/{id}` | Mở khóa, bắt buộc có lý do |
| `GET /api/v1/bids/{bidId}/archive` | Tải zip, chỉ khi đang khóa |

| Bước | Việc | File chính | Xong khi |
|---|---|---|---|
| 20.1 | Chặn xóa gói đang khóa hoặc đã nộp | `BidLogic.java`, test | Xóa trả 409 |
| 20.2 | Migration 019, bản ghi khóa và mở khóa | `019-approval-lock.sql`, `forecast` entity, repo, logic | Mỗi gói chỉ một khóa đang mở, lịch sử còn đủ |
| 20.3 | Khóa chặn sửa file, soạn, duyệt, lưu chấm, xóa gói | `BidFileLogic.java`, `BidService.java`, `DraftService.java`, `DossierService.java`, test | Mỗi thao tác trả 409 khi đang khóa |
| 20.4 | Duyệt cổng 3, 4 và mã băm | `aihub` entity, repo, logic, service, test | Đổi HSMT thì mọi duyệt thành hết hiệu lực |
| 20.5 | API duyệt và khóa, chỉ `ADMIN` | controller, DTO, `SecurityConfig.java`, test | `STAFF` nhận 403 |
| 20.6 | Tải zip: file, bản nháp đã duyệt, kết quả chấm, danh sách mã băm | service, controller, test | Mã băm trong zip khớp từng file |
| 20.7 | Giai đoạn "Chờ duyệt", "Đã khóa" theo dữ liệu thật | `DossierStageLogic.java`, `DossierService.java`, `lib/dossiers.ts` | Bỏ được hai `TODO` |

Lưu ý:
- `PATCH /api/v1/drafts/{id}` chuyển thành chỉ `ADMIN`. Nút duyệt trên giao diện phải ẩn với `STAFF`.
- Màn duyệt là M2-21 của Minh, không làm ở đây. Gửi Minh bảng API.
- Zip phải gửi dạng luồng. Một hồ sơ có thể tới 500 MB. Chưa kiểm giới hạn tải về trên Vercel.
- `STAFF` vẫn kéo được trạng thái "đã nộp" về "đang soạn". Khóa mới không phụ thuộc trạng thái nên không bị mở theo.
- Token không hết hạn: thu quyền `ADMIN` không vô hiệu được token đã phát.

## `TODO` ghi trong mã

- Cổng 2: chưa có kế hoạch việc (M2-33).
- Cấp quyền `ADMIN`. Hiện `ADMIN` duy nhất mất tài khoản thì không ai mở khóa được.
- Người sửa không được tự duyệt: làm khi có chức năng sửa bản nháp.

## Chưa giải quyết

- HSMT dài vẫn phải đọc xong trong 55 giây. M2-30 không đổi giới hạn này.
- Chưa kiểm trên Vercel việc chạy nền sau khi đã trả response.

## Trước khi bắt đầu

- `README.md`, `package.json`, `scripts/dev.mjs` đang có thay đổi chưa commit. Commit hoặc cất đi, rồi tạo nhánh mới cho mỗi task.
- Mỗi bước chạy `npm run test:arch`. Trước khi báo xong chạy `npm test` và `npm run build`.
- Chỉ commit khi được yêu cầu.
