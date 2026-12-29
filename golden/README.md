# Golden ref

Mẫu chuẩn để viết mã mới giống mã đang có. Mẫu là chính mã đang chạy, không phải bản chép, nên không bị lệch theo thời gian.

Chỉ đọc file của phần đang sửa:

- [backend.md](backend.md): Spring Boot
- [frontend.md](frontend.md): React
- [ai-service.md](ai-service.md): FastAPI

## Bốn cấp

Đọc từ trên xuống. Hai cấp nói khác nhau thì **cấp hẹp hơn thắng**.

| Cấp | Trả lời câu hỏi | Nằm ở |
|---|---|---|
| 1. Global | Cả hệ thống dùng chung gì? | `golden/` |
| 2. Layer, component | Từng mảnh viết thế nào? | `golden/` |
| 3. Loại | Các mảnh ghép lại thế nào? | `golden/` |
| 4. Module, screen | Riêng chỗ này khác gì? | `GOLDEN.md` trong thư mục của module hoặc screen |

Ví dụ: bảng dùng chung theo cấp 2, nhưng `GOLDEN.md` của màn A ghi bảng phải bo góc và có padding. Khi đó mọi bảng trong màn A theo màn A.

**Không cấp nào được ghi đè:** luật trong [AGENTS.md](../AGENTS.md), bảo mật, vỏ response và mã lỗi của API, yêu cầu dễ tiếp cận, luật chỉ dùng token màu.

## Cách dùng

1. Mở `GOLDEN.md` trong thư mục đang sửa, nếu có. Không có nghĩa là chỗ đó theo mẫu chung.
2. Mở file của phần đang sửa ở trên, chọn loại gần nhất ở cấp 3, rồi mẫu của từng mảnh ở cấp 2.
3. Trước khi viết mã, nêu một dòng: `Theo mẫu: <đường dẫn>. Khác mẫu: <điểm khác> vì <lý do>`, hoặc `Khác mẫu: không`.
4. Không có mẫu phù hợp, mẫu sai, hoặc hai mẫu cùng cấp mâu thuẫn thì báo người dùng, không tự chọn cách thứ ba.

## Ghi phần riêng của một module hay screen

Chỉ tạo `GOLDEN.md` khi đã có khác biệt thật. Mỗi khác biệt một dòng:

```markdown
# Golden ref của <tên màn hoặc module>

| Khác gì | Thay cho mẫu | Vì sao |
|---|---|---|
| Mọi bảng dùng `variant="soft"`, qua `ATable.tsx` | [DataTable](../../components/DataTable.tsx) | Bảng nằm trên nền ảnh, cần tách khối rõ hơn |
```

Trong mã, khác biệt của component dùng chung là một `variant` có tên trong component đó:

- Không truyền `className` tự do để đổi dáng, không chép component thành bản riêng.
- Screen dùng từ hai lần thì bọc một lần trong thư mục screen, để cả màn dùng chung.
- Chỉ thêm `variant` khi có màn cần.

## Sửa golden ref

Mọi thay đổi trong `golden/` và các file `GOLDEN.md` đều phải **báo người dùng duyệt trước**: nêu muốn thêm, thay hay bỏ mẫu nào và vì sao. Riêng việc sửa link khi file mẫu đổi tên thì làm luôn trong cùng lần sửa.

- Mỗi loại chỉ có một mẫu. Có mẫu tốt hơn thì thay dòng cũ.
- Mẫu phải đang chạy thật, đạt mức nên đạt về kích thước trong [limits.mjs](../scripts/rules/limits.mjs). Mẫu giao diện đã xem ở 390px và 1440px.
- Khác biệt ở cấp 4 xuất hiện ở nơi thứ hai thì đề xuất đưa lên cấp 2 hoặc 3, rồi xóa hai dòng riêng.

`npm run test:arch` báo lỗi khi link tới mẫu bị hỏng, và cảnh báo khi component chung chưa được ghi hoặc mẫu quá dài. Vì vậy mẫu luôn viết dạng link, không viết tên trơn.

## Luồng xuyên suốt

Làm một tính năng từ database tới màn hình thì đi theo thứ tự này. Mẫu là luồng trích yêu cầu.

| Bước | Mẫu |
|---|---|
| 1. Bảng | [001-base.sql](../backend/src/main/resources/db/changes/001-base.sql) |
| 2. Entity và repo | [Extraction](../backend/src/main/java/vn/antova/aihub/entity/Extraction.java), [ExtractionRepo](../backend/src/main/java/vn/antova/aihub/repo/ExtractionRepo.java) |
| 3. Logic và service | [ExtractionLogic](../backend/src/main/java/vn/antova/aihub/logic/ExtractionLogic.java), [ExtractionService](../backend/src/main/java/vn/antova/aihub/service/ExtractionService.java) |
| 4. FastAPI và job, nếu có gọi AI | [router.py](../ai-service/app/requirements/router.py), [AiClient](../backend/src/main/java/vn/antova/common/ai/AiClient.java), [ExtractionJob](../backend/src/main/java/vn/antova/aihub/job/ExtractionJob.java) |
| 5. Controller và test | [ExtractionController](../backend/src/main/java/vn/antova/aihub/controller/ExtractionController.java), [ApiTest](../backend/src/test/java/vn/antova/ApiTest.java) |
| 6. Kiểu và hàm gọi API | [api.ts](../frontend/src/lib/api.ts) |
| 7. Màn hình | [tender-detail](../frontend/src/screens/tender-detail/) |
