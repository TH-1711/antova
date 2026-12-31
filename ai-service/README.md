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

## Chấm một bộ hồ sơ

Bản thử, chạy bằng lệnh. Chưa có endpoint, backend chưa gọi.

```
.venv/bin/python -m app.pipeline.dossier --tender IB2600642489 --hsmt <các file> --company <các file> --out <thư mục>
```

Nhận PDF, kể cả bản scan, và `.txt` ngăn trang bằng ký tự form feed. Thêm `--llm claude-cli` khi chưa có khóa. Kết quả in ra màn hình và ghi vào `score.json`.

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
| `notFound[]` | Bảng kiểm: mã các loại yêu cầu mà gói nào cũng nêu một lần (danh sách `ONCE_PER_TENDER` trong `requirements/merge.py`) nhưng không phần nào của HSMT cho ra. Nghĩa là "chưa tìm thấy trong phần đã đọc", không phải "HSMT không có". Danh sách loại chưa được chuyên gia đấu thầu duyệt |

- Một phần đọc lỗi thì cả lần trích là lỗi, không trả danh sách thiếu.
- Quá 55 giây thì trả 504, vì backend chỉ chờ 60 giây. HSMT mẫu 171 trang mất 32 tới 35 giây khi đo qua lệnh `claude`, khoảng 102.000 token vào và 37.000 tới 40.000 token ra. Chưa đo bằng khóa API.
- Chỉ đọc Chương II, III, V. HSMT không có tiêu đề ba chương này thì báo lỗi 422.

## Hỏi đáp HSMT

`POST /v1/answers` chỉ gửi mô hình các trang liên quan tới câu hỏi, tối đa 24.000 ký tự, chọn bằng cách so chữ (BM25) trong `app/etl/relevance.py`. Câu hỏi không dấu cũng tìm được.

So chữ không hiểu lời nói thường, nên HSMT dài hơn mức đó thì một mô hình nhỏ viết lại câu hỏi theo thuật ngữ đấu thầu trước khi tìm (`app/answers/rewriting.py`). Trang tìm bằng câu hỏi gốc giữ một nửa chỗ, trang tìm bằng thuật ngữ dùng phần còn lại.

- Mô hình nhỏ chỉ thấy câu hỏi. Mô hình trả lời vẫn nhận câu hỏi gốc.
- Quá 4 giây (8 giây với SmartBot) hoặc lỗi thì tìm bằng câu hỏi gốc và ghi một dòng cảnh báo. Người dùng vẫn có câu trả lời.
- Đổi mô hình bằng `ANTOVA_LLM_REWRITE_MODEL`. Để trống thì dùng mặc định trong `app/config.py`.

### Tìm theo điều khoản và giải thích

Đặt `ANTOVA_TOVABOT_SEARCH=clauses`. Mặc định là `pages`, tức cách tìm theo trang ở trên.

- **Cắt:** HSMT được cắt thành điều khoản (`app/etl/clauses.py`): khoản đánh số của Chương I như 18.8, dòng `E-CDNT 18.2` của bảng dữ liệu, các đoạn còn lại gộp tới 1.500 ký tự.
- **Nối:** code đọc "Mục 18.8 E-CDNT", "Mục 18.2 E-BDL", "Mục 2 Chương III", và ghép mỗi dòng bảng dữ liệu với mục cùng số (`app/etl/links.py`). Bước này không gọi mô hình.
- **Tìm:** so chữ chọn 8 điều khoản khởi đầu, rồi đi theo dẫn chiếu tối đa 2 bước (`app/embedding/retrieve.py`). Có máy chủ vector thì vector bỏ thêm một phiếu, xem mục Vector bên dưới. Vẫn gửi tối đa 24.000 ký tự.
- **Câu trích** phải nằm trong một điều khoản đã gửi, ở đúng trang. Mỗi điều khoản được gửi dưới một dòng tên bắt đầu bằng `##`, dòng này không được chép vào câu trích.
- **Dòng E-CDNT đi ngay sau mục của nó** trong phần gửi cho mô hình, vì hai chỗ là một quy định: Chương I nêu luật chung, dòng E-CDNT ghi giá trị của gói thầu.
- **Kết quả có thêm `explanation`,** do code dựng, không phải lời mô hình (`app/embedding/trace.py`):

| Trường | Cho biết |
|---|---|
| `evidence` | Các điều khoản đã đọc, tìm ra bằng cách nào (`TEXT`, `MEANING` là theo vector, `NUMBER`, `LINK`, `ALL`), điều khoản nào được dẫn. `sent` là false với điều khoản nằm trên đường dẫn chiếu nhưng dài quá nên không gửi |
| `paths` | Các dẫn chiếu đã đi qua, kèm trang và chữ trên trang |
| `scope` | Đã tìm bao nhiêu điều khoản, ở chương nào, bao nhiêu dẫn chiếu chưa có đích |
| `flags` | Chỗ cần người kiểm: `FROM_SCAN`, `VALUE_LEFT_BLANK`, `UNRESOLVED_LINK`, `PAIRED_ROW_NOT_CITED` (dẫn mục mà bỏ dòng E-CDNT đi kèm), `NUMBER_WITHOUT_QUOTE`, `ASKED_AGAIN` (đã hỏi lại mô hình), `LAW_NOT_IN_FORCE` |
| `experience` | Chỉ có ở câu hỏi về kinh nghiệm: đã có bao nhiêu ca trượt để chọn, ca nào được gửi, ca nào câu trả lời dùng |
| `laws` | Văn bản luật mà điều khoản được dẫn nhắc tới, kèm trang, chữ trên trang và trạng thái hiệu lực. Chỉ có khi có văn bản được nhắc |

- **Hỏi lại:** câu trả lời dẫn một mục của Chương I mà bỏ dòng E-CDNT ghi giá trị của gói thầu, và dòng đó đã được gửi, thì mô hình được hỏi lại một lần nếu lần đầu xong trong 20 giây. Lần hai chỉ được nhận khi nó dẫn đúng dòng bị bỏ sót. Lần hai lỗi, không dẫn dòng đó, hoặc về sau mốc 50 giây tính từ lúc bắt đầu thì giữ lần đầu kèm cờ `PAIRED_ROW_NOT_CITED`.
- **Câu hỏi về kinh nghiệm:** câu có cụm như "từng trượt", "bài học", "rút kinh nghiệm", "lần trước", viết có dấu hay không dấu (`app/embedding/experience.py`), thì các ca trượt backend gửi kèm (`lossCases`) được đưa cho mô hình, tối đa 5 ca. Mô hình ghi id ca đã dùng vào `caseIds`, code kiểm id đó có trong danh sách đã gửi. Câu trả lời dựa trên ca trượt được phép không có câu trích từ HSMT. Câu hỏi khác không nhận ca trượt.
- **Văn bản luật:** code đọc chỗ điều khoản nhắc "Nghị định số 24/2024/NĐ-CP", "Điều 16 Luật Đấu thầu" (`app/etl/laws.py`). Văn bản đã nạp qua `PUT /v1/knowledge-items/{id}` thì có trạng thái `IN_FORCE` hoặc `NOT_IN_FORCE` tính tới ngày trả lời, chưa nạp thì `NOT_LOADED`. Hệ thống chỉ trích và báo hiệu lực, không diễn giải luật. Chưa có nguồn văn bản luật nào được nạp.
- **Giới hạn:** dẫn chiếu tới biểu mẫu và E-ĐKC chưa được nối. Một dòng dài hơn 24.000 ký tự thành một điều khoản không bao giờ được gửi. Văn bản luật chỉ nhận Luật, Nghị định, Thông tư có số, và "Luật Đấu thầu" không số. Chương I chỉ tách được khoản khi chữ còn dấu ô bảng, hoặc khoản đầu nằm cùng dòng với tên mục. Trang scan không được đánh dấu khi đi qua backend, vì backend chưa gửi trường `scanned`, nên cờ `FROM_SCAN` chỉ bật khi gọi thẳng dịch vụ này.
- **Đã đo:** HSMT mẫu 171 trang ra 317 điều khoản và 116 quan hệ. Với bốn câu hỏi về bảo đảm dự thầu, cách này lấy đủ bốn điều khoản liên quan ở cả bốn câu, còn tìm theo trang lần nào cũng thiếu trang 40. Phép đo đó không có bước viết lại câu hỏi.
- **Đã thử với SmartBot thật (31/12/2026):** 18 câu tự đặt trên HSMT mẫu (`seed/tovabot/cau_hoi.json`, chưa được người soát), mỗi câu hai lượt, có bước viết lại câu hỏi. Một câu chỉ tính đúng khi đúng ở cả hai lượt.

| Cách tìm | Đúng | 10 câu dùng chữ của HSMT | 8 câu lời thường | Gửi đủ trang có đáp án |
|---|---|---|---|---|
| Theo trang | 10 trên 18 | 7 | 3 | 13 trên 18 |
| Theo điều khoản và dẫn chiếu | 12 trên 18 | 10 | 2 | 16 trên 18 |
| Thêm vector BGE-M3 | 15 trên 18 | 10 | 5 | 18 trên 18 |

- **Riêng khâu tìm, không gọi mô hình,** trên 8 câu lời thường: không viết lại câu hỏi thì số câu gửi đủ trang là 1, 2 và 8 theo thứ tự ba cách trên. Có SmartBot viết lại câu hỏi (trung bình 1,6 giây) thì là 4, 6 và 8.
- **Thời gian:** phần lớn câu trả lời mất 3 tới 8 giây, lâu nhất 21 giây ở lượt có hỏi lại.
- **Cờ không phải là bộ phát hiện câu sai.** Ở hai cách tìm theo điều khoản, 7 trên 13 câu trả lời sai có ít nhất một cờ, và 10 trên 55 câu trả lời đúng cũng có cờ.
- **Còn sai:** câu 13 và 15 (mô hình trả lời theo luật chung của Chương I dù đã có dòng E-CDNT), câu 18 (mô hình đưa câu trích không có trong hồ sơ ở cả bốn lượt đo, chạy riêng lại thì đạt).
- **Giới hạn của phép đo:** 18 câu do người viết mã tự đặt, một HSMT, hai lượt. Đủ để thấy hướng, chưa đủ để kết luận con số. Chưa đo trên bộ 19 câu của TovaBot vì bộ đó không có trong repo.
- **Đo lại:** `.venv/bin/python -m app.pipeline.tovabot <hsmt.pdf> ../seed/tovabot/cau_hoi.json --runs 2`. Đặt `ANTOVA_EMBEDDER_URL` thì có thêm cấu hình vector.

### Vector

Đặt `ANTOVA_EMBEDDER_URL` trỏ tới một máy chủ tính vector trong mạng nội bộ, nhận `POST /v1/embeddings` kiểu OpenAI (TEI, Infinity, vLLM, Ollama đều có). Mô hình mặc định là `BAAI/bge-m3`, đổi bằng `ANTOVA_EMBEDDER_MODEL`. Để trống thì khâu tìm chỉ dùng chữ và dẫn chiếu.

- **Khi nạp:** mỗi điều khoản một vector, tính trên đường dẫn mục cộng nguyên văn, lưu vào `ai.node_vector` bằng pgvector. Bảng và extension chỉ được tạo khi có vector đầu tiên.
- **Khi hỏi:** câu hỏi được tính vector, 20 điều khoản gần nhất bỏ một phiếu xếp hạng, cộng với hai phiếu so chữ. Điều khoản không trùng chữ nào mà vẫn được chọn thì ghi `MEANING`.
- **Lỗi hoặc chậm** (quá 3 giây khi hỏi, 40 giây khi nạp) thì bỏ phiếu này, câu trả lời vẫn chạy bằng chữ.
- **Chỉ có tác dụng** khi backend gửi `companyId`, `tenderId` và HSMT đã được nạp bằng `POST /v1/document-indexes`.
- **Chưa có** container máy chủ vector trong `docker-compose.yml`. Số đo bên dưới lấy từ một máy chủ BGE-M3 tạm chạy trên máy phát triển (Apple GPU): nạp 317 điều khoản mất 28 giây, mỗi câu hỏi thêm 45 tới 90 ms. Trên máy không có GPU, việc nạp nhiều khả năng vượt 40 giây và HSMT sẽ không có vector.

### Chỉ mục HSMT

`POST /v1/document-indexes` nhận `companyId`, `tenderId`, `pages`, cắt và nối HSMT rồi lưu lại. Lệnh không gọi mô hình, nên chạy giống nhau ở `mock` và `api`.

- **Lưu ở đâu:** schema `ai` của PostgreSQL khi có `ANTOVA_AI_DATABASE_URL` (bảng `ai.document`, `ai.node`, `ai.edge`, `ai.trace`, dịch vụ tự tạo). Không có biến này thì giữ trong bộ nhớ và mất khi tắt dịch vụ.
- **Chỉ mục là bản sao, không phải bản gốc.** `POST /v1/answers` nhận thêm `companyId` và `tenderId` (tùy chọn). Câu trả lời chỉ dùng chỉ mục khi nó được dựng từ đúng các trang gửi kèm câu hỏi, so bằng mã băm nội dung. Khác thì cắt trong bộ nhớ từ các trang đó. Câu trả lời không bao giờ ghi chỉ mục, chỉ lệnh nạp mới ghi. Nhờ vậy một lệnh nạp cũ về muộn không làm câu trả lời đọc bản cũ, và một câu hỏi gửi kèm trang cũ không xóa mất vector của bản mới.
- **Database lỗi** thì câu trả lời vẫn chạy bằng cách cắt trong bộ nhớ, mỗi lần đọc chỉ chờ kết nối tối đa 2 giây. Riêng lệnh nạp thì trả 503 kèm lời báo. Lưu vector lỗi, ví dụ tài khoản database không được tạo extension `vector`, thì chỉ mục vẫn được lưu và `vectors` là 0.
- **Vết:** mỗi câu trả lời có `companyId` và `tenderId` ghi một dòng vào `ai.trace`: mã điều khoản đã gửi, mã điều khoản được dẫn, các cờ, thời gian tìm. Không ghi câu hỏi hay nội dung hồ sơ.
- **Chế độ `mock`:** câu trả lời vẫn là mẫu, nhưng `explanation` là thật vì khâu tìm không cần mô hình.
- **Đã đo trên HSMT mẫu 171 trang, PostgreSQL chạy trên máy:** nạp lần đầu 53 ms (317 điều khoản, 116 quan hệ), nạp lại cùng nội dung 14 ms, sau khi khởi động lại dịch vụ một câu hỏi đọc từ chỉ mục mất 37 ms ở chế độ `mock`.

### Nạp văn bản luật

`PUT /v1/knowledge-items/{id}` thêm hoặc thay một văn bản luật, `DELETE /v1/knowledge-items/{id}` gỡ nó. Gọi lại nhiều lần vẫn ra một kết quả. Văn bản luật dùng chung cho mọi công ty.

| Trường | Ví dụ |
|---|---|
| `kind` | `LAW`, hiện chỉ nhận giá trị này |
| `code` | Cách HSMT gọi văn bản: `24/2024/NĐ-CP`, hoặc `Luật Đấu thầu` khi HSMT không ghi số |
| `title` | Tên văn bản |
| `validFrom`, `validTo` | Ngày có và hết hiệu lực. `validTo` để trống khi còn hiệu lực |

Chỉ lưu ngày hiệu lực, không lưu và không diễn giải nội dung. Backend chưa có bảng luật nên chưa nơi nào gọi API này.

### Giải thích cho cảnh báo rủi ro

`POST /v1/risk-scans` trả thêm `explanation` cho từng cảnh báo, do code dựng từ chính request:

| Trường | Cho biết |
|---|---|
| `lossCase` | Ca trượt mà cảnh báo dựa vào, nguyên văn như backend gửi |
| `requirement` | Yêu cầu có câu trích mà cảnh báo dẫn. Trống khi hai yêu cầu có cùng câu trích nên không phân biệt được |
| `sameCategory` | Ca cũ có cùng lĩnh vực với gói thầu này không |
| `checks` | Phần code đã kiểm: `LOSS_CASE_EXISTS`, `QUOTE_IN_REQUIREMENT`. Phần còn lại của cảnh báo là nhận định của mô hình |

### Trả lời bằng VNPT SmartBot

Đặt `ANTOVA_LLM_TOVABOT=smartbot` và đủ bốn biến `ANTOVA_VNPT_SMARTBOT_*`. Thiếu biến nào thì dịch vụ không khởi động. Mã nằm ở `app/llm/smartbot.py`.

- **Phạm vi:** chỉ TovaBot, gồm cả bước viết lại câu hỏi. Tính năng khác vẫn theo `ANTOVA_AI_MODE`.
- **Khi lỗi:** quá tải, lỗi máy chủ, mất kết nối hoặc im lặng quá 20 giây thì gọi lại, tối đa 3 lần, nghỉ khoảng 1 rồi 2 giây. Tất cả nằm trong 50 giây. Sai khóa hoặc nội dung quá dài thì báo lỗi ngay.
- **Không có dự phòng:** hết lượt gọi lại thì báo lỗi, không chuyển sang Claude hay dữ liệu mẫu. Claude chỉ dùng khi phát triển, bằng `ANTOVA_LLM_TOVABOT=claude`.
- **Cài đặt trên trang SmartBot:** tạo bot bằng mẫu Trợ lý GenAI, rồi bật **Cài đặt > Tri thức nâng cao > Tính năng truyền Prompt trong API**. Chưa bật thì bot bỏ qua lời dặn. Không cần tải tài liệu lên bot.
- **Giới hạn:** nội dung gửi đi tối đa 90.000 ký tự. Đã đo: 100.000 vẫn đọc đủ, 120.000 thì bot trả lời hỏng mà không báo lỗi.
- **Dữ liệu:** trang HSMT và năng lực công ty được gửi tới VNPT, sau khi che như khi gửi tới Claude. Mỗi lượt dùng một phiên mới.
