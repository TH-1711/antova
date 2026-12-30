# Golden ref: backend

Cách đọc và thứ tự ưu tiên: [README.md](README.md). Lý do của từng quy ước: [api-design](../.agent/skills/api-design/SKILL.md).

## Cấp 1: Global

| Cần | Mẫu |
|---|---|
| Vỏ response một bản ghi, có phân trang | [DataResponse](../backend/src/main/java/vn/antova/common/web/DataResponse.java), [PageResponse](../backend/src/main/java/vn/antova/common/web/PageResponse.java) |
| Báo lỗi nghiệp vụ, đổi lỗi thành response | [ApiException](../backend/src/main/java/vn/antova/common/web/ApiException.java), [ApiExceptionHandler](../backend/src/main/java/vn/antova/common/web/ApiExceptionHandler.java) |
| Người dùng và công ty từ token | [CurrentUser](../backend/src/main/java/vn/antova/common/security/CurrentUser.java) |
| Endpoint không cần token | [SecurityConfig](../backend/src/main/java/vn/antova/common/security/SecurityConfig.java) |
| Gốc của mọi repo | [BaseRepo](../backend/src/main/java/vn/antova/common/persistence/BaseRepo.java) |
| Gọi FastAPI | [AiClient](../backend/src/main/java/vn/antova/common/ai/AiClient.java) |
| Lần chạy AI trên một gói đang dự thầu: trạng thái, chống chạy trùng, lọc theo công ty | Kế thừa [BidRun](../backend/src/main/java/vn/antova/common/persistence/BidRun.java), [BidRunRepo](../backend/src/main/java/vn/antova/common/persistence/BidRunRepo.java), [BidRunLogic](../backend/src/main/java/vn/antova/common/persistence/BidRunLogic.java) như [Question](../backend/src/main/java/vn/antova/aihub/entity/Question.java), [QuestionRepo](../backend/src/main/java/vn/antova/aihub/repo/QuestionRepo.java), [QuestionLogic](../backend/src/main/java/vn/antova/aihub/logic/QuestionLogic.java) |

## Cấp 2: Layer

| Lớp | Mẫu | Điểm cần giống |
|---|---|---|
| `controller` | [TenderController](../backend/src/main/java/vn/antova/forecast/controller/TenderController.java) | Kiểm tra đầu vào bằng annotation, một dòng gọi service, trả DTO |
| `service` | [AuthService](../backend/src/main/java/vn/antova/account/service/AuthService.java) | Chỉ điều phối, hàm đọc ghi `readOnly = true`, đổi entity thành DTO ở hàm `toResponse` |
| `logic` | [ExtractionLogic](../backend/src/main/java/vn/antova/aihub/logic/ExtractionLogic.java) | Quy tắc nghiệp vụ, ném `ApiException` |
| `repo` | [ExtractionRepo](../backend/src/main/java/vn/antova/aihub/repo/ExtractionRepo.java) | Tự ghi lại `MANDATORY`, dữ liệu riêng lọc theo `companyId` |
| `repo` có câu truy vấn viết tay | [TenderRepo](../backend/src/main/java/vn/antova/forecast/repo/TenderRepo.java) | `@Query` bằng text block |
| `job` | [ExtractionJob](../backend/src/main/java/vn/antova/aihub/job/ExtractionJob.java) | Chạy nền sau commit, mọi lỗi đều tới `fail` |
| `entity` | [Extraction](../backend/src/main/java/vn/antova/aihub/entity/Extraction.java) | Đổi trạng thái qua hàm có tên |
| `dto` nhận vào | [RegisterRequest](../backend/src/main/java/vn/antova/account/dto/RegisterRequest.java) | Record có annotation kiểm tra |
| `dto` trả ra | [TenderResponse](../backend/src/main/java/vn/antova/forecast/dto/TenderResponse.java) | Record |
| Migration | [001-base.sql](../backend/src/main/resources/db/changes/001-base.sql) | Mỗi bảng một changeset, có index |
| Test cần Spring | [ApiTest](../backend/src/test/java/vn/antova/ApiTest.java) | Thêm vào lớp này, tên hàm nói hành vi |

Chưa có mẫu cho test logic thuần. Bài đầu tiên viết ra thì đề xuất làm mẫu.

## Cấp 3: Loại module

| Loại | Mẫu |
|---|---|
| Chỉ đọc: danh sách, chi tiết, phân trang | [forecast](../backend/src/main/java/vn/antova/forecast/) |
| Có ghi dữ liệu, gọi module khác | [account](../backend/src/main/java/vn/antova/account/) |
| Gọi AI chạy nền, dữ liệu riêng theo công ty | [aihub](../backend/src/main/java/vn/antova/aihub/) |

## Cấp 4: Module

`GOLDEN.md` trong `backend/src/main/java/vn/antova/<module>/`. Hiện chưa module nào có khác biệt.
