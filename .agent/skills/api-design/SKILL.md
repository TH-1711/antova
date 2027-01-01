---
name: api-design
description: Quy ước REST API, backend Spring Boot và AI service FastAPI của ANTOVA. Dùng khi thêm hoặc sửa endpoint, module, service, logic, repo, entity, migration Liquibase; khi sửa bất cứ gì trong ai-service (router, schema Pydantic, ETL, embedding, LLM); khi đổi luồng gọi AI hay hợp đồng JSON giữa hai dịch vụ; hoặc khi ArchUnit báo lỗi.
metadata:
  origin: Viết lại từ skill api-design của ECC, bổ sung theo các nguồn ghi trong .agent/README.md
---

# API và backend ANTOVA

File này là phần chung của hai dịch vụ. Đọc thêm **đúng phần đang sửa**:

| Sửa | Đọc thêm |
|---|---|
| `backend/` | [references/spring-boot.md](references/spring-boot.md) |
| `ai-service/` | [references/fastapi.md](references/fastapi.md) |
| JSON giữa hai dịch vụ, `AiClient` | Cả hai |

## Bắt đầu từ golden ref

Mở [golden/backend.md](../../../golden/backend.md), hoặc [golden/ai-service.md](../../../golden/ai-service.md) nếu sửa FastAPI. Chọn mẫu gần nhất rồi làm theo, trước khi tự nghĩ cách mới. Module có `GOLDEN.md` riêng thì file đó thắng mẫu chung.

## Hai dịch vụ, hai vai

| | Spring Boot | FastAPI |
|---|---|---|
| Ai gọi | Frontend | Chỉ `AiClient` của backend |
| Đăng nhập, phân quyền | Có | Không, chạy trong mạng nội bộ |
| Ghi database | Bảng nghiệp vụ | Chỉ schema `ai`: đoạn văn và vector |
| Trạng thái công việc | Giữ `PENDING`, `DONE`, `FAILED` | Không giữ, nhận việc rồi trả kết quả |
| Đường dẫn | `/api/v1/...` | `/v1/...` |
| Thành công | Bọc trong `{"data": ...}` | Trả thẳng schema, không bọc |
| Lỗi | `{"error": {...}}`, tiếng Việt cho người dùng | Mã HTTP đúng, backend tự báo người dùng |

- FastAPI trả kết quả qua HTTP, logic của Spring Boot kiểm tra rồi mới lưu.
- Backend không truy vấn schema `ai`.
- Kết quả AI phải có số trang và câu trích. Thiếu thì coi cả lần chạy là lỗi, không tự điền.

## Luồng gọi AI

AI có thể chạy hàng chục giây. Gọi trong transaction sẽ giữ kết nối database suốt thời gian đó.

1. Controller nhận `POST`, service lưu bản ghi `PENDING`, phát sự kiện rồi trả `202` kèm `Location`.
2. Job nhận sự kiện bằng `@Async` và `@TransactionalEventListener`, tức là sau khi đã commit.
3. Job gọi `AiClient`, ngoài transaction.
4. Job gọi service để lưu `DONE` hoặc `FAILED`. Mọi lỗi đều phải tới `FAILED`, không để kẹt ở `PENDING`.
5. Frontend hỏi lại `GET` cho tới khi trạng thái khác `PENDING`.

Đó là cách mặc định. Khi người dùng cần kết quả ngay trong chính request đó, ví dụ chấm hồ sơ, controller được gọi `AiClient` và chờ:

- Controller không có `@Transactional`. Nó gọi service để đọc dữ liệu, gọi `AiClient` sau khi transaction đó đã đóng, rồi gọi service lần nữa nếu cần lưu.
- Service, logic và repo không bao giờ dùng `AiClient`, kể cả kiểu kết quả của nó.
- Frontend vẫn chỉ gọi Spring Boot, không gọi thẳng FastAPI.

Bấm hai lần không được chạy AI hai lần: đang có lần chạy dở thì trả lại lần đó. Bản ghi `PENDING` quá lâu coi như đã chết và được chạy lại, xem `ExtractionLogic.findRunning`.

Thêm loại lệnh AI mới, theo thứ tự: schema, router, `mock.py` và service trong `ai-service/app`, test cho cả hai chế độ, hàm trong `AiClient`, rồi job. JSON hai bên dùng camelCase.

### Hai chế độ AI

`ANTOVA_AI_MODE` chọn `mock` (mặc định, trả mẫu có sẵn) hoặc `api` (gọi mô hình thật). Chỉ FastAPI đọc biến này, backend và frontend không tự đoán.

- Mọi kết quả AI ghi rõ nguồn: FastAPI trả `mode`, job đưa vào service để lưu cùng lần chạy, backend trả `aiMode` cho frontend. Lần chạy chưa xong thì `aiMode` là `null`.
- Lệnh mới phải chạy được ở cả hai chế độ. Chế độ `api` lỗi thì báo lỗi, không lặng lẽ trả mẫu.
- `api` tốn tiền và gửi dữ liệu ra ngoài. Chỉ bật khi người dùng yêu cầu, test không được cần tới nó.

## REST

Áp dụng cho API mà frontend gọi.

- Đường dẫn: `/api/v1/` + danh từ số nhiều, kebab-case. Ví dụ `/api/v1/tenders/{id}/extractions`. Việc không phải thêm, sửa, xóa thì đặt tên thành danh từ: tạo một `extraction`, không phải `/extract`.
- `GET` không làm đổi dữ liệu. Sửa một phần dùng `PATCH`. `DELETE` trả `204`, không có nội dung, như `CapabilityController`.
- JSON camelCase. ID là UUID. Thời gian là ISO-8601 UTC. Tiền là số nguyên VND. Giá trị cố định viết `UPPER_SNAKE`, như `PENDING`.
- Thành công: `{"data": ...}` bằng `DataResponse`. Danh sách có thể dài thì dùng `PageResponse`, có `page` từ 1 và `perPage` tối đa 100.
- Lỗi: `{"error": {"code", "message", "details"}}`. `code` ổn định, viết snake_case. `message` là tiếng Việt cho người dùng đọc.
- Thêm trường mới vào response thì được. Đổi tên, đổi kiểu hay bỏ trường thì phải sửa frontend cùng lúc.

| Mã | Khi nào |
|---|---|
| 200 / 201 / 202 / 204 | Đọc, sửa / tạo xong / đã nhận, đang chạy nền / đã xóa |
| 400 | Dữ liệu nhập sai, `details` ghi từng ô |
| 401 | Thiếu token, token sai, sai mật khẩu |
| 404 | Không có, hoặc là của công ty khác |
| 409 | Trùng hoặc sai trạng thái |

## Bảo mật

- Mọi endpoint cần token, trừ đăng ký và đăng nhập trong `SecurityConfig`.
- Lấy người dùng bằng `CurrentUser.from(jwt)`. Không bao giờ nhận `companyId` hay `userId` từ request.
- Truy vấn dữ liệu riêng luôn lọc theo `companyId` ngay trong repo.
- Không ghi log mật khẩu, token, giá dự thầu hay nội dung hồ sơ.

## Trước khi báo xong

- [ ] `npm run test:arch` đạt, không nới luật, đã xử lý cảnh báo do phần mình sửa
- [ ] Đã nêu theo mẫu nào và khác mẫu ở đâu
- [ ] `npm test` đạt
- [ ] Endpoint mới có kiểm tra đầu vào, đúng mã lỗi, đúng vỏ response
- [ ] Danh sách có giới hạn, không truy vấn trong vòng lặp
- [ ] Đổi API cho frontend thì sửa luôn file gọi API đó trong `frontend/src/lib/`
- [ ] Đổi JSON giữa hai dịch vụ thì sửa cả `schemas.py` (hoặc `shared.py`), `mock.py`, `AiClient` và test hợp đồng
- [ ] Kết quả AI có `aiMode`, chạy được ở cả `mock` và `api`
