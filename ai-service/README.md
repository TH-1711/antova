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
- **Nối:** code đọc "Mục 18.8 E-CDNT", "Mục 18.2 và 18.8 E-CDNT", "E-CDNT 18.2", "Mục 18.2 E-BDL", "Mục 2 Chương III", "Mục 2.2 của Chương III", và ghép mỗi dòng bảng dữ liệu với mục cùng số (`app/etl/links.py`). Bước này không gọi mô hình.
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

- **Hỏi lại:** câu trả lời dẫn một mục của Chương I mà bỏ dòng E-CDNT ghi giá trị của gói thầu, và dòng đó đã được gửi, thì mô hình được hỏi lại một lần nếu lần đầu xong trong 20 giây. Lần hai chỉ được nhận khi nó dẫn đúng dòng bị bỏ sót, bỏ sót ít dòng hơn lần đầu và vẫn giữ các ca trượt lần đầu đã dùng. Lần hai lỗi, không đạt các điều đó, hoặc về sau mốc 50 giây tính từ lúc bắt đầu thì giữ lần đầu kèm cờ `PAIRED_ROW_NOT_CITED`. Mốc 50 giây tính cho cả khâu tìm và lượt hỏi đầu, để backend (chờ 60 giây) không bỏ mất câu trả lời đã xong.
- **Câu hỏi về kinh nghiệm:** câu có cụm như "từng trượt", "bài học", "rút kinh nghiệm", "lần trước", viết có dấu hay không dấu (`app/embedding/experience.py`), thì các ca trượt backend gửi kèm (`lossCases`) được đưa cho mô hình, tối đa 5 ca. Mô hình ghi id ca đã dùng vào `caseIds`, code kiểm id đó có trong danh sách đã gửi. Câu trả lời dựa trên ca trượt được phép không có câu trích từ HSMT; khi đó response có `caseIds`, và backend chỉ nhận câu trả lời không có câu trích khi mọi id trong `caseIds` là ca chính nó đã gửi kèm câu hỏi. Câu hỏi khác không nhận ca trượt và response không có `caseIds`.
- **Văn bản luật:** code đọc chỗ điều khoản nhắc "Nghị định số 24/2024/NĐ-CP", "Điều 16 Luật Đấu thầu" (`app/etl/laws.py`). Văn bản đã nạp qua `PUT /v1/knowledge-items/{id}` thì có trạng thái `IN_FORCE` hoặc `NOT_IN_FORCE` tính tới ngày trả lời, chưa nạp thì `NOT_LOADED`. Hệ thống chỉ trích và báo hiệu lực, không diễn giải luật. Chưa có nguồn văn bản luật nào được nạp. "Ngày trả lời" là ngày theo giờ Việt Nam. Hai văn bản nạp cùng một `code` (luật mới và luật nó thay thế) thì bản đang có hiệu lực ở ngày đó được dùng. Luật Đấu thầu viết kèm năm hoặc ngày ban hành ("Luật Đấu thầu năm 2013", "Luật Đấu thầu ngày 23/6/2023") có `code` riêng là `Luật Đấu thầu năm YYYY`, nên muốn nó khớp thì nạp văn bản với đúng `code` đó. Số hiệu không hợp loại văn bản (ví dụ quyết định, hợp đồng đứng sau tên luật) thì không được báo là luật.
- **Giới hạn:** dẫn chiếu tới biểu mẫu và E-ĐKC chưa được nối. Một dòng dài hơn 24.000 ký tự thành một điều khoản không bao giờ được gửi. Văn bản luật chỉ nhận Luật, Nghị định, Thông tư có số, và "Luật Đấu thầu" không số. Chương I chỉ tách được khoản khi chữ còn dấu ô bảng, hoặc khoản đầu nằm cùng dòng với tên mục. Trang scan không được đánh dấu khi đi qua backend, vì backend chưa gửi trường `scanned`, nên cờ `FROM_SCAN` chỉ bật khi gọi thẳng dịch vụ này.
- **Đã đo:** HSMT mẫu 171 trang ra 317 điều khoản và 125 quan hệ. Với bốn câu hỏi về bảo đảm dự thầu, cách này lấy đủ bốn điều khoản liên quan ở cả bốn câu, còn tìm theo trang lần nào cũng thiếu trang 40. Phép đo đó không có bước viết lại câu hỏi.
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
- **Bảng trên đo trước lượt soát chéo ngày 31/12/2026.** Sau lượt đó mã đọc dẫn chiếu, đọc luật, cờ và lượt hỏi lại đã đổi (116 lên 125 quan hệ trên HSMT mẫu), và chưa đo lại với SmartBot. Riêng khâu tìm đã đo lại, số ở mục Vector.
- **Cột "Gửi đủ trang" thiên về cách tìm theo điều khoản:** một trang được tính là đã gửi khi có bất kỳ điều khoản nào trên trang đó được gửi, còn cách tìm theo trang gửi cả trang. Cột "Đúng" không bị ảnh hưởng.
- **Giới hạn của phép đo:** 18 câu do người viết mã tự đặt, một HSMT, hai lượt. Đủ để thấy hướng, chưa đủ để kết luận con số. Chưa đo trên bộ 19 câu của TovaBot vì bộ đó không có trong repo.
- **Đo lại:** `.venv/bin/python -m app.pipeline.tovabot <hsmt.pdf> ../seed/tovabot/cau_hoi.json --runs 2`. Đặt `ANTOVA_EMBEDDER_URL` thì có thêm cấu hình vector.

### Vector

Đặt `ANTOVA_EMBEDDER_URL` trỏ tới một máy chủ tính vector trong mạng nội bộ, nhận `POST /v1/embeddings` kiểu OpenAI (TEI, Infinity, vLLM, Ollama đều có). Mô hình mặc định là `BAAI/bge-m3`, đổi bằng `ANTOVA_EMBEDDER_MODEL`. Để trống thì khâu tìm chỉ dùng chữ và dẫn chiếu.

- **Container có sẵn:** `docker-compose.yml` có dịch vụ `embedder` chạy BGE-M3 bằng Text Embeddings Inference, mở cổng `127.0.0.1:8090`. Điền `ANTOVA_EMBEDDER_URL=http://127.0.0.1:8090` vào `.env` thì `npm run dev:all` tự bật nó và chọn image theo máy. Bật tay: `docker compose up -d embedder`, trên máy arm64 đặt thêm `ANTOVA_EMBEDDER_IMAGE_TAG=cpu-arm64-1.10.1`. `docker compose up` không nêu tên dịch vụ thì không bật nó.
- **Lần đầu** tải image (117 MB bản arm64) và mô hình khoảng 2,3 GB về volume `embedder-models`, trên máy phát triển mất khoảng 5 phút. Các lần sau sẵn sàng sau khoảng 20 giây.
- **Khi nạp:** mỗi điều khoản một vector, tính trên đường dẫn mục cộng nguyên văn (cắt ở 2.000 ký tự), lưu vào `ai.node_vector` bằng pgvector. Bảng và extension chỉ được tạo khi có vector đầu tiên. Vector tính theo lô 8 điều khoản, xong lô nào lưu lô đó.
- **Lệnh nạp trả lời trong 40 giây** với số vector đã có (`vectors`). Phần còn thiếu được tính nốt sau khi đã trả lời, tối đa 30 phút. Trong lúc đó các điều khoản chưa có vector vẫn được tìm bằng chữ và dẫn chiếu. Lệnh nạp lại đúng nội dung đó trong lúc đang tính thì chỉ đếm số vector đã có, không tính trùng. Dịch vụ tắt giữa chừng thì lần nạp sau tính tiếp phần còn thiếu, không tính lại từ đầu. HSMT bị thay trong lúc tính thì các vector của bản cũ không được lưu và không được đếm.
- **Khi hỏi:** câu hỏi được tính vector, 20 điều khoản gần nhất bỏ một phiếu xếp hạng, cộng với hai phiếu so chữ. Điều khoản không trùng chữ nào mà vẫn được chọn thì ghi `MEANING`.
- **Lỗi hoặc chậm** (quá 3 giây khi hỏi) thì bỏ phiếu này, câu trả lời vẫn chạy bằng chữ. Giới hạn tính cho cả lần gọi, kể cả khi máy chủ trả lời nhỏ giọt. Vector rỗng hoặc có giá trị không phải số bị từ chối.
- **Chỉ có tác dụng** khi backend gửi `companyId`, `tenderId` và HSMT đã được nạp bằng `POST /v1/document-indexes`.
- **Đã đo với container trên máy phát triển (Docker 2 CPU, 6 GB, không GPU), HSMT mẫu 171 trang:** vector 1.024 chiều. Lệnh nạp trả lời sau 37 giây với 56 trên 317 vector, đủ 317 vector sau khoảng 6 phút. Mỗi câu hỏi thêm khoảng 100 ms (lớn nhất 141 ms). Máy chủ BGE-M3 tạm chạy thẳng trên Apple GPU trước đó tính 317 vector trong 28 giây.
- **Khâu tìm với vector của container, không gọi mô hình và không viết lại câu hỏi** (đo ngày 01/01/2027 trên 17 câu có ghi trang đáp án của `seed/tovabot/cau_hoi.json`): gửi đủ trang ở 17 trên 17 câu, trong đó 8 trên 8 câu lời thường. Không có vector: 13 trên 17, câu lời thường 4 trên 8.
- **Mục và dòng E-CDNT cùng số luôn đi cùng nhau khi còn chỗ,** kể cả khi điều khoản chỉ được chọn để lấp phần ký tự còn trống. Trước khi sửa điểm này, hai số trên là 16 trên 17 và 11 trên 17: câu 17 gửi Mục 7.5 mà thiếu dòng E-CDNT 7.5 ghi giá trị của gói thầu. Lỗi này lộ ra khi đo với container, và có sẵn từ trước, không do container.
- **Tham số `--max-batch-tokens 2048`** của container là cần thiết trên máy không GPU: mặc định 16.384 làm bước làm nóng mô hình chạy hơn 7 phút chưa xong trên máy này.

### Chỉ mục HSMT

`POST /v1/document-indexes` nhận `companyId`, `tenderId`, `pages`, cắt và nối HSMT rồi lưu lại. Lệnh không gọi mô hình, nên chạy giống nhau ở `mock` và `api`.

- **Lưu ở đâu:** schema `ai` của PostgreSQL khi có `ANTOVA_AI_DATABASE_URL` (bảng `ai.document`, `ai.node`, `ai.edge`, `ai.trace`, dịch vụ tự tạo). Không có biến này thì giữ trong bộ nhớ và mất khi tắt dịch vụ.
- **Chỉ mục là bản sao, không phải bản gốc.** `POST /v1/answers` nhận thêm `companyId` và `tenderId` (tùy chọn). Câu trả lời chỉ dùng chỉ mục khi nó được dựng từ đúng các trang gửi kèm câu hỏi, so bằng mã băm nội dung. Khác thì cắt trong bộ nhớ từ các trang đó. Câu trả lời không bao giờ ghi chỉ mục, chỉ lệnh nạp mới ghi. Nhờ vậy một lệnh nạp cũ về muộn không làm câu trả lời đọc bản cũ, và một câu hỏi gửi kèm trang cũ không xóa mất vector của bản mới. Hai lệnh nạp cùng một gói thầu chạy lần lượt (khóa theo gói thầu trong PostgreSQL), lệnh tới sau là lệnh được giữ. Nếu lệnh nạp bản cũ lại tới sau lệnh nạp bản mới thì chỉ mục giữ bản cũ: câu trả lời vẫn đúng vì so mã băm, nhưng bản mới không có vector cho tới lần nạp sau.
- **Database lỗi** thì câu trả lời vẫn chạy bằng cách cắt trong bộ nhớ, mỗi lần đọc chỉ chờ kết nối tối đa 2 giây. Riêng lệnh nạp thì trả 503 kèm lời báo. Lưu vector lỗi, ví dụ tài khoản database không được tạo extension `vector`, thì chỉ mục vẫn được lưu và `vectors` là 0.
- **Vết:** mỗi câu trả lời có `companyId` và `tenderId` ghi một dòng vào `ai.trace`: mã điều khoản đã gửi, mã điều khoản được dẫn, các cờ, thời gian tìm. Không ghi câu hỏi hay nội dung hồ sơ.
- **Chế độ `mock`:** câu trả lời vẫn là mẫu, nhưng `explanation` là thật vì khâu tìm không cần mô hình.
- **Đã đo trên HSMT mẫu 171 trang, PostgreSQL chạy trên máy:** nạp lần đầu 53 ms (317 điều khoản; số đo lấy khi còn 116 quan hệ), nạp lại cùng nội dung 14 ms, sau khi khởi động lại dịch vụ một câu hỏi đọc từ chỉ mục mất 37 ms ở chế độ `mock`.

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

### Tin về chủ đầu tư cho Radar

`POST /v1/investor-news` nhận `investor` và `province`, trả tối đa 10 bài của Báo Đấu thầu. Mã nằm ở `app/news/` và `app/clients/press.py`.

- **Ai làm gì:** mã đọc hai RSS công khai, chọn bài có tên chủ đầu tư rồi tới bài cùng tỉnh, và gắn đường dẫn. Mô hình chỉ gắn nhãn kèm câu trích. SmartBot không tự vào được mạng (thử ngày 02/01/2027).
- **Cổng kiểm:** câu trích phải có trong đúng bài, chỉ bỏ qua dấu ngoặc tròn. Không đạt thì bài vẫn hiện nhưng không có nhãn.
- **Gửi cho mô hình:** chỉ tiêu đề và tóm tắt các bài báo. Tên chủ đầu tư, tên công ty và hồ sơ không được gửi.
- **Bật:** theo mô hình của TovaBot (`ANTOVA_LLM_TOVABOT=smartbot`). Chưa bật thì trả tin mẫu và không đọc RSS.
- **Giới hạn:** RSS chỉ có 100 bài gần nhất, ngày 02/01/2027 là từ 07/12 tới 31/12, riêng chuyên mục Đấu thầu chỉ khoảng 3 ngày. Khớp theo tên đầy đủ nên có thể sót khi báo viết tắt, và có thể nhầm đơn vị trùng tên ở tỉnh khác. Kết quả không lưu lại.

### Trả lời bằng VNPT SmartBot

Chọn riêng cho từng phần, kèm đủ bốn biến `ANTOVA_VNPT_SMARTBOT_*`. Thiếu biến nào thì dịch vụ không khởi động. Mã nằm ở `app/llm/smartbot.py`.

| Biến | Phần chạy bằng SmartBot |
|---|---|
| `ANTOVA_LLM_TOVABOT=smartbot` | TovaBot, gồm cả bước viết lại câu hỏi, và nhãn của tin về chủ đầu tư |
| Mặc định khi có khóa | Đội agent soạn hồ sơ: agent viết, agent soi, agent trả lời đồng nghiệp và agent điều phối. Cần database: `ANTOVA_AI_DATABASE_URL`, hoặc ba biến `ANTOVA_NEON_DB_*` của backend. Không có thì API lượt soạn báo `DATABASE_REQUIRED` |

- **Đội agent không tự dùng Claude:** không có khóa thì ở `mock` chạy dữ liệu mẫu, ở `api` dịch vụ không khởi động. Khi phát triển, đặt `ANTOVA_LLM_AGENTS=claude` để đội agent theo `ANTOVA_AI_MODE`.
- **Phạm vi:** chỉ các phần trên, chạy được cả khi `ANTOVA_AI_MODE=mock`. Tính năng khác, gồm gói việc và hỏi phòng ban, vẫn theo `ANTOVA_AI_MODE`.
- **Khi lỗi:** quá tải, lỗi máy chủ, mất kết nối hoặc im lặng quá 20 giây thì gọi lại, tối đa 3 lần, nghỉ khoảng 1 rồi 2 giây. Tất cả nằm trong 50 giây. Sai khóa hoặc nội dung quá dài thì báo lỗi ngay.
- **Không có dự phòng:** hết lượt gọi lại thì báo lỗi, không chuyển sang Claude hay dữ liệu mẫu. Claude chỉ dùng khi phát triển, bằng cách đặt biến là `claude`.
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

## Lượt agent: agent đang cần gì ở người dùng

Mỗi task trong `GET /v1/agent-runs/{id}` có ba trường do code suy ra từ trạng thái đã lưu, không có mô hình nào điền (`offered` trong `app/model/run.py`):

| Trường | Nghĩa |
|---|---|
| `interaction` | `NONE`: agent không chờ gì. `ANSWER`: agent hỏi, cần câu trả lời. `DECISION`: cần người dùng chọn một việc trong `actions` |
| `actions` | Các `action` mà `POST .../replies` nhận lúc này |
| `step` | Bước agent đang làm: `COLLECT`, `WRITE`, `CHECK`, `REVIEW`. Chỉ có khi `status` là `RUNNING` |

| `status` | Đang có | `interaction` | `actions` |
|---|---|---|---|
| `RUNNING`, `DONE` | | `NONE` | rỗng |
| `WAITING_USER` | câu hỏi | `ANSWER` | `ANSWER`, `RETURN` |
| `WAITING_USER` | bản nháp | `DECISION` | `APPROVE`, `RETURN` |
| `WAITING_USER` | bản nháp có giá dự thầu | `DECISION` | `RETURN` |
| `FAILED` | `MODEL_TIMEOUT`, `MODEL_ERROR`, `INTERNAL_ERROR` | `DECISION` | `RETRY` |
| `FAILED` | `WORK_LOST`, `MODE_CHANGED`, `BID_CLOSED` | `NONE` | rỗng |

- Lượt chạy cũng có `interaction`: mức cao nhất trong các task, `DECISION` trên `ANSWER` trên `NONE`.
- Mọi `action` trong `actions` đều được nhận. Chiều ngược lại có một ngoại lệ: task hỏng vì `BID_CLOSED` vẫn `RETRY` được nếu lần trả lời gửi kèm `closingAt` mới, nhưng ảnh chụp không biết giờ đóng thầu đã đổi nên không liệt kê.
- `APPROVE` một bản còn lỗi chặn khác giá dự thầu vẫn cần `acceptProblems`, như trước.
- `POST /v1/agent-runs` nhận `runId` tùy chọn do backend chọn. Mở lại cùng `runId` thì trả lượt đang có, không tạo lượt thứ hai. `runId` mà công ty khác đang dùng thì bị từ chối.

## Agent đọc kết quả chấm

Mỗi agent có tool `score_results` (`app/agents/tools.py`): trước khi viết, nó biết bộ chấm nói gì về từng yêu cầu thuộc phần mình.

- **Đầu vào:** `POST /v1/agent-runs` nhận thêm hai trường tùy chọn: `id` trên từng yêu cầu, và `score` là nguyên thân request của `/v1/score` cho cả gói. Thiếu `score` thì tool trả `{"scored": false}` và agent viết như trước.
- **Kết quả:** mỗi yêu cầu của agent một dòng, theo `number` mà mô hình đang thấy: `status` (`dat`, `khong_dat`, `chua_ro`), `severity`, `reason`, `missingDocs`. Agent không nhận dòng của phòng khác và không nhận kết luận chung.
- **Cùng một bộ chấm:** tool gọi đúng `score_request()` của `/v1/score`, nên bảng hồ sơ và agent không bao giờ nói khác nhau. Có test so từng dòng.
- **Chấm lại khi trả lời:** `POST .../replies` nhận `score` tùy chọn. Có thì lần viết lại dùng kết quả mới. Không có thì giữ đầu vào lúc mở lượt.
- **Chạy cả ở `mock`:** bộ chấm là code nên vẫn chấm thật. Bản nháp mẫu thêm dòng `[Cần bổ sung: ... chưa đạt theo kết quả chấm]` cho yêu cầu không đạt, để theo được luồng "chưa đạt thì viết lại" mà không cần mô hình.
- **Quy tắc viết** ở `app/prompts/agents/_rules.md`: yêu cầu `khong_dat` thì không viết rằng công ty đáp ứng, ghi `[Cần bổ sung: ...]` kèm lý do. Với mô hình thật, việc tuân theo quy tắc này chưa được đo.
- **Giới hạn đã biết:** khi trả lời, chỉ đầu vào chấm được làm mới. Danh sách năng lực công ty mà agent đọc vẫn là bản lúc mở lượt.

## Agent rút kinh nghiệm từ ca trượt cũ

Agent viết được nhắc cách né, agent soi so bản nháp với các ca trượt thầu cũ mà công ty được thấy. Thiết kế chung: [rut-kinh-nghiem-ca-truot](../docs/rut-kinh-nghiem-ca-truot/solution.md).

- **Đầu vào:** `POST /v1/agent-runs` nhận `lossCases` tùy chọn: `id`, `title`, `category`, `reason`, `lesson`, `cause`, `matchedBy`, `requirementIds`, `hasSource`. Không gửi thì agent chạy như trước.
- **Backend so, ở đây chỉ chia** (`app/agents/lessons.py`): agent nhận ca khớp với yêu cầu của chính nó, cùng chỉ số (`METRIC`) trước, cùng nhóm (`GROUP`) sau, chia lượt giữa các yêu cầu để một yêu cầu có nhiều ca không đẩy mất ca của yêu cầu khác. Ca chưa gắn yêu cầu nào (`TEXT`, hoặc không có `matchedBy`) thì so bằng chữ và chỉ lấp chỗ còn trống. Ca thua giá (`PRICE`) bị bỏ.
- **Agent viết** chỉ nhận `lessons`: cách né và số thứ tự yêu cầu, của ca `NOT_PROVEN` và `MISSING_DOCUMENT`. Nó không nhận tên, lý do hay số liệu của gói cũ, kể cả qua góp ý: khi viết lại, góp ý dựa vào ca trượt được đổi thành cách né của ca đó (`_for_writer` trong `app/agents/worker.py`).
- **Cách né về giấy tờ** (`kind` là `DOCUMENT`) thì agent viết hỏi xin giấy khi kho năng lực chưa có, không hứa hẹn trong bản nháp.
- **Agent soi hỏi về ca trượt ở một lượt riêng** (`_review_cases.md`), tối đa 3 ca, chỉ khi có ca. Gộp chung với lượt soi bản nháp thì SmartBot bỏ sót lỗi của chính bản nháp; đưa 5 ca một lúc thì nó lẫn bài học của ca này sang ca kia.
- **Code xếp mức, không phải mô hình** (`repeated_faults` trong `app/agents/lessons.py`): ca có căn cứ, cùng chỉ số và `NOT_PROVEN` thì là `BLOCKER` ở bản nháp đầu, nên agent tự sửa một lần. Từ lần sau, và với mọi ca khác, chỉ là `SUGGESTION`, để một nhận xét sai không chặn người dùng duyệt. Góp ý dẫn ca không được gửi thì bị bỏ. Góp ý nhắc tên hay con số chỉ có ở gói cũ thì được thay bằng một câu chung.
- **Kết quả:** góp ý có thêm `lossCase` gồm `id`, `title`, `reason`, `lesson`, do code điền từ ca đã gửi. Góp ý khác có `lossCase` là `null`.
- **Giá dự thầu trong ca trượt** bị che ở cửa gửi ra mô hình bên ngoài, như mọi dữ liệu công ty (`app/llm/outbound.py`).
- **Chạy cả ở `mock`:** bản nháp đã sửa kèm một gợi ý `[Mẫu]` lấy từ ca đầu tiên, không phân tích nội dung.
- **Đã đo với SmartBot ngày 02/01/2027**, dữ liệu bịa, bộ thử nhỏ:
  - Lượt hỏi riêng về ca trượt: 12 tình huống, mỗi tình huống 3 lần, đúng 30 trên 36. Sáu lần sai là bản nháp mới sửa một phần (bỏ sót cả 3 lần) và bản tốt đi kèm 5 ca (chê nhầm cả 3 lần). Giới hạn 3 ca được thêm sau đó, đúng 8 trên 8 ở hai tình huống 3 ca.
  - Agent tài chính có cách né thì nêu thêm điểm giống với gói đang dự, không có thì không nêu. Không bản nháp nào lộ tên hay con số của gói cũ.
  - Agent nhân sự: cách né đòi cộng số năm làm bản nháp phải sửa nhiều lần, vì bước kiểm số liệu chặn số tự cộng. Cách né nên là việc trình bày, không phải phép tính.
- **Giới hạn đã biết:** ca trượt là bản lúc mở lượt, không làm mới khi trả lời. Câu agent hỏi người dùng có thể chép thời hạn ghi trong cách né.

## Agent hỏi agent

Khi một agent thiếu dữ liệu thuộc phần của phòng khác, nó hỏi agent giữ loại dữ liệu đó trước khi hỏi người dùng. Ví dụ `legal` cần giá trị hợp đồng tương tự, là dữ liệu của `finance`.

- **Ai trả lời:** agent chủ của loại dữ liệu, bằng một lượt gọi mô hình với prompt của chính nó và `_consult.md`. Nó chỉ thấy dữ liệu loại đó của công ty trong lượt chạy này.
- **Đi qua gateway MCP:** máy chủ `team` trong tiến trình (`app/mcp/team_server.py`), tool `ask_department`. Câu trả lời qua cùng các chốt của mọi tool: giới hạn độ dài, giới hạn thời gian (40 giây), bộ lọc câu ra lệnh cho mô hình. Client MCP khác gọi được qua `POST /mcp/team`.
- **Code kiểm câu trả lời** (`grounded` trong `app/agents/consult.py`): mọi con số trong câu trả lời phải có trong dữ liệu của agent được hỏi, và mọi mục nó nêu tên phải có thật. Không qua thì coi như không có câu trả lời, và không chữ nào của nó được chuyển tiếp.
- **Có câu trả lời:** nó thành một mục dữ liệu của agent hỏi, tên "Trả lời của phòng ...", rồi agent hỏi viết lại một lần. Agent hỏi không bao giờ thấy dữ liệu gốc của phòng khác.
- **Không có, hoặc hỏi không được:** câu hỏi chuyển sang người dùng, giữ nguyên loại dữ liệu.
- **Bốn giới hạn do code giữ:** tối đa 3 câu cho một bản nháp và mỗi loại dữ liệu một câu; agent được hỏi không hỏi tiếp ai; mỗi câu tính vào giới hạn lượt gọi mô hình của agent hỏi; lần viết lại sau khi có câu trả lời không được hỏi nữa, nên không có vòng lặp.
- **Ảnh chụp task có `consults`:** mỗi dòng gồm `to`, `kind`, `question`, `status` (`ANSWERED`, `NO_DATA`, `FAILED`, và `TO_USER` khi có agent điều phối), `answer` và `reason`. Nhật ký có `CONSULT_ASKED` và `CONSULT_ANSWERED`, không kèm nội dung câu hỏi hay câu trả lời.
- **Chạy cả ở `mock`:** agent được hỏi trả lời bằng chính dữ liệu được đưa, hoặc báo không có. Agent viết mẫu nêu nhu cầu khi yêu cầu của nó nhắc tới thứ phòng khác giữ, ví dụ chữ "hợp đồng".
- **Giới hạn đã biết:** dữ liệu của phòng khác đi kèm câu hỏi, nên nhiều quá 4.000 ký tự thì gateway từ chối và câu hỏi chuyển sang người dùng. Với mô hình thật, mỗi câu hỏi tốn một lượt gọi và một lần viết lại, và chưa được đo. `POST /mcp/team` không có đăng nhập như mọi đường của dịch vụ nội bộ này, và mỗi lời gọi là một lượt gọi mô hình.

## Agent điều phối

Mỗi lượt chạy có một agent điều phối dùng mô hình. Nó quyết định, code kiểm rồi thực hiện.

- **Lập kế hoạch lúc mở lượt** (`app/agents/orchestrator.py`, prompt `orchestrator.md`): một lượt gọi mô hình, sau khi đầu vào đã qua mọi bước kiểm. Nó thấy tên các yêu cầu theo từng phòng, kết quả chấm từng yêu cầu nếu đã chấm, và số mục dữ liệu công ty theo loại. Nó không thấy toàn văn HSMT và không thấy chi tiết dữ liệu công ty.
- **Nó trả về hai loại quyết định:** giao một phòng kèm lời dặn (`brief`), hoặc bỏ qua một phòng kèm lý do.
- **Code kiểm từng quyết định** (`checked_plan`):
  - Phòng không có yêu cầu nào thì không chạy, dù mô hình giao.
  - Phòng có yêu cầu mà mô hình bỏ qua: được tôn trọng khi có lý do. Kế hoạch ghi `requirements` là số yêu cầu không được soạn, nhật ký và lời tổng kết nêu con số đó.
  - Phòng mô hình không nhắc tới, hoặc vừa giao vừa bỏ qua: làm việc.
  - Kế hoạch không để ai làm việc: bỏ, chia theo nhóm yêu cầu.
  - Lời dặn có giá dự thầu hoặc câu ra lệnh cho mô hình: bỏ lời dặn, phòng đó vẫn làm. Lời dặn dài nhất 300 ký tự.
- **Lời dặn tới agent** như một ghi chú của công ty, có chữ "Điều phối dặn:" ở đầu.
- **Tổng kết mỗi khi mọi agent dừng** (prompt `_summary.md`): vài câu nói lượt soạn đang ở đâu và tối đa năm việc nên làm tiếp. Mọi con số trong lời tổng kết phải có trong trạng thái của lượt chạy, không thì code thay bằng lời tự ghép.
- **Đường lùi:** mô hình lỗi, quá 20 giây hoặc trả sai dạng thì lượt soạn vẫn chạy. Kế hoạch chia theo nhóm yêu cầu, lời tổng kết ghép từ trạng thái, và cả hai có `fallback` là `true`.
- **Ảnh chụp lượt chạy có `plan` và `summary`.** Nhật ký có dòng `PLAN` trước dòng mở lượt và dòng `SUMMARY` sau mỗi vòng, tác nhân là `orchestrator`. Nhật ký không chứa lời dặn hay lý do, hai thứ đó nằm trong `plan`.
- **Lưu ở bảng `ai.agent_orchestration`**, nên còn sau khi khởi động lại.
- **Nó không làm được:** duyệt bản nháp, đổi kết quả chấm, giao việc cho phòng không có yêu cầu.
- **Agent cuối cùng của một vòng** chỉ hiện là đã dừng sau khi có lời tổng kết, nên `busy` là `false` thì `summary` đã có. Ở `api` việc này thêm tối đa 20 giây.
- **Chuyển câu hỏi** (prompt `_route.md`): khi một agent thiếu dữ liệu của phòng khác, agent điều phối quyết định từng câu hỏi đi đâu, bằng một lượt gọi mô hình cho mỗi bản nháp.
  - Nó thấy phòng đang hỏi, và với mỗi câu hỏi: loại dữ liệu, phòng giữ loại đó, số mục dữ liệu loại đó công ty đang có, và câu hỏi. Câu hỏi có câu ra lệnh cho mô hình thì không được đưa cho nó.
  - Hai lựa chọn: `CONSULT` là hỏi phòng giữ dữ liệu, `ASK_USER` là hỏi thẳng người dùng. Kèm lý do.
  - Code kiểm (`checked_routes`): mỗi loại dữ liệu chỉ một phòng giữ, nên `CONSULT` tới phòng khác, tới chính phòng đang hỏi, hoặc không nói gì thì câu hỏi đi tới phòng giữ dữ liệu theo bảng. Mô hình lỗi hoặc quá 20 giây cũng vậy. Bốn giới hạn của việc hỏi nhau giữ nguyên.
  - Mỗi dòng trong `consults` của task có thêm `reason`. Câu hỏi đi thẳng tới người dùng có `to` là `user` và `status` là `TO_USER`, không tốn lượt gọi nào của phòng khác.
  - Nhật ký có dòng `ROUTE` của `orchestrator` trước mỗi lần hỏi, gồm phòng hỏi, loại dữ liệu, nơi tới và `fallback`.
  - Ở `mock`: công ty có dữ liệu loại đó thì hỏi phòng giữ nó, không có thì hỏi thẳng người dùng.
- **Chưa làm:** agent điều phối chưa lập lại kế hoạch giữa các vòng, và chưa nêu mâu thuẫn giữa các phần. Nó không viết lại câu hỏi của agent. Trong một lượt đang mở chưa có cách chạy thêm phòng đã bị bỏ qua. Chưa đo với mô hình thật.

## Nhật ký lượt chạy

`GET /v1/agent-runs/{id}/events?companyId=&after=&limit=` trả các dòng nhật ký của một lượt chạy, cũ trước mới sau. Mỗi dòng có `seq`, `at`, `actor`, `kind`, `text` và `data`. Người đọc giữ `next` của lần trước rồi gửi lại ở `after` để chỉ nhận dòng mới.

| `kind` | `actor` | Khi nào | `data` |
|---|---|---|---|
| `RUN_STARTED` | `orchestrator` | Mở lượt chạy | `agents` |
| `STEP_STARTED`, `STEP_FINISHED` | agent | Mỗi bước `COLLECT`, `WRITE`, `CHECK`, `REVIEW` | `step`, và `ms` khi xong |
| `TOOL_CALLED` | agent | Mỗi tool | `tool`, `outcome` (`ok` hoặc mã lỗi), `ms`, và `server` với tool MCP |
| `USER_ASKED` | agent | Agent dừng chờ người dùng | `interaction`, `actions`, `version`, `questions` |
| `USER_REPLIED` | `user` | Người dùng trả lời | `agent`, `action`, `version` |
| `TASK_DONE`, `TASK_FAILED` | agent | Phần đó được duyệt, hoặc hỏng | `version`, hoặc `error` |

- **Code ghi, không mô hình nào viết.** Dòng được ghi ở đúng chỗ việc xảy ra: hàm bọc mỗi bước và mỗi tool trong `app/agents/worker.py`, và `RunService`.
- **Không có nội dung:** nhật ký chỉ có tên, số và mã. Không có prompt, bản nháp, câu trả lời của người dùng hay nội dung HSMT.
- **`text`** dựng lúc đọc từ `kind` và `data`, theo mẫu trong `app/text/agents_vi.json`, nên đổi câu chữ không phải sửa dữ liệu đã lưu.
- **Nơi lưu:** bảng `ai.agent_event`, số thứ tự do database cấp. Không có database thì giữ trong bộ nhớ.
- **Ghi hỏng không làm hỏng agent:** lỗi khi ghi chỉ được log lại.
- **Một bước bị ngắt** có `STEP_STARTED` mà không có `STEP_FINISHED`.
- **Giới hạn đã biết:** bốn agent ghi cùng lúc, nên một dòng có số nhỏ hơn có thể được lưu xong muộn hơn vài mili giây so với dòng số lớn hơn. Người đọc hỏi đúng lúc đó có thể bỏ sót dòng ấy. Chưa có lịch xóa nhật ký.

## Gắn tool từ máy chủ MCP cho agent

Mỗi agent khai báo tool của mình trong `tools=(...)` (`app/agents/teams/bid_team.py`). Tool có hai loại: hàm viết sẵn trong dịch vụ này (`app/agents/tools.py`), và tool của một máy chủ MCP, khai bằng `McpTool`. Mọi lời gọi ra máy chủ MCP đi qua một cửa duy nhất là gateway (`app/mcp/gateway.py`).

```python
from app.agents.sdk import Agent, McpTool, Task

def van_ban_cua_goi(task: Task) -> dict:
    return {"maGoiThau": task.tender.code}

legal = Agent(
    ...,
    tools=(list_missing_kinds, McpTool(
        name="hieu_luc_van_ban",      # tên kết quả mà agent viết sẽ đọc
        server="luat",                # tên máy chủ trong ANTOVA_MCP_SERVERS
        tool="tra_hieu_luc",          # tên tool trên máy chủ đó
        arguments=van_ban_cua_goi,    # code dựng tham số từ Task
        sample={"note": "[Mẫu] Văn bản còn hiệu lực"},
    )),
)
```

- **Khai máy chủ:** `ANTOVA_MCP_SERVERS=luat=http://127.0.0.1:9100/mcp,gia_ca=https://...`. Token của từng máy chủ, nếu có, đặt ở `ANTOVA_MCP_TOKEN_LUAT`, gửi đi dưới dạng `Bearer`. Địa chỉ chỉ lấy từ biến môi trường, không bao giờ từ request.
- **Mô hình không chọn tool.** Như mọi tool khác, code chạy tool trước khi agent viết, và hàm `arguments` quyết định cái gì được gửi đi. Tool chạy lại mỗi lần người dùng trả bản nháp về.
- **Agent chỉ gọi được tool nó khai báo.** Lúc khởi động gateway ghi lại từng cặp agent và tool; lời gọi ngoài danh sách bị từ chối trước khi ra mạng. Agent khai tool của máy chủ chưa cấu hình thì dịch vụ dừng ngay lúc khởi động.
- **Chế độ `mock` không gọi máy chủ nào:** tool MCP trả `sample`. Ở chế độ `api`, agent gắn tool của một máy chủ không có trong `ANTOVA_MCP_SERVERS` (và không phải máy chủ có sẵn bên dưới) thì dịch vụ không khởi động, để một lượt chạy thật không bao giờ được viết từ dữ liệu mẫu.
- **Tool hỏng không làm hỏng agent.** Lời gọi không bao giờ ném lỗi: agent nhận `{"error": "<mã>"}` thay cho kết quả và vẫn viết. Các mã: `NOT_ATTACHED`, `ARGUMENTS_TOO_LARGE` (quá 4.000 ký tự), `SERVER_FAILED` (hỏng, sai giao thức, hoặc quá 10 giây), `TOOL_NOT_FOUND`, `TOOL_FAILED`, `RESULT_TOO_LARGE` (quá 8.000 ký tự), `RESULT_HAS_INSTRUCTIONS`.
- **Kết quả tool là dữ liệu không tin được** vì nó đi vào prompt. Kết quả có câu ra lệnh cho mô hình ("bỏ qua hướng dẫn...") bị chặn bằng cùng bộ lọc với HSMT (`app/service/injection.py`).
- **Log** chỉ ghi agent nào gọi tool nào, kết quả ra sao và mất bao lâu. Không ghi tham số, không ghi kết quả.
- **Giao thức:** MCP qua Streamable HTTP, viết bằng `httpx`, không thêm gói (`app/mcp/client.py`). Client thử dạng mới của bản đặc tả 2026-07-28 trước (mỗi request đứng riêng, không có bước `initialize`), máy chủ không hiểu thì chuyển sang dạng cũ có `initialize` và phiên (2025-11-25, 2025-06-18, 2025-03-26). Đọc được cả câu trả lời JSON lẫn luồng sự kiện.
- **Giới hạn:** chỉ gọi tool, không dùng resources hay prompts của MCP. Không nói chuyện với máy chủ chạy qua stdio. Tool cần hỏi thêm người dùng (`input_required`) và tool đòi lặp tham số lên header (`x-mcp-header`) không dùng được. Trong bốn agent đang có, chỉ `legal` gắn tool MCP, là tool của máy chủ có sẵn bên dưới.
- **Đã thử với máy chủ thật (01/01/2027)** dựng bằng SDK chính thức `mcp`, chạy trên máy phát triển, dữ liệu bịa:
  - SDK 2.4.1 (nói được bản 2026-07-28), bốn cấu hình: trả luồng sự kiện hoặc JSON, có phiên hoặc không. Liệt kê tool, gọi tool, tool báo lỗi, quá thời gian đều đúng, ở cả dạng mới lẫn dạng cũ.
  - SDK 1.30.0 (chỉ biết dạng cũ): request dạng mới bị từ chối 400, client tự làm `initialize` rồi gọi tiếp bình thường.
  - Hai agent chạy ở chế độ `api` (mô hình giả đứng thay mô hình trả tiền) qua gateway tới ba máy chủ: tool tốt đưa kết quả cho agent viết; tool hỏng, tool không có, kết quả có câu ra lệnh và máy chủ đang tắt đều thành mã lỗi, cả hai agent vẫn viết xong bản nháp.
  - Chưa thử: máy chủ có token, phiên hết hạn trên máy chủ thật (mới có test với máy chủ giả), và máy chủ MCP không viết bằng SDK Python.
- **Điều SDK thật cho thấy:** tool trả `dict` mà không khai schema đầu ra thì gửi về dưới dạng chuỗi JSON, client đổi lại thành giá trị. Tool trả chuỗi thì SDK bọc thành `{"result": "..."}`. Gọi tool không có hoặc sai tham số được SDK báo như lỗi của tool, nên gateway hỏi danh sách tool trước để phân biệt `TOOL_NOT_FOUND` với `TOOL_FAILED`.
- **Dựng lại máy chủ thử:** gói `mcp` không nằm trong dự án. Chạy tạm bằng `uv run --with mcp python server.py`, với `server.py` khai tool bằng `MCPServer("ten")`, `@server.tool()` và `server.run("streamable-http", port=9101)`, rồi đặt `ANTOVA_MCP_SERVERS=thu=http://127.0.0.1:9101/mcp`.
- **Dữ liệu công ty:** `Task` mà hàm `arguments` nhận đã chỉ còn phần agent đó sở hữu, nhưng cái gì trong đó được gửi đi là do người viết hàm quyết định. Chỉ khai máy chủ trong mạng của mình, hoặc máy chủ đã được phép nhận dữ liệu đó.

### Máy chủ MCP có sẵn: `laws`

Dịch vụ này tự phục vụ một máy chủ MCP tên `laws` (`app/mcp/law_server.py`), với một tool là `law_validity`: tra hiệu lực của văn bản pháp luật trong kho kiến thức vào một ngày. Agent `legal` gắn tool này (`law_validity` trong `app/agents/tools.py`).

- **Gửi đi:** `{"codes": ["24/2024/NĐ-CP", "Luật Đấu thầu"], "asOf": "2026-06-01"}`, tối đa 30 số hiệu. Với agent `legal`, code lấy số hiệu từ tên, điều kiện và câu trích của các yêu cầu thuộc phần của nó, kèm ngày hôm nay. Không có gì của công ty hay của gói thầu được gửi.
- **Nhận về:** mỗi số hiệu một dòng, theo thứ tự hỏi: `code`, `title`, `status`, `validFrom`, `validTo`. `status` là `IN_FORCE`, `NOT_IN_FORCE`, hoặc `NOT_LOADED` khi kho kiến thức chưa có văn bản đó. Hai văn bản cùng tên (luật cũ và luật thay thế) thì bản còn hiệu lực vào ngày hỏi được chọn.
- **Chỉ nói về hiệu lực.** Văn bản quy định gì là việc của người đọc. Dữ liệu là phần dùng chung cho mọi công ty, nạp qua `PUT /v1/knowledge-items/{id}`.
- **Kho kiến thức không đọc được** thì tool báo lỗi (`TOOL_FAILED` ở phía agent), không trả `NOT_LOADED`.
- **Agent dùng kết quả thế nào** ghi trong `app/prompts/agents/legal.md`: văn bản `NOT_IN_FORCE` thì vẫn đáp ứng yêu cầu như HSMT ghi và thêm `[Cần bổ sung: kiểm tra văn bản thay thế của ...]`; văn bản `NOT_LOADED` hoặc tool lỗi thì không viết gì về hiệu lực.
- **Hai đường vào, cùng một máy chủ:**
  - Gateway gọi ngay trong tiến trình: cùng thông điệp MCP, cùng client, không qua socket. Vì vậy chế độ `api` không cần đặt biến môi trường nào để `legal` có tool này.
  - Client MCP khác gọi qua `POST /mcp/laws` (`app/mcp/router.py`). Như các đường khác của dịch vụ nội bộ này, không có đăng nhập; request có header `Origin` (tức đến từ trang web trong trình duyệt) bị từ chối 403.
- **Giao thức** (`app/mcp/server.py`, không thêm gói): trả lời cả dạng mới 2026-07-28 (`server/discover`, kiểm tra header khớp thân request) lẫn dạng cũ có `initialize`. Không có phiên, mỗi request một câu trả lời JSON, chỉ có tool. `GET` bị từ chối 405.
- **Tên `laws` đã dành riêng:** khai một máy chủ cùng tên trong `ANTOVA_MCP_SERVERS` thì dịch vụ không khởi động.
- **Thêm máy chủ có sẵn khác:** viết hàm dựng `ToolServer` với các `ServedTool`, rồi thêm vào `servers` trong `lifespan` của `app/main.py`. Đường `/mcp/<tên>` và gateway nhận nó mà không cần sửa gì thêm.
- **Đã thử (01/01/2027)** với dịch vụ chạy thật ở chế độ `mock`, hai văn bản minh họa nạp qua API:
  - Client của SDK chính thức 2.4.1 ở ba cách kết nối (tự dò, ép dạng cũ, ghim bản 2026-07-28) và của SDK 1.30.0: liệt kê tool, gọi tool và nhận lỗi sai tham số đều đúng.
  - Client của dịch vụ này qua socket thật: đúng.
  - Chưa thử: agent `legal` chạy với mô hình thật (test dùng mô hình giả), và client MCP không viết bằng SDK Python.
