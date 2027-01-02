# M3-07: Gói lĩnh vực có phiên bản

Sơ đồ: [sequence.md](sequence.md). Mẫu kiểm và cảnh báo: [M3-03](../M3-03-mau-kiem/solution.md).

## Bài toán

Bảng WBS: "[BE] Gói lĩnh vực: mẫu kiểm được duyệt thành phiên bản mới". Output: bảng gói lĩnh vực có phiên bản, AI Hub dùng bản mới nhất.

## Cách làm và vì sao

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Gói theo cặp công ty và lĩnh vực, đánh số 1, 2, 3 | Mẫu rút từ ca riêng cũng là riêng | Gói dùng chung cho mọi công ty |
| Mỗi bản là ảnh chụp mọi mẫu đang duyệt, theo thứ tự duyệt | Bản cũ đọc lại được, sửa hay xóa bản gốc không đổi nó | Bản chỉ trỏ tới mẫu |
| Duyệt, hoặc bỏ duyệt một mẫu đã duyệt, tạo bản mới. Duyệt lại mẫu đã duyệt hay từ chối bản nháp thì không | Số bản chỉ tăng khi nội dung đổi | Nút "phát hành" riêng |
| Duyệt khóa dòng công ty trước khi đọc | Duyệt cùng lúc thì xếp hàng, không bản nào thiếu mẫu | Để vấp ràng buộc unique: người dùng nhận 409 khó hiểu |
| AI Hub nhận điểm kiểm trong phần `lesson` của ca gốc | Không đổi hợp đồng với ai-service | Thêm trường mới vào `LossCase` của ai-service |

## API

`GET /api/v1/field-packs?category=<lĩnh vực>[&version=n]`

```json
{"data": {"category": "Phần mềm", "version": 2, "publishedAt": "…", "checks": [
  {"templateId": "…", "title": "…", "metric": "similar_contract_value", "requirementGroup": null,
   "op": ">=", "lossCaseId": "…", "lossCaseTitle": "…"}]}}
```

Chưa có bản nào thì `version` là 0 và `checks` rỗng. Thiếu `category` trả 400, `version` không tồn tại trả 404.

## AI Hub

Soạn nháp, TovaBot và agent lấy ca trượt qua `LossCaseService.supply`. Ca nào có mẫu trong bản **mới nhất** của lĩnh vực ca đó thì `lesson` được nối thêm:

```
Điểm kiểm đã duyệt (gói Phần mềm bản 2): <tên mẫu>; <tên mẫu>
```

Quét rủi ro (`relevant`) không đổi.

## Bảng

`field_pack_version` và `field_pack_check` (changeset 032). Khác `field_pack_item` của M1-11, là việc cần chuẩn bị dùng chung.

## Cách kiểm thử

`FieldPackTest.java` (phiên bản), `TemplateLessonTest.java` (AI Hub), `TemplateReviewEdgeTest.java` (duyệt cùng lúc).

## Chưa làm

- Chưa có màn xem các bản của gói.
- Mẫu đã duyệt mà ca gốc bị xóa, hoặc ca không nằm trong 30 ca gửi cho AI, thì AI Hub không nhận điểm kiểm đó. Cảnh báo vẫn chạy.
- Báo sớm (M1-11) chưa dùng gói này.
- Gói và cảnh báo còn giữ ID của ca đã xóa.
