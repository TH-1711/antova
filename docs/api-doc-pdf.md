# API đọc PDF

`POST /v1/documents/pages` của `ai-service`. Nhận một file PDF, trả chữ theo từng trang. Chỉ backend gọi. Không gọi mô hình, không lưu file, chạy giống nhau ở chế độ `mock` và `api`. Chỉ ra mạng khi có khóa SmartReader, xem mục dưới.

## Cài thêm

Chạy lại `npm run setup` để có `pdfplumber`. Muốn đọc trang scan thì cài thêm tesseract và dữ liệu tiếng Việt:

```
brew install tesseract tesseract-lang          # macOS
apt-get install tesseract-ocr tesseract-ocr-vie # Debian, Ubuntu, Docker
```

Kiểm tra: `tesseract --list-langs` có dòng `vie`. Chưa cài thì trang có chữ vẫn đọc bình thường, trang scan nằm trong `unreadPages`.

## Đọc trang scan bằng VNPT SmartReader

Điền ba khóa trong `.env` ở thư mục gốc, rồi chạy lại `npm run dev:all`:

```
ANTOVA_SMARTREADER_ACCESS_TOKEN=
ANTOVA_SMARTREADER_TOKEN_ID=
ANTOVA_SMARTREADER_TOKEN_KEY=
```

Lấy token id và token key ở đúng mục **SmartReader** trên cổng cuộc thi. Khóa của SmartBot tải file lên được nhưng đọc chữ thì bị 401. Điền thiếu một trong ba thì dịch vụ không khởi động.

- **Để trống cả ba:** trang scan đọc bằng tesseract, không gửi gì ra ngoài.
- **Có khóa:** chỉ các trang scan được cắt ra gửi sang VNPT, mỗi lượt 5 trang. Trang có chữ vẫn đọc trên máy.
- **Lùi về tesseract:** khi VNPT lỗi, quá 25 giây, trả thiếu trang, hoặc trang có độ tin cậy dưới 0,9. Vì vậy vẫn nên cài tesseract. Câu trả lời không đổi, chỉ log ghi `SmartReader failed` và số trang đã đọc.

Cách này đọc dấu tiếng Việt đúng hơn. Đo với Chương III gói An Giang (5 trang) mất 3,6 giây, 40 trang scan mất 7,9 giây. Chưa biết hạn mức gọi mỗi ngày.

**Chỉ gửi HSMT, là tài liệu công khai.** Giấy tờ công ty (bảo lãnh, báo cáo tài chính, căn cước) thì nhóm phải thống nhất trước, vì API này không tự phân biệt được.

## Gọi thử

Thân request là nội dung file, không phải multipart:

```
curl -X POST http://127.0.0.1:8000/v1/documents/pages \
  -H 'Content-Type: application/pdf' \
  --data-binary @seed/hsmt/IB2600642489_Chuong_III.pdf
```

```json
{
  "pageCount": 5,
  "pages": [{ "page": 1, "text": "Chương III. ...", "scanned": true }],
  "unreadPages": [{ "page": 4, "reason": "NOT_LEGIBLE", "detail": "Trang là bản scan, chữ quá mờ, ..." }]
}
```

Ví dụ trên rút gọn để cho thấy đủ các trường. Chạy thật với file này thì đọc được cả 5 trang.

| Trường | Ý nghĩa |
|---|---|
| `pages[].text` | Mỗi đoạn văn hoặc mỗi hàng của bảng nằm trên một dòng, các ô cách nhau bằng ` \| `. Trang trắng là chuỗi rỗng |
| `pages[].scanned` | Trang scan. Dấu `≥`, con số và dấu tiếng Việt có thể đọc sai |
| `unreadPages[].reason` | `OCR_NOT_INSTALLED`, `TIME_LIMIT`, `NOT_LEGIBLE`, `DAMAGED` |
| `unreadPages[].detail` | Câu tiếng Việt, hiện thẳng cho người dùng được |

## Lỗi của cả file

Thân lỗi là `{"detail": "...", "code": "..."}`. `detail` là chuỗi tiếng Việt nên `AiClient` hiện tại đọc được.

| Mã | `code` | Khi nào |
|---|---|---|
| 413 | `FILE_TOO_LARGE` | Quá 30 MB |
| 422 | `NOT_A_PDF` | Không phải PDF, hoặc hỏng |
| 422 | `PASSWORD_REQUIRED` | PDF có mật khẩu |
| 422 | `TOO_MANY_PAGES` | Quá 300 trang |
| 422 | `NO_READABLE_PAGE` | Không trang nào có chữ |
| 504 | `READING_TIMEOUT` | Quá 55 giây, để kịp trả lời trước mức 60 giây của `AiClient` |

## Việc bên backend

1. Nhận file từ giao diện, gửi nguyên nội dung sang API này. Spring mặc định chỉ cho file 1 MB, phải nâng lên 30 MB.
2. Lưu chữ theo trang. Nếu dùng tiếp cột `tender_document.content` thì ghép bằng ký tự `\f`, và **chèn trang rỗng cho mọi trang trong `unreadPages`**. Bỏ qua thì số trang phía sau bị lệch, căn cứ dẫn sai trang.
3. Lưu cả `scanned`, và gửi lại trong `pages` khi gọi trích yêu cầu. Bản trên `main` nhận trường này nhưng chưa dùng để tách yêu cầu cần người xem. Phần đó nằm ở nhánh `feat/agent-team`.
4. Báo cho người dùng các trang trong `unreadPages`, vì yêu cầu ở đó sẽ bị thiếu.
