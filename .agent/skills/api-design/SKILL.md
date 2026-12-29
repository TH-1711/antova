---
name: api-design
description: Quy ước REST API và kiến trúc backend Spring Boot của ANTOVA. Dùng khi thêm hoặc sửa endpoint, module, service, logic, repo, entity, migration Liquibase, luồng gọi AI, hoặc khi ArchUnit báo lỗi.
metadata:
  origin: Viết lại từ skill api-design của ECC
---

# API và backend ANTOVA

## Mẫu chuẩn

Mở mẫu gần nhất và làm theo, trước khi tự nghĩ cách mới.

| Cần làm | Mẫu |
|---|---|
| Đọc danh sách, chi tiết, phân trang | `forecast/` |
| Ghi dữ liệu, gọi module khác | `account/service/AuthService.java` |
| Có gọi AI | `aihub/` |
| Dữ liệu riêng theo công ty | `aihub/repo/ExtractionRepo.java` |

## Module và lớp

Module: `account`, `company`, `forecast`, `aihub`, `riskradar`. `common` chứa hạ tầng và không biết module nào.

| Lớp | Việc | Được gọi | `@Transactional` |
|---|---|---|---|
| `controller` | Nhận request, kiểm tra đầu vào, trả DTO | service cùng module | Không |
| `service` | Điều phối một use case, đổi entity thành DTO | logic cùng module, service module khác | Có, là nơi mở transaction |
| `logic` | Quy tắc nghiệp vụ, tính toán | repo cùng module | `propagation = MANDATORY` |
| `repo` | Truy vấn | database | `propagation = MANDATORY` |
| `job` | Gọi FastAPI, chạy nền | `AiClient`, service cùng module | Không |
| `entity`, `dto` | Dữ liệu | | |

- Service không chứa quy tắc nghiệp vụ. Có câu `if` về nghiệp vụ thì chuyển xuống logic.
- Service chỉ đọc thì dùng `@Transactional(readOnly = true)`.
- Module khác chỉ được thấy `service` và `dto`. Entity không ra khỏi module.
- Hai module cần nhau hai chiều thì một chiều dùng sự kiện, vì gọi vòng tròn bị chặn.
- Repo kế thừa `BaseRepo`, không dùng `JpaRepository`. Hàm có sẵn của `JpaRepository` tự mở transaction nên làm mất tác dụng của `MANDATORY`.
- Repo con phải tự ghi lại `@Transactional(propagation = Propagation.MANDATORY)`, không thừa hưởng từ `BaseRepo`.

## Ai sở hữu dữ liệu

- Chỉ Spring Boot ghi bảng nghiệp vụ. FastAPI trả kết quả qua HTTP, logic kiểm tra rồi mới lưu.
- FastAPI chỉ đọc ghi schema `ai`: đoạn văn và vector. Backend không truy vấn schema này.
- Kết quả AI phải có số trang và câu trích. Thiếu thì coi cả lần chạy là lỗi, không tự điền.

## Luồng gọi AI

AI có thể chạy hàng chục giây. Gọi trong transaction sẽ giữ kết nối database suốt thời gian đó.

1. Controller nhận `POST`, service lưu bản ghi `PENDING`, phát sự kiện rồi trả `202` kèm `Location`.
2. Job nhận sự kiện bằng `@Async` và `@TransactionalEventListener`, tức là sau khi đã commit.
3. Job gọi `AiClient`, ngoài transaction.
4. Job gọi service để lưu `DONE` hoặc `FAILED`. Mọi lỗi đều phải tới `FAILED`, không để kẹt ở `PENDING`.
5. Frontend hỏi lại `GET` cho tới khi trạng thái khác `PENDING`.

Thêm loại lệnh AI mới: thêm hàm vào `AiClient`, thêm router vào `ai-service/app`. JSON hai bên dùng camelCase.

## REST

- Đường dẫn: `/api/v1/` + danh từ số nhiều, kebab-case. Ví dụ `/api/v1/tenders/{id}/extractions`.
- JSON camelCase. ID là UUID. Thời gian là ISO-8601 UTC. Tiền là số nguyên VND.
- Thành công: `{"data": ...}` bằng `DataResponse`. Danh sách có thể dài thì dùng `PageResponse`, có `page` từ 1 và `perPage` tối đa 100.
- Lỗi: `{"error": {"code", "message", "details"}}`. `code` ổn định, viết snake_case. `message` là tiếng Việt cho người dùng đọc.

| Mã | Khi nào |
|---|---|
| 200 / 201 / 202 | Đọc / tạo xong / đã nhận, đang chạy nền |
| 400 | Dữ liệu nhập sai, `details` ghi từng ô |
| 401 | Thiếu token, token sai, sai mật khẩu |
| 404 | Không có, hoặc là của công ty khác |
| 409 | Trùng hoặc sai trạng thái |

Lỗi nghiệp vụ ném `ApiException` từ logic. Không bắt lỗi trong controller, `ApiExceptionHandler` đã lo.

## Bảo mật

- Mọi endpoint cần token, trừ đăng ký và đăng nhập trong `SecurityConfig`.
- Lấy người dùng bằng `CurrentUser.from(jwt)`. Không bao giờ nhận `companyId` hay `userId` từ request.
- Truy vấn dữ liệu riêng luôn lọc theo `companyId` ngay trong repo.
- Không ghi log mật khẩu, token, giá dự thầu hay nội dung hồ sơ.

## Database

- Đổi bảng bằng file mới trong `resources/db/changes/`, số thứ tự tăng dần. Không sửa changeset đã commit.
- SQL phải chạy được trên cả PostgreSQL và H2. Phần riêng của PostgreSQL ghi `dbms:postgresql`.
- Dữ liệu mẫu ghi `context:demo`.
- Backend chạy theo UTC, đặt trong `AntovaApplication`. Đổi sang giờ Việt Nam ở frontend.
- Test dùng H2 nên không thấy lỗi riêng của PostgreSQL. Đổi migration hay kết nối thì chạy `npm run dev` một lần.
- Khóa ngoại và cột hay lọc phải có index.

## Test

- Logic thuần: JUnit, không bật Spring.
- Cần Spring: thêm vào `ApiTest`, không tạo lớp `@SpringBootTest` mới, vì mỗi lần khởi động thêm mất nhiều giây.
- Endpoint có dữ liệu riêng phải có test công ty khác nhận `404`.

## Trước khi báo xong

- [ ] `npm run test:arch` đạt, không nới luật
- [ ] `npm test` đạt
- [ ] Endpoint mới có kiểm tra đầu vào, đúng mã lỗi, đúng vỏ response
- [ ] Đổi hợp đồng API thì sửa luôn `frontend/src/lib/api.ts`
