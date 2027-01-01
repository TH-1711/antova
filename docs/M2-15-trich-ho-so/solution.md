# M2-15: Trích hồ sơ năng lực

Từ một file PDF trong kho năng lực, đề xuất chỉ số kèm trang và câu trích. Người dùng duyệt rồi mới lưu. Luồng chi tiết: [sequence.md](sequence.md).

## Cách làm và lý do

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Đề xuất không tự lưu, lưu bằng `POST /api/v1/capabilities/facts` sẵn có | Chỉ số chưa xác nhận vẫn được gửi cho AI soạn hồ sơ, nên số chưa ai xem không được vào database | Tự lưu ở trạng thái chưa xác nhận |
| Gọi trực tiếp, không qua job | Người dùng chờ ngay trên màn hình, không có bảng mới | Bảng lần chạy và job |
| Giá trị lấy từ chữ trong câu trích | "1,2 tỷ" luôn thành 1.200.000.000, dù mô hình trả 1,2 | Tin con số mô hình trả |
| Đề xuất sai bị bỏ và đếm trong `dropped` | Một câu trích sai không làm mất các đề xuất đúng | Coi cả lần chạy là lỗi |
| Số hợp đồng, số nhân sự chỉ trích khi giấy tờ ghi sẵn | Đếm trên một file dễ thiếu | Mô hình tự đếm |

## Endpoint

| Nơi | Endpoint | Trả về |
|---|---|---|
| Backend, chỉ `ADMIN` | `POST /api/v1/capabilities/files/{id}/extractions` | `{aiMode, facts[], dropped, unreadPages[]}` |
| ai-service | `POST /v1/company-facts`, body `{pages}` | `{mode, facts[], dropped}` |

Mỗi phần tử của `facts`: `field`, `name`, `value`, `unit`, `page`, `quote`, `scanned`. Minh chứng `{fileId, page}` do giao diện gắn khi lưu.

| Lỗi | HTTP | Khi nào |
|---|---|---|
| `file_not_pdf` | 400 | File là ảnh |
| `not_found` | 404 | File không có hoặc của công ty khác |
| `ai_unavailable` | 502 | Không đọc được PDF, giấy tờ quá dài (hơn 40.000 ký tự), hoặc AI lỗi. Lời báo nói rõ |

## Dữ liệu ra ngoài

- Giá dự thầu được cắt trước khi gửi cho mô hình; số căn cước, điện thoại, email, mã số thuế, tài khoản được che ở cửa gửi `app/llm/outbound.py`.
- Chế độ `api` cần `ANTOVA_LLM_FOREIGN=on`: chữ trong giấy tờ công ty đi tới mô hình nước ngoài.
- Có khóa SmartReader thì trang scan được gửi sang VNPT dưới dạng ảnh, không cắt hay che được.

## Đã kiểm

- ai-service: `tests/test_company_facts.py`. Backend: `CapabilityExtractionTest`.
- Chạy đầu-cuối trên trình duyệt ở chế độ `mock` với PostgreSQL local: trích, xem đề xuất, lưu, chỉ số hiện "Chưa xác nhận".

## Chưa làm, chưa kiểm

- Chưa chạy với mô hình thật, nên chưa đo được đề xuất đúng tới đâu.
- Chưa dùng V Swift. Bước đọc dùng cùng mô hình với phần còn lại của ai-service.
- Không đề xuất `missingDocs` và ngày hết hạn.
- Chỉ đọc PDF, chưa đọc ảnh JPG, PNG.
- Đổi tab thì mất danh sách đề xuất, muốn xem lại phải trích lại.
