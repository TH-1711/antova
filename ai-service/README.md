# AI service

Dịch vụ FastAPI nội bộ của ANTOVA. Cách chạy cả hệ thống nằm ở [README gốc](../README.md), quy ước viết mã ở [fastapi.md](../.agent/skills/api-design/references/fastapi.md).

## Trích yêu cầu từ một HSMT dạng PDF

Chạy bằng một lệnh, không cần database hay backend. Giao diện vẫn nhận HSMT dạng chữ và dùng endpoint ở mục cuối.

Cài một lần, trong `ai-service` (đã chạy `npm run setup` thì bỏ qua):

```
python3.12 -m venv .venv
.venv/bin/pip install -r requirements-dev.txt
```

Muốn dùng `--reader docling` thì cài thêm `requirements-docling.txt`, hơn 1 GB. Bản chạy trên máy chủ không cần.

Chạy:

```
.venv/bin/python -m app.pipeline.hsmt duong-dan/hsmt.pdf
```

| Tùy chọn | Ý nghĩa |
|---|---|
| `--out` | Thư mục kết quả. Mặc định là `output` cạnh file PDF |
| `--llm api` (mặc định) | Gọi Claude bằng khóa trong `.env`. Có tính phí |
| `--llm claude-cli` | Gọi lệnh `claude` đã đăng nhập trên máy. Chỉ để thử tạm khi chưa có khóa |
| `--reader pdfplumber` (mặc định) | Đọc nhanh, khoảng 10 giây cho 171 trang |
| `--reader docling` | Cần cài thêm Docling. Để thử khi pdfplumber đọc bảng không tốt. Khoảng 4 phút cho 171 trang, lần đầu tải thêm mô hình. Có thể bỏ sót chữ ở bảng kéo qua nhiều trang, xem cảnh báo "were dropped from the table" |

Biến môi trường, đặt trong `.env` ở thư mục gốc:

| Biến | Ý nghĩa |
|---|---|
| `ANTOVA_LLM_API_KEY` | Bắt buộc với `--llm api` |
| `ANTOVA_LLM_MODEL` | Để trống thì dùng mô hình mặc định trong `app/config.py` |

Lệnh này luôn gọi mô hình thật, bất kể `ANTOVA_AI_MODE`, và gửi phần HSMT đọc được ra ngoài sau khi che số điện thoại, email và số căn cước. Chỉ dùng với HSMT công khai.

## Kết quả

| File | Nội dung |
|---|---|
| `summary.md` | Bản tóm tắt cho người đọc, dựng bằng code từ JSON |
| `requirements.json` | Các yêu cầu, câu bị chặn ở lần đầu (`blocked_first`), lỗi từng phần, token của lần chạy này |
| `calls.jsonl` | Token và thời gian từng lượt gọi, cộng dồn qua các lần chạy |
| `cache/` | Câu trả lời đã nhận. Chạy lại không gọi lại phần đã xong. Xóa thư mục này để hỏi lại từ đầu |

- Câu trích không có trên trang, sai số hoặc nằm trong ví dụ thì vào mục "Cần người xem", không bị bỏ đi.
- Mức hậu quả tra theo bảng tạm ở `app/requirements/severity.py`, chưa có người chuyên môn duyệt. "Cần xác nhận" là loại yêu cầu chưa có trong bảng.
- Một phần đọc lỗi thì lệnh kết thúc với mã 1 và ghi tên phần đó ở đầu bản tóm tắt. Chạy lại chỉ gọi phần còn thiếu.
- Chưa đọc được PDF scan. Bộ prompt mới thử trên một HSMT.

## HSMT dài trong sản phẩm

`POST /v1/requirement-extractions` tự chọn cách đọc. HSMT tới 12.000 ký tự thì hỏi một lượt như cũ. Dài hơn thì cắt theo Chương, Mục, hỏi song song, qua cổng chống bịa và gộp trùng như lệnh ở trên.

| Trường thêm, chỉ có ở HSMT dài | Dùng để |
|---|---|
| `requirements[].group`, `metric`, `op`, `value`, `unit`, `appliesTo`, `documents`, `sources` | Cho bộ chấm và để chia việc cho agent. Ngưỡng chưa chắc đúng thì không có `op`, `value`, `unit` |
| `needsReview[]`: `name`, `page`, `quote`, `reason` | Yêu cầu mà câu trích không tìm thấy trên trang. **Backend phải hiện cho người dùng**, vì chúng không nằm trong `requirements` |

- Một phần đọc lỗi thì cả lần trích là lỗi, không trả danh sách thiếu.
- Quá 55 giây thì trả 504, vì backend chỉ chờ 60 giây. HSMT mẫu 171 trang mất 32 tới 35 giây khi đo qua lệnh `claude`, khoảng 102.000 token vào và 37.000 tới 40.000 token ra. Chưa đo bằng khóa API.
- Chỉ đọc Chương II, III, V. HSMT không có tiêu đề ba chương này thì báo lỗi 422.

## Hỏi đáp HSMT

`POST /v1/answers` chỉ gửi mô hình các trang liên quan tới câu hỏi, tối đa 24.000 ký tự, chọn bằng cách so chữ (BM25) trong `app/etl/relevance.py`. Câu hỏi không dấu cũng tìm được. Cách này không hiểu từ đồng nghĩa.
