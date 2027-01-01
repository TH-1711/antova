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
| `--llm smartbot` | Gọi VNPT SmartBot bằng bốn biến `ANTOVA_VNPT_SMARTBOT_*`. Chưa đo chất lượng trích trên HSMT thật |
| `--reader pdfplumber` (mặc định) | Đọc nhanh, khoảng 10 giây cho 171 trang |
| `--reader docling` | Cần cài thêm Docling. Để thử khi pdfplumber đọc bảng không tốt. Khoảng 4 phút cho 171 trang, lần đầu tải thêm mô hình. Có thể bỏ sót chữ ở bảng kéo qua nhiều trang, xem cảnh báo "were dropped from the table" |

Biến môi trường, đặt trong `.env` ở thư mục gốc:

| Biến | Ý nghĩa |
|---|---|
| `ANTOVA_LLM_API_KEY` | Bắt buộc với `--llm api` |
| `ANTOVA_LLM_MODEL` | Để trống thì dùng mô hình mặc định trong `app/config.py` |

Lệnh này luôn gọi mô hình thật, bất kể `ANTOVA_AI_MODE`, và gửi phần HSMT đọc được ra ngoài sau khi che số điện thoại, email và số giấy tờ tùy thân. Chỉ dùng với HSMT công khai.

## Kết quả

| File | Nội dung |
|---|---|
| `summary.md` | Bản tóm tắt cho người đọc, dựng bằng code từ JSON |
| `requirements.json` | Các yêu cầu, câu bị chặn ở lần đầu (`blocked_first`), lỗi từng phần, token của lần chạy này |
| `calls.jsonl` | Token và thời gian từng lượt gọi, cộng dồn qua các lần chạy |
| `cache/` | Câu trả lời đã nhận. Chạy lại không gọi lại phần đã xong. Xóa thư mục này để hỏi lại từ đầu |

- Câu trích không có trên trang, sai số hoặc nằm trong ví dụ thì vào mục "Cần người xem", không bị bỏ đi.
- Mức hậu quả tra theo bảng tạm ở `app/rules/severity.yaml`, chưa có người chuyên môn duyệt. "Cần xác nhận" là loại yêu cầu chưa có trong bảng.
- Một phần đọc lỗi thì lệnh kết thúc với mã 1 và ghi tên phần đó ở đầu bản tóm tắt. Chạy lại chỉ gọi phần còn thiếu.
- Chưa đọc được PDF scan. Bộ prompt mới thử trên một HSMT.

## Chấm một bộ hồ sơ

Bản thử, chạy bằng lệnh. Chưa có endpoint, backend chưa gọi.

```
.venv/bin/python -m app.pipeline.dossier --tender IB2600642489 --hsmt <các file> --company <các file> --out <thư mục>
```

Nhận PDF, kể cả bản scan, và `.txt` ngăn trang bằng ký tự form feed. Thêm `--llm smartbot` để dùng VNPT SmartBot thay cho khóa Claude. Kết quả in ra màn hình và ghi vào `score.json`.

AI chỉ tìm chỗ trong giấy tờ công ty trả lời từng yêu cầu. Code đối chiếu câu trích, rồi so số:

- Không thấy căn cứ, câu trích sai, khác đơn vị, hai giấy tờ ghi khác nhau, hoặc thời hạn tính từ mốc khác: **Chưa rõ**, không phải Không đạt.
- Yêu cầu không có con số thì dựa vào cách AI hiểu chữ, nên có `confirm: true`. Số đọc từ bản scan cũng vậy.
- Giấy tờ ghi mã của gói khác bị bỏ qua và được nêu tên trong `ignored_files`.
- Giá dự thầu mà code nhận ra được che trước khi gửi cho mô hình.
- Bảo đảm dự thầu và hiệu lực hồ sơ là mức tối thiểu, theo E-CDNT 17.1 và 18.3.

Chưa kiểm: chữ ký, tên đơn vị thụ hưởng, ngày ký bảo lãnh, thời hạn ghi bằng ngày hết hạn, hồ sơ liên danh.

Đo lại với đáp án mẫu, mỗi bộ chạy ba lần: `.venv/bin/python -m app.pipeline.measure <thư mục seed> --out <thư mục mới>`. `given` dùng yêu cầu của đáp án, `full` trích lại từ HSMT.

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

`POST /v1/answers` chỉ gửi mô hình các trang liên quan tới câu hỏi, tối đa 24.000 ký tự, chọn bằng cách so chữ (BM25) trong `app/etl/relevance.py`. Câu hỏi không dấu cũng tìm được.

So chữ không hiểu lời nói thường, nên HSMT dài hơn mức đó thì một mô hình nhỏ viết lại câu hỏi theo thuật ngữ đấu thầu trước khi tìm (`app/answers/rewriting.py`). Trang tìm bằng câu hỏi gốc giữ một nửa chỗ, trang tìm bằng thuật ngữ dùng phần còn lại.

- Mô hình nhỏ chỉ thấy câu hỏi. Mô hình trả lời vẫn nhận câu hỏi gốc.
- Quá 4 giây (8 giây với SmartBot) hoặc lỗi thì tìm bằng câu hỏi gốc và ghi một dòng cảnh báo. Người dùng vẫn có câu trả lời.
- Đổi mô hình bằng `ANTOVA_LLM_REWRITE_MODEL`. Để trống thì dùng mặc định trong `app/config.py`.

### Trả lời bằng VNPT SmartBot

Đặt `ANTOVA_LLM_TOVABOT=smartbot` và đủ bốn biến `ANTOVA_VNPT_SMARTBOT_*`. Thiếu biến nào thì dịch vụ không khởi động. Mã nằm ở `app/llm/smartbot.py`.

- **Phạm vi:** chỉ TovaBot, gồm cả bước viết lại câu hỏi. Tính năng khác vẫn theo `ANTOVA_AI_MODE`.
- **Khi lỗi:** quá tải, lỗi máy chủ, mất kết nối hoặc im lặng quá 20 giây thì gọi lại, tối đa 3 lần, nghỉ khoảng 1 rồi 2 giây. Tất cả nằm trong 50 giây. Sai khóa hoặc nội dung quá dài thì báo lỗi ngay.
- **Không có dự phòng:** hết lượt gọi lại thì báo lỗi, không chuyển sang Claude hay dữ liệu mẫu. Claude chỉ dùng khi phát triển, bằng `ANTOVA_LLM_TOVABOT=claude`.
- **Cài đặt trên trang SmartBot:** tạo bot bằng mẫu Trợ lý GenAI, rồi bật **Cài đặt > Tri thức nâng cao > Tính năng truyền Prompt trong API**. Chưa bật thì bot bỏ qua lời dặn. Không cần tải tài liệu lên bot.
- **Giới hạn:** nội dung gửi đi tối đa 90.000 ký tự. Đã đo: 100.000 vẫn đọc đủ, 120.000 thì bot trả lời hỏng mà không báo lỗi.
- **Dữ liệu:** trang HSMT và năng lực công ty được gửi tới VNPT, sau khi che như khi gửi tới Claude. Mỗi lượt dùng một phiên mới.

## Bộ luật và mô hình kiểm duyệt

Luật nằm trong `app/rules/*.yaml`, không nằm trong mã. Sửa file rồi khởi động lại dịch vụ. Khóa viết sai, khóa lặp, mã lỗi hay tên tiêu chí không có thật thì dịch vụ không khởi động. Regex sai cú pháp cũng vậy, còn regex đúng cú pháp mà sai ý thì chỉ test mới bắt được.

| File | Nội dung |
|---|---|
| `guardrail.yaml` | Câu ra lệnh cho AI trong HSMT, giá dự thầu, cách đọc số, dữ liệu phải che |
| `severity.yaml` | Mức hậu quả của từng loại tiêu chí |
| `scoring.yaml` | Từ vựng khi đọc giấy tờ công ty |

Lời báo cho người dùng vẫn ở `app/text/*_vi.json`.

Regex chỉ bắt được cách viết đã biết. Đặt `ANTOVA_GUARDRAIL_MODERATOR=smartbot` thì khi mở một lượt soạn (`POST /v1/agent-runs`), SmartBot đọc thêm các yêu cầu của HSMT, theo `guide` và `examples` của luật trong `guardrail.yaml`. Mã nằm ở `app/service/moderation.py`.

- **Chỉ thêm, không bớt:** trang mà regex đã báo thì vẫn bị báo, dù mô hình nói sạch. Mô hình đọc chính đoạn chữ kẻ tấn công viết, nên không được quyền gỡ.
- **Phải có căn cứ:** phát hiện của mô hình chỉ được tính khi câu trích có thật ở đúng trang và dài từ 8 ký tự. Phát hiện hỏng bị bỏ riêng, các phát hiện khác vẫn tính.
- **Chỉ đọc tài liệu công khai:** mô hình nhận tên, điều kiện và câu trích của các yêu cầu mà những agent được chọn sẽ đọc. Ghi chú và năng lực công ty không được gửi. Luật về giá dự thầu không có `guide`, nên không bao giờ tới mô hình.
- **Khi SmartBot lỗi, trả lời sai dạng hoặc quá 15 giây:** ghi một dòng cảnh báo và chỉ dùng regex cho phần đó. Lượt soạn vẫn mở.
- **Mỗi lượt soạn hỏi một lần**, cho mọi agent. Quá 40.000 ký tự thì chia phần và hỏi cùng lúc, vẫn trong 15 giây.
- Trang bị báo thì lượt soạn bị từ chối với `INPUT_REJECTED`, như khi regex báo. Người dùng chưa có cách bỏ qua một phát hiện sai, ngoài việc tắt biến này.
- Chưa đo trên SmartBot thật: tỉ lệ báo nhầm trên HSMT bình thường.
