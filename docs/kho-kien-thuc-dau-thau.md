# Kho kiến thức đấu thầu: RAG, GraphRAG và cách AI giải thích

Bản đề xuất ngày 31/12/2026, chưa có mã. Phạm vi: backend và ai-service của Module 2 (Risk Radar) và Module 3 (AI Hub). Tài liệu này không bàn giao diện.

Căn cứ: mã `origin/main` ở commit `2230374`, tài liệu kỹ thuật v7 mục 4, 5, 6.3, 9.4, và một E-HSMT thật 171 trang (gói bản quyền phần mềm). Đường dẫn mã Python tính từ `ai-service/app/`.

Tài liệu liên quan: [api-agent-soan-ho-so.md](api-agent-soan-ho-so.md) (ca trượt có lý do, dặn dò của agent), [noi-luong-demo.md](noi-luong-demo.md) (việc H4, H6, T3), [backlog.md](backlog.md).

## 1. Tóm tắt

Bốn vấn đề:

1. **TovaBot tìm sai chỗ.** Dẫn đúng trang 8 tới 9 trên 19 câu. Ở một lượt đo, 5 câu trượt vì trang có đáp án không được gửi cho bot, 5 câu trượt dù đã gửi đúng trang.
2. **Trích yêu cầu sót và không ghép được ràng buộc.** Trong HSMT mẫu, bảo đảm dự thầu nằm ở trang 17, 18, 20 và 40. AI chỉ đọc Chương II, III, V, từng phần riêng.
3. **Chưa học được từ lần trước.** Ca trượt là đoạn văn để mô hình so chữ. Góp ý của người duyệt không dùng lại.
4. **AI chưa giải thích được.** Người dùng chỉ thấy số trang và câu trích. Họ không biết vì sao AI lấy đoạn đó, đã tìm ở đâu và chưa tìm ở đâu.

Bốn quyết định:

1. **RAG lai ở mức điều khoản.** Mọi hỏi đáp tìm bằng cả so chữ và vector, trên từng điều khoản thay cho cả trang.
2. **GraphRAG tự dựng trên PostgreSQL.** Đồ thị do code dựng từ cấu trúc và dẫn chiếu có sẵn trong HSMT. Truy xuất là tìm điểm khởi đầu rồi đi theo quan hệ.
3. **Lời giải thích do code dựng từ dấu vết,** không lấy lời mô hình tự kể (mục 7).
4. **Đồ thị dùng để tìm và giải thích. Chấm vẫn là code chạy trên bảng nghiệp vụ.**

Vì sao tự dựng mà không dùng thư viện GraphRAG có sẵn:

- HSMT đã ghi sẵn quan hệ, ví dụ "theo quy định tại Mục 18.8 E-CDNT". Code đọc chắc hơn để mô hình đoán.
- Mỗi quan hệ có số trang và câu trích, nên giải thích và kiểm lại được.
- Không thêm hạ tầng: PostgreSQL và pgvector đã có.

LightRAG giữ vai trò phép so sánh trên cùng bộ câu hỏi, theo quyết định cũ của nhóm.

Năm nguyên tắc:

1. **AI đọc và soạn, code kiểm và chấm, người quyết.**
2. **Kiến thức nào cũng có căn cứ:** số trang và câu trích có thật.
3. **Quan hệ nào cũng ghi nguồn gốc:** code dựng, người duyệt, hay AI đề xuất (mục 3.3).
4. **Thiếu thì nói thiếu,** kèm phạm vi đã tìm. Không tự điền, không nói xác suất.
5. **Dữ liệu riêng của công ty không sang công ty khác.**

## 2. Hiện trạng trên `main`

| Phần | Đang có | Còn thiếu |
|---|---|---|
| Đọc HSMT | Đọc PDF, trang scan, cắt theo Chương và Mục (`etl/`) | Cắt tới điều khoản, nối dẫn chiếu, lưu lại. Mỗi lệnh AI, backend gửi lại toàn bộ trang |
| Tìm kiếm | BM25 theo trang, tối đa 24.000 ký tự (`etl/relevance.py`). Mô hình nhỏ viết lại câu hỏi (`answers/rewriting.py`) | Tìm theo điều khoản, theo nghĩa, theo quan hệ |
| Vector | pgvector đã bật, thư mục `embedding/` còn trống | Toàn bộ |
| Trích yêu cầu | Chương II, III, V, cổng chống bịa, gộp trùng, `needsReview` | Kiểm sót, ràng buộc, Chương I |
| Lưu yêu cầu | Tên, điều kiện dạng chữ, trang, câu trích, mức hậu quả, cờ xác nhận và sửa | Ngưỡng, nhóm, loại, `needsReview` (việc H4) |
| Ca trượt | Bảng `loss_case`: tên, lĩnh vực, lý do, bài học. Lấy tối đa 30 ca theo lĩnh vực của gói rồi để mô hình so (`risks/`) | Loại lý do, căn cứ, gói đã trượt (đã đề xuất, chưa có mã) |
| Chấm | Bản thử Python, chỉ có dòng lệnh (`service/scoring.py`) | API chấm ở backend |
| Giải thích | Số trang và câu trích, code đối chiếu với trang (`etl/grounding.py`) | Đường đi, phạm vi đã tìm, dấu vết lưu lại |
| Luật | Chưa có | Toàn bộ |

## 3. Đồ thị kiến thức

### 3.1 Điểm

| Loại điểm | Là gì | Bản gốc nằm ở | Riêng hay chung |
|---|---|---|---|
| `CLAUSE` | Một điều khoản, một dòng bảng dữ liệu, hoặc một hàng bảng tiêu chuẩn của HSMT | File HSMT | Theo công ty đã nạp |
| `REQUIREMENT` | Yêu cầu đã trích, người đã xác nhận | Bảng `requirement` | Riêng |
| `TYPE` | Loại yêu cầu, ví dụ số ngày bảo đảm dự thầu | Danh sách trong mã | Chung |
| `LOSS_CASE` | Ca trượt có lý do | Bảng `loss_case` | Riêng, hoặc chung khi `company_id` trống |
| `NOTE` | Dặn dò của người duyệt, bài học | Bảng dặn dò, `loss_case.lesson` | Riêng |
| `LAW_ARTICLE` | Điều, khoản của văn bản luật, có ngày hiệu lực | Bảng luật | Chung |

### 3.2 Quan hệ

| Quan hệ | Từ, tới | Ai dựng |
|---|---|---|
| `PART_OF` | Điều khoản, mục cha | Code, theo cấu trúc |
| `REFERS_TO` | Điều khoản, điều khoản được dẫn | Code, đọc mẫu chữ "Mục 18.8 E-CDNT" |
| `PAIRS_WITH` | Mục ở Chương I, dòng cùng số ở bảng dữ liệu Chương II | Code, ghép theo số |
| `CITES_LAW` | Điều khoản, điều luật | Code, đọc mẫu chữ "Điều 18 Nghị định số 24/2024/NĐ-CP" |
| `AMENDS` | Điều luật, điều luật bị sửa hoặc thay | Theo nguồn văn bản |
| `SOURCED_FROM` | Yêu cầu, điều khoản | Code, khớp câu trích |
| `CONDITIONED_BY` | Yêu cầu, điều khoản đặt điều kiện | AI đề xuất, người duyệt |
| `OF_TYPE` | Yêu cầu, loại | AI đề xuất khi trích, người xác nhận |
| `FAILED_BY` | Ca trượt, loại | Người nhập |
| `ABOUT` | Dặn dò, loại | Người nhập |
| `GOVERNS` | Điều luật, loại | Chỉ chuyên gia |

Độ giống nhau về nghĩa **không** lưu thành quan hệ. Nó được tính bằng vector lúc truy vấn.

### 3.3 Nguồn gốc của quan hệ

| Nguồn gốc | Dùng để tìm và trả lời | Dùng cho cảnh báo mức gây loại |
|---|---|---|
| `CODE` | Có | Có |
| `HUMAN` | Có | Có |
| `AI`, chưa duyệt | Có, trọng số thấp hơn và ghi rõ "AI đề xuất" | Không |

Quan hệ `AI` được người duyệt thì chuyển thành `HUMAN`, kèm tên người và giờ duyệt. Bộ chấm không đọc đồ thị, nên quan hệ `AI` không bao giờ quyết định đạt hay không đạt.

### 3.4 Loại yêu cầu là trục nối

Loại yêu cầu lấy từ `requirements/criteria.py`: 22 chỉ tiêu (`metric`) chia vào 9 nhóm (`group`). Ca trượt, dặn dò, mẫu kiểm và điều luật đều gắn vào loại, nên từ một yêu cầu của gói mới đi được tới mọi kinh nghiệm cũ cùng loại.

Hai việc phải làm trước khi dùng làm trục:

- Tên chỉ tiêu đang lệch với `seed/dap_an.json`, ví dụ `bid_security_validity` và `bid_security.days`. Chốt một bộ tên (việc T3).
- 8 trên 22 chỉ tiêu chưa có luật gán mức hậu quả, và bảng mức chưa có chuyên gia duyệt.

## 4. Lưu ở đâu

**Bảng nghiệp vụ là bản gốc. Schema `ai` là chỉ mục để tìm.** Cách chia này giữ đúng hai luật của repo: FastAPI chỉ ghi schema `ai`, backend không truy vấn schema `ai`.

| | Bản gốc | Chỉ mục |
|---|---|---|
| Nằm ở | Bảng nghiệp vụ, Spring Boot ghi | Schema `ai`, FastAPI ghi |
| Chứa | Yêu cầu, ca trượt, dặn dò, luật, kết quả chấm | Mọi điểm và quan hệ ở mục 3, kèm vector |
| Mất thì | Mất dữ liệu | Dựng lại từ bản gốc và file HSMT |
| Ai đọc | Bộ chấm, API cho người dùng | Bước tìm và giải thích của AI |

Backend đẩy thay đổi sang chỉ mục qua lớp `job`, sau khi commit. Chỉ mục có thể chậm hơn bản gốc vài giây, nên dữ liệu dùng để **chấm** luôn lấy từ bản gốc.

| Bảng | Cột chính |
|---|---|
| `ai.document` | `id`, `company_id`, `tender_id`, `content_hash`, `splitter`. Mỗi công ty một dòng cho mỗi gói thầu |
| `ai.node` | `id`, `kind`, `company_id`, `shared`, `document_id`, `tender_id`, `key`, `position`, `chapter`, `number`, `path`, `text`, `parts`, `type_codes`, `valid_from`, `valid_to` |
| `ai.edge` | `id`, `company_id`, `shared`, `document_id`, `from_id`, `to_id`, `target_text`, `kind`, `origin`, `page`, `quote`, `position` |
| `ai.node_vector` | `node_id`, `model`, `embedding`. Tách riêng để PostgreSQL không có pgvector vẫn chạy được phần còn lại |
| `ai.trace` | `id`, `company_id`, `tender_id`, `feature`, `mode`, `clauses_searched`, `sent_keys`, `cited_keys`, `flags`, `seconds`, `created_at` |

- Dữ liệu dùng chung có `shared` là true và `company_id` trống. Hai cột bị ràng buộc đi cùng nhau, nên quên điền `company_id` là lỗi, không thành dữ liệu chung.
- `path` là đường dẫn mục, ví dụ "Chương I > Mục 18 > 18.8". `key` là mã điều khoản trong tài liệu, hoặc mã bản gốc với điểm không phải điều khoản. `parts` giữ chữ theo từng trang, vì câu trích được đối chiếu theo trang.
- **Chỉ mục là bản sao theo mã băm nội dung.** `content_hash` là mã băm các trang. Câu trả lời chỉ dùng chỉ mục khi mã băm khớp các trang gửi kèm câu hỏi. Nhờ vậy lệnh nạp cũ về muộn hay chỉ mục chưa kịp cập nhật không bao giờ làm câu trả lời đọc bản cũ. `splitter` đổi khi cách cắt đổi, để chỉ mục cũ được dựng lại.
- Dẫn chiếu chưa tìm thấy đích thì `to_id` trống và `target_text` giữ nguyên chữ, ví dụ "Mẫu số 04A Chương IV". Dòng này cho biết phần nào của HSMT chưa nạp.
- `ai.trace` chỉ giữ mã điều khoản và cờ, không giữ câu hỏi hay nội dung hồ sơ, đúng luật ghi log hiện có. Mã điều khoản được chép lại thành chữ, không trỏ sang `ai.node`, nên nạp lại HSMT không làm vết cũ mất nghĩa.
- FastAPI tự tạo bảng của mình khi kết nối database, cùng cách với `ai.agent_run`.

Tìm theo nghĩa và đi theo quan hệ đều là SQL thường:

```sql
select id, 1 - (embedding <=> :query) as score
from ai.node
where kind = 'CLAUSE' and tender_id = :tender
  and (company_id = :company or company_id is null)
order by embedding <=> :query
limit 20;

with recursive walk as (
  select id as node_id, 0 as depth, array[id] as trail
  from ai.node where id = any(:seeds)
  union all
  select e.to_id, w.depth + 1, w.trail || e.to_id
  from walk w join ai.edge e on e.from_id = w.node_id
  where w.depth < 2 and e.to_id is not null
    and e.kind = any(:kinds) and e.origin = any(:origins)
    and (e.company_id = :company or e.company_id is null)
    and not e.to_id = any(w.trail)
)
select distinct on (node_id) node_id, depth, trail
from walk order by node_id, depth;
```

Một HSMT 171 trang ước ra vài trăm tới vài nghìn điều khoản. Ở cỡ này PostgreSQL đủ dùng. Khi nào xét database đồ thị: mục 12.

## 5. Nạp

### 5.1 HSMT

```mermaid
flowchart LR
    A[Trang đã đọc] --> B[Cắt tới điều khoản]
    B --> C[Nối dẫn chiếu bằng mẫu chữ]
    C --> D[Tính vector]
    D --> E[(ai.node, ai.edge)]
```

1. **Cắt theo nghĩa, không theo độ dài:** Chương, Mục, khoản đánh số (`18.1`, `18.8`), dòng bảng dữ liệu (`E-CDNT 18.2`), hàng bảng tiêu chuẩn kèm dòng tiêu đề cột. Điều khoản quá dài thì cắt ở ranh giới dòng, quá ngắn thì gộp vào mục cha.
2. **Nối:** code đọc các mẫu chữ ở mục 3.2. Bước này không gọi mô hình.
3. **Ghép sẵn** mỗi mục của Chương I với dòng cùng số trong bảng dữ liệu. Ghép này không tính là một bước khi đi theo quan hệ.
4. **Vector** tính trên `path` cộng nguyên văn, để đoạn ngắn như "≥ 60 ngày" vẫn mang ngữ cảnh "hiệu lực E-HSDT".
5. **Đọc cả Chương I.** Bước trích yêu cầu chỉ nhận những điều khoản Chương I được dẫn tới, vì đây là mẫu chung.

Số đếm thử trên HSMT mẫu, bằng một mẫu chữ hẹp: 45 chỗ dẫn dạng "Mục 18.8 E-CDNT" ở trang 1 tới 35, 5 chỗ ở trang 36 tới 66, 19 chỗ ở trang 67 tới 129. "Nghị định số 24/2024/NĐ-CP" được nhắc 23 lần.

HSMT sửa đổi: so `text_hash` từng điều khoản, chỉ nạp và trích lại phần đã đổi.

### 5.2 Các nguồn khác

| Nguồn | Khi nào nạp | Ghi chú |
|---|---|---|
| Yêu cầu | Sau khi người xác nhận | Nối `SOURCED_FROM` bằng câu trích, `OF_TYPE` theo loại |
| Ca trượt | Khi người lưu ca | Phải có loại lý do. Ca không có căn cứ chỉ dùng làm gợi ý |
| Dặn dò | Khi người chọn "nhớ" | Gắn loại yêu cầu, tùy chọn |
| Luật | Theo lô, từ nguồn công khai | Cắt theo điều, khoản. Bắt buộc có `valid_from`. Nguồn chưa chốt |

### 5.3 Vector

- Mô hình: BGE-M3, theo thiết kế gốc. Chạy trong hạ tầng của mình, nên nội dung hồ sơ không ra ngoài khi tính vector.
- Đi qua một cửa duy nhất `embedding/embedder.py`, như `llm/` là cửa duy nhất gọi mô hình. Cửa này gọi một máy chủ trong mạng nội bộ qua `POST /v1/embeddings` kiểu OpenAI, đặt bằng `ANTOVA_EMBEDDER_URL`. Mỗi vector ghi tên mô hình, đổi mô hình thì vector cũ không được dùng.
- **Chưa có embedder thì hệ thống vẫn chạy** bằng so chữ và đồ thị. Vector là lớp thêm, không phải điều kiện.
- Đã thử BGE-M3 trên HSMT mẫu, số đo ở mục 12. Mô hình chạy trong container `embedder` của `docker-compose.yml` (Text Embeddings Inference, cổng 8090 chỉ mở cho máy đó). Bản ai-service trên Vercel không chạy được mô hình cỡ này trong tiến trình, nên nơi triển khai cần một máy chạy container này (mục 13).

## 6. Truy xuất: RAG lai và GraphRAG

### 6.1 Bốn kiểu câu hỏi

| Kiểu | Ví dụ | Cách tìm |
|---|---|---|
| Tra một chỗ | "Hiệu lực hồ sơ dự thầu bao nhiêu ngày?" | Tìm lai, lấy thêm mục cha |
| Nhiều bước | "Gói này có phải nộp thư bảo lãnh không?" | Tìm lai, rồi đi theo quan hệ 2 bước |
| Kinh nghiệm | "Công ty từng trượt vì gì ở phần bảo lãnh?" | Từ loại yêu cầu tới ca trượt, dặn dò |
| Tổng hợp | "Gói này có những điều kiện gây loại nào?" | Không tìm kiếm. Code gom yêu cầu đã xác nhận theo nhóm, như `requirements/render.py` |

Chọn kiểu bằng luật trước: câu hỏi có số mục hoặc tên điều luật, có từ "từng", "trượt", "tất cả". Không rõ thì mô hình nhỏ chọn một trong bốn giá trị.

Kiểu "tổng hợp" là chỗ GraphRAG thông thường phải cho mô hình tự gom cụm và tự tóm tắt. Ở đây miền đấu thầu đã có sẵn 9 nhóm, nên code gom từ dữ liệu đã xác nhận và không có bản tóm tắt nào do mô hình tự viết.

### 6.2 Sáu bước

```mermaid
flowchart LR
    Q[Câu hỏi] --> A[1 Hiểu câu hỏi]
    A --> B[2 Tìm điểm khởi đầu]
    B --> C[3 Đi theo quan hệ]
    C --> D[4 Xếp và đóng gói]
    D --> E[5 Mô hình trả lời]
    E --> F[6 Code kiểm, dựng giải thích]
```

1. **Hiểu câu hỏi.** Mô hình nhỏ viết lại theo thuật ngữ (đang có). Code bắt số mục, tên điều luật. Mô hình nhỏ đoán loại yêu cầu trong danh sách đóng.
2. **Tìm điểm khởi đầu,** gộp ba nguồn bằng cách cộng nghịch đảo thứ hạng:
   - So chữ BM25 trên điều khoản, cả câu gốc lẫn câu viết lại.
   - Vector.
   - Khớp chính xác: câu hỏi nêu "Mục 18.8" thì lấy thẳng điều khoản đó. Đoán được loại thì lấy các điểm cùng loại.
3. **Đi theo quan hệ** từ các điểm khởi đầu. Loại quan hệ được đi tùy kiểu câu hỏi. Điểm của một điểm tới sau giảm theo số bước và theo nguồn gốc quan hệ.
4. **Xếp và đóng gói** trong 24.000 ký tự. Mỗi đoạn có mã (`K1`, `K2`), số mục, trang. Kèm danh sách quan hệ giữa các đoạn, để mô hình thấy vì sao chúng đi cùng nhau.
5. **Mô hình trả lời** kèm số trang và câu trích. Mô hình không tự khai mã đoạn: code khớp từng câu trích với điều khoản đã gửi.
6. **Code kiểm và dựng giải thích** (mục 7).

Tham số khởi đầu, chỉnh theo số đo: 8 điểm khởi đầu, đi tối đa 2 bước, mỗi bước điểm còn một nửa, quan hệ `AI` còn một nửa nữa.

### 6.3 Ví dụ: bảo đảm dự thầu

Câu hỏi: "Gói này có phải nộp thư bảo lãnh dự thầu không?"

| Bước | Lấy được | Nhờ |
|---|---|---|
| Tìm | Mục 18.1, trang 17: phải có bảo đảm dự thầu, dưới 50 triệu thì theo Mục 18.8 | So chữ |
| Đi 1 bước | Mục 18.8, trang 20: dưới 50 triệu thì không đính kèm thư, cam kết trong đơn dự thầu | `REFERS_TO`, câu "theo quy định tại Mục 18.8 E-CDNT" |
| Đi 2 bước | Mục 18.2, trang 18: giá trị ghi ở bảng dữ liệu | `REFERS_TO` |
| Ghép sẵn | Dòng E-CDNT 18.2, trang 40: giá trị để trống, tra E-TBMT | `PAIRS_WITH` |

Câu trả lời đúng là: tùy giá trị bảo đảm dự thầu, HSMT để trống giá trị này, cần tra E-TBMT.

Chạy thử khâu tìm theo trang hiện nay (`pick_pages`, 24.000 ký tự) trên chữ của HSMT mẫu, chưa qua bước viết lại câu hỏi:

| Câu hỏi | Lấy được | Thiếu |
|---|---|---|
| "Gói này có phải nộp thư bảo lãnh dự thầu không?" | Trang 17, 20 | Trang 18, 40 |
| "Có cần giấy của ngân hàng đứng ra bảo đảm khi nộp hồ sơ không?" | Trang 17, 18 | Trang 20, 40 |

Cả hai lần đều thiếu trang 40, là nơi cho biết giá trị bị để trống. Chữ lấy bằng `pdftotext`, không phải bộ đọc của ứng dụng, nên số trang lấy được có thể lệch chút khi chạy thật.

### 6.4 Trích yêu cầu không dùng tìm kiếm

Tìm kiếm chỉ lấy vài đoạn gần nhất nên dễ sót. Trích phải đọc hết. Bước trích chỉ dùng đồ thị để lấy **cụm điều khoản có dẫn chiếu tới nhau** (mục 8.2).

## 7. AI giải thích thế nào

**Lời giải thích là dữ liệu do code ghi lại trong lúc chạy, không phải đoạn văn mô hình tự kể.** Mô hình kể lại cách nó nghĩ thì không kiểm được và có thể không đúng với việc nó đã làm. Dấu vết của code thì kiểm lại được từng dòng.

Sáu lớp, lớp nào cũng do code dựng:

| Lớp | Trả lời câu hỏi | Lấy từ |
|---|---|---|
| Căn cứ | Dựa vào đâu? | Số trang, số mục, câu trích. Code đối chiếu nguyên văn với đoạn được dẫn |
| Đường đi | Vì sao lấy đoạn đó? | Các quan hệ đã đi qua, kèm nguồn gốc và câu trích của từng quan hệ |
| Phép so | Vì sao đạt hay không đạt? | Hai giá trị, phép so, nguồn của mỗi giá trị, và mức cần có để đạt |
| Phạm vi | Đã tìm ở đâu, chưa tìm ở đâu? | Số điều khoản đã tìm, chương đã nạp, trang không đọc được, dẫn chiếu chưa có đích |
| Cờ | Chỗ nào chưa chắc? | Trang scan, quan hệ AI đề xuất, câu suy ra, số để trống, hai đoạn mâu thuẫn |
| Dấu vết | Chạy lại có ra như cũ không? | `ai.trace`: mã các đoạn, mô hình, phiên bản prompt |

Ví dụ cho câu hỏi ở mục 6.3, theo dạng mã giai đoạn 0 đang trả. Số trong `scope` là số đo trên HSMT mẫu. Kiểu câu hỏi và mã dấu vết (`ai.trace`) có từ giai đoạn 1:

```json
{
  "found": true,
  "answer": "Tùy giá trị bảo đảm dự thầu. Từ 50 triệu đồng thì phải có thư bảo lãnh. Dưới 50 triệu thì cam kết trong đơn dự thầu. HSMT để trống giá trị này, cần tra E-TBMT.",
  "citations": [
    { "page": 17, "quote": "..." },
    { "page": 20, "quote": "..." },
    { "page": 40, "quote": "..." }
  ],
  "explanation": {
    "evidence": [
      { "id": "K1", "number": "18.1", "path": "Chương I. CHỈ DẪN NHÀ THẦU > 18. Bảo đảm dự thầu > 18.1", "pages": [17, 18], "foundBy": "TEXT", "cited": true },
      { "id": "K2", "number": "18.2", "path": "...", "pages": [18], "foundBy": "LINK", "cited": false },
      { "id": "K3", "number": "18.8", "path": "...", "pages": [20], "foundBy": "LINK", "cited": true },
      { "id": "K4", "number": "E-CDNT 18.2", "path": "...", "pages": [40], "foundBy": "LINK", "cited": true }
    ],
    "paths": [
      { "source": "K1", "target": "K3", "relation": "REFERS_TO", "origin": "CODE", "page": 17, "quote": "Mục 18.8 E-CDNT" },
      { "source": "K3", "target": "K2", "relation": "REFERS_TO", "origin": "CODE", "page": 20, "quote": "Mục 18.2 E-CDNT" },
      { "source": "K2", "target": "K4", "relation": "PAIRS_WITH", "origin": "CODE", "page": 40, "quote": "E-CDNT 18.2" }
    ],
    "scope": { "clausesSearched": 317, "chapters": ["I", "II", "III", "IV", "V", "VI", "VII"], "unresolvedLinks": 1 },
    "flags": ["VALUE_LEFT_BLANK"]
  }
}
```

Với kết quả chấm, lớp "phép so" do bộ chấm dựng, không gọi mô hình. Số liệu là minh họa:

```json
{
  "status": "khong_dat",
  "rule": {
    "left": { "value": 120, "unit": "ngay", "source": { "document": "Thư bảo lãnh", "page": 1, "quote": "Hiệu lực: 120 ngày" } },
    "op": ">=",
    "right": { "value": 150, "unit": "ngay", "source": { "page": 40, "quote": "..." } }
  },
  "passWhen": "Từ 150 ngày trở lên",
  "precedents": [{ "lossCaseId": "...", "same": "Cùng loại yêu cầu", "different": "Số ngày của gói này" }]
}
```

Bảy luật:

1. Câu trả lời phải có câu trích, và code khớp mỗi câu trích với một điều khoản đã gửi. Trả lời mà không có căn cứ thì bị từ chối, như hiện nay.
2. Câu trích phải có nguyên văn **trong đúng đoạn được dẫn**, không chỉ ở đâu đó trong hồ sơ.
3. Con số trong câu trả lời phải có trong câu trích. Dùng lại `service/numbers.py`. Giai đoạn 0 mới gắn cờ `NUMBER_WITHOUT_QUOTE`, chưa từ chối câu trả lời.
4. "Không tìm thấy" luôn kèm phạm vi đã tìm. Chương chưa nạp thì nói rõ là chưa nạp.
5. Không có xác suất hay điểm tin cậy. Chỗ chưa chắc thể hiện bằng cờ.
6. Tiền lệ luôn có dòng "giống" và "khác". Phần so được bằng số thì code so, phần còn lại ghi "AI đề xuất".
7. Lời mô hình diễn giải thêm, nếu có, nằm ở trường riêng và không bao giờ là căn cứ.

Hai kiểu trượt đã đo được ở TovaBot và lớp nào bắt:

| Kiểu trượt | Lớp bắt |
|---|---|
| Dẫn điều khoản có thật nhưng không phải điều được hỏi | Căn cứ ghi số mục và `path`, người đọc thấy ngay đoạn thuộc mục nào |
| Báo "không thấy" dù hồ sơ có ghi | Phạm vi cho biết đã tìm bao nhiêu điều khoản, ở chương nào |

## 8. Dùng ở đâu

### 8.1 TovaBot

Dùng trọn mục 6 và 7. Thay đổi so với hiện nay: tìm theo điều khoản, thêm vector và quan hệ, gửi cả thuật ngữ đã viết lại cho bước trả lời, kiểm con số, trả về `explanation`.

### 8.2 Trích yêu cầu

1. **Trích lần một,** như hiện nay.
2. **Bảng kiểm cố định.** Code đi qua các loại gần như gói nào cũng có. Loại chưa có yêu cầu thì ghi "Chưa tìm thấy". Bản đầu lấy nhóm "mỗi gói một ngưỡng" trong `requirements/merge.py`, chuyên gia thêm bớt.
3. **Đọc lại từng dòng.** Code đánh số dòng. AI gán nhãn cho mỗi dòng: yêu cầu, điều kiện kèm theo, dẫn chiếu, không liên quan. Code kiểm không dòng nào thiếu nhãn. Dòng mang nhãn "yêu cầu" mà chưa có yêu cầu nào dẫn tới thì hỏi lại, vẫn không ra thì vào `needsReview`.
4. **Ràng buộc.** Yêu cầu có dẫn chiếu thì lấy cụm điều khoản trong 2 bước, AI đọc cả cụm và trả `when`, `otherwise`.
5. **Cổng chống bịa** kiểm câu trích ở mọi trang trong chuỗi. Câu AI suy ra mang cờ `inferred`, chỉ thành yêu cầu sau khi người duyệt.

```json
{
  "name": "Thư bảo lãnh dự thầu",
  "when": "Giá trị bảo đảm dự thầu từ 50 triệu đồng trở lên",
  "otherwise": "Cam kết trong đơn dự thầu",
  "inferred": false,
  "sources": [{ "page": 17, "quote": "..." }, { "page": 20, "quote": "..." }, { "page": 40, "quote": "..." }]
}
```

Chưa biết điều kiện `when` có xảy ra không thì kết quả chấm là **Chưa rõ**, và hệ thống hỏi người dùng số còn thiếu.

### 8.3 Risk Radar

```mermaid
flowchart LR
    A[Gói trượt] --> B[Người ghi lý do, loại, căn cứ]
    B --> C[AI soạn mẫu kiểm nháp]
    C --> D[Chuyên gia sửa, duyệt hoặc bỏ]
    D --> E[Mẫu kiểm có hiệu lực]
    E --> F[Bộ chấm chạy trên gói sau]
    F --> G[Cảnh báo kèm giải thích]
    G -- gói này cũng trượt --> A
```

- **Tìm ca liên quan** bằng kiểu "kinh nghiệm" ở mục 6.1: từ yêu cầu của gói tới loại, rồi tới ca trượt và dặn dò cùng loại. Trong một loại thì xếp bằng vector. Hiện chỉ lọc theo lĩnh vực của gói.
- **Mẫu kiểm** là phép so giữa hai trường, không chứa con số của ca cũ: `left`, `op`, `right`, tên trường lấy từ danh sách loại yêu cầu. Thiếu giá trị thì Chưa rõ. Mẫu chưa duyệt không chạy trên hồ sơ thật.
- **Hai lớp cảnh báo.** Mẫu kiểm đã duyệt do bộ chấm chạy, được tới mức gây loại. Mô hình so với ca trượt (`/v1/risk-scans` đang có) chỉ được nêu gợi ý.
- Không có ca phù hợp thì ghi phạm vi đã tìm, không tạo cảnh báo.

Mẫu một ngưỡng trùng với việc bộ chấm vốn làm. Giá trị thêm nằm ở ca gốc đi kèm cảnh báo, và ở phép so **hai trường**. Ví dụ từ Mục 18.3 trang 18 của HSMT mẫu: thư bảo lãnh ký trước ngày phát hành E-HSMT là không hợp lệ, tức là so ngày ký với ngày phát hành.

### 8.4 Luật

Hiện điều luật mà HSMT dẫn (quan hệ `CITES_LAW`) cạnh yêu cầu, và báo khi văn bản được dẫn không còn hiệu lực tại ngày của gói. **Hệ thống trích luật, không diễn giải luật.**

Vì sao cần ngày hiệu lực: HSMT mẫu dẫn Nghị định 24/2024/NĐ-CP, còn tài liệu kỹ thuật v7 ghi Nghị định 214/2025 có hiệu lực từ 04/08/2025 và đã được sửa đổi. Cả hai chưa đối chiếu với Công báo.

## 9. API và việc của backend

### 9.1 ai-service

| API | Trạng thái | Việc |
|---|---|---|
| `POST /v1/document-indexes` | Đã có | Nhận `companyId`, `tenderId`, `pages`. Trả số điều khoản, số quan hệ, dẫn chiếu chưa có đích, trang không có chữ, số vector |
| `PUT /v1/knowledge-items/{id}` | Đã có cho văn bản luật | Thêm hoặc sửa một văn bản luật kèm ngày hiệu lực. Gọi lại nhiều lần vẫn ra một kết quả. Ca trượt không đi qua đây: backend gửi kèm từng câu hỏi (`lossCases`), vì backend đã có sẵn câu truy vấn lọc theo công ty |
| `DELETE /v1/knowledge-items/{id}` | Đã có | Gỡ khỏi chỉ mục |
| `POST /v1/answers` | Đã mở rộng | Nhận thêm `companyId`, `tenderId`, `lossCases`. Trả thêm `explanation` |
| `POST /v1/requirement-extractions` | Mở rộng một phần | Đã trả danh sách "Chưa tìm thấy" (`notFound`). Chưa có `when`, `otherwise`, `inferred` |
| `POST /v1/risk-scans` | Đã mở rộng | Trả thêm `explanation` cho từng cảnh báo |

- Trường mới đều tùy chọn, không phá hợp đồng đang có.
- Nạp chỉ mục không gọi mô hình ngôn ngữ, nên chạy giống nhau ở chế độ `mock` và `api`.
- Lệnh nào gọi mô hình vẫn phải có bản `mock`, kết quả mang dấu `[Mẫu]`.

### 9.2 Backend

1. **Job nạp tài liệu** chạy sau khi lưu HSMT. Backend giữ trạng thái đang nạp, đã nạp, lỗi. Nạp lỗi không chặn việc lưu file. **Đã có:** `DocumentIndexJob`, trạng thái nằm trên `tender_document`.
2. **Ca trượt đi kèm câu hỏi.** **Đã có:** `QuestionService.ask` gửi các ca công ty được thấy trong `lossCases`, lấy qua một sự kiện nghe đồng bộ vì `aihub` không được gọi `riskradar`. Cách dùng sự kiện này là lần đầu trong repo, cần người phụ trách backend xem lại. Chưa có job đẩy yêu cầu và dặn dò.
3. **Lưu `explanation`** nguyên dạng JSON cùng câu trả lời, cảnh báo và yêu cầu, rồi trả nguyên cho bên gọi. **Đã có** cho câu trả lời và cảnh báo: chỉ trả khi đọc một bản ghi, không trả trong danh sách đang được hỏi lại mỗi giây. Chưa có cho yêu cầu.
4. **Bảng `requirement`** thêm loại, ngưỡng, nhóm (việc H4), và `when_text`, `otherwise_text`, `inferred`, các căn cứ ngoài căn cứ đầu.
5. **Bảng `loss_case`** thêm `bid_id`, `reason_code`, căn cứ (api-agent mục 4.6), và mã loại yêu cầu.
6. **Bảng mẫu kiểm và bảng luật,** mới. Bảng luật không có `company_id`.
7. **API chấm** trả lớp "phép so" ở mục 7.
8. **Thời gian chờ riêng** cho lệnh nạp và lệnh trích. Mức 60 giây hiện nay không đủ khi thêm lượt đọc lại.
9. **Lệnh dựng lại chỉ mục** từ bản gốc, dùng khi chỉ mục lệch hoặc đổi mô hình vector.

Mọi lệnh gọi sang ai-service nằm ở lớp `job`, ngoài transaction. `company_id` lấy từ token.

## 10. Dữ liệu chung và dữ liệu riêng

| Loại | Ví dụ | Ai thấy | Gửi cho mô hình |
|---|---|---|---|
| Công khai | HSMT, luật, kết quả lựa chọn nhà thầu đã đăng | Mọi công ty | Được |
| Ca trượt dùng chung | `loss_case` có `company_id` trống | Mọi công ty | Được |
| Riêng của công ty | Năng lực, ca trượt riêng, dặn dò, bản nháp | Chỉ công ty đó | Theo luật che dữ liệu hiện có |
| Giá dự thầu | Giá, phương án giá | Chỉ công ty đó | **Không bao giờ,** kể cả vào chỉ mục |

- Mẫu kiểm rút từ ca trượt riêng thì cũng là riêng.
- Test bắt buộc: công ty A tìm kiếm không bao giờ ra điểm hay quan hệ của công ty B.
- Repo đang công khai: dữ liệu thử chỉ dùng HSMT công khai và hồ sơ giả.

## 11. Đo

Quyết định bằng số, trên cùng một bộ câu hỏi:

| Cấu hình | Mô tả |
|---|---|
| A | BM25 theo trang, đang chạy |
| B | BM25 theo điều khoản |
| C | B cộng vector |
| D | C cộng đi theo quan hệ |
| E | LightRAG, để so sánh |

| Chỉ số | Cách đo | Hiện có |
|---|---|---|
| Đoạn có đáp án nằm trong phần gửi cho mô hình | So với trang đáp án của từng câu | Đã đo, mục 12.1 |
| Dẫn đúng trang | 19 câu hỏi cũ | 8 tới 9 trên 19 ở cấu hình A |
| Câu trả lời có con số khớp câu trích | Code đếm | Chưa có |
| Ý có căn cứ kiểm được | Code đếm, mục tiêu là mọi ý | Chưa có |
| Dẫn chiếu tìm thấy đích | Code đếm | 124 trên 125 ở HSMT mẫu |
| Tỷ lệ sót khi trích | So với đáp án người duyệt | Chưa có đáp án đã duyệt |
| Thời gian tìm | Ghi vào `ai.trace` | Đã ghi thời gian tìm. Chưa ghi số lượt gọi mô hình |

Bộ 19 câu hỏi cũ chưa nằm trong repo. Thay vào đó đã có bộ 18 câu kèm trang đáp án ở `seed/tovabot/cau_hoi.json`, chưa được người soát.

## 12. Giai đoạn

| Giai đoạn | Làm gì | Ai | Xong khi |
|---|---|---|---|
| 0, làm ngay | `etl/clauses.py`, `etl/links.py`: cắt điều khoản, nối dẫn chiếu. `embedding/graph.py`, `embedding/retrieve.py`: đồ thị trong bộ nhớ, tìm theo điều khoản rồi đi theo quan hệ. `embedding/trace.py`: dựng `explanation`. TovaBot dùng luồng mới | Thịnh | Từ Mục 18.1 (trang 17) ra được Mục 18.8 (trang 20) và dòng E-CDNT 18.2 (trang 40). Có số đo cấu hình A, B, D trên 19 câu |
| 1, đã làm | `ai.node`, `ai.edge`, `ai.trace`. Hai API nạp. Vector BGE-M3. Job nạp và lưu `explanation` ở backend | Thịnh, Hiếu | Có số đo cấu hình C. Tắt ai-service rồi bật lại không phải nạp lại |
| 2, làm một phần | Nạp yêu cầu, ca trượt, dặn dò. Kiểu câu hỏi "kinh nghiệm". Bảng kiểm, đọc lại, ràng buộc khi trích. Mẫu kiểm và API chấm | Thịnh, Hiếu, chuyên gia | Chuỗi bảo đảm dự thầu chạy trọn: yêu cầu có điều kiện, cảnh báo kèm ca gốc và giải thích |
| 3, làm một phần | Luật có ngày hiệu lực. So với LightRAG. Xếp lại bằng bge-reranker nếu số đo cần | Thịnh | Có số đo cấu hình E |

Giai đoạn 0 không cần database, không cần embedder, không đổi hợp đồng với backend.

### 12.1 Tình trạng ngày 31/12/2026

Mã nằm trên nhánh `feat/kho-kien-thuc`, đã commit từng giai đoạn, chưa push. Mặc định mọi thứ tắt: không đặt `ANTOVA_TOVABOT_SEARCH=clauses` thì TovaBot chạy như trước.

| Giai đoạn | Đã có | Chưa có |
|---|---|---|
| 0 | Cắt điều khoản, nối dẫn chiếu, tìm theo đồ thị, `explanation`, lệnh đo bằng mô hình thật | Dẫn chiếu tới biểu mẫu và E-ĐKC |
| 1 | `ai.document`, `ai.node`, `ai.edge`, `ai.node_vector`, `ai.trace`. `POST /v1/document-indexes`. Vector làm phiếu bầu thứ ba. Backend: job nạp, lưu và trả `explanation` | Lệnh dựng lại chỉ mục. Script dev chưa đặt `ANTOVA_AI_DATABASE_URL` (container máy chủ vector đã có, bật qua `ANTOVA_EMBEDDER_URL`) |
| 2 | Câu hỏi về kinh nghiệm dùng ca trượt backend gửi kèm. Hỏi lại khi bỏ sót dòng E-CDNT. `explanation` cho cảnh báo rủi ro. Bảng kiểm `notFound` | `when`, `otherwise`, `inferred`. Đọc lại từng dòng. Mẫu kiểm và API chấm. Nạp yêu cầu và dặn dò. Trục loại yêu cầu |
| 3 | Code đọc chỗ HSMT dẫn văn bản luật, báo hiệu lực theo ngày. `PUT` và `DELETE /v1/knowledge-items/{id}` | Nguồn văn bản luật, bảng luật ở backend. So với LightRAG. Xếp lại bằng reranker |

Phần chưa có của giai đoạn 2 và 3 đều chờ một quyết định ở mục 13 hoặc một nguồn dữ liệu, không phải chờ viết mã.

**Số đo trên HSMT mẫu 171 trang** (317 điều khoản, 125 quan hệ sau lượt soát ngày 31/12/2026, trước đó 116, 1 dẫn chiếu không có đích):

- Cắt và tìm mất khoảng 25 ms mỗi câu hỏi. Nạp vào PostgreSQL 53 ms, nạp lại cùng nội dung 14 ms. Tính 317 vector mất 28 giây trên Apple GPU, mỗi câu hỏi thêm 45 tới 90 ms. Với container trong `docker-compose.yml` (Docker 2 CPU, không GPU): lệnh nạp trả lời sau 37 giây với 56 trên 317 vector, phần còn lại tính nốt ở nền, đủ sau khoảng 6 phút; mỗi câu hỏi thêm khoảng 100 ms.
- Thử toàn tuyến trên máy, backend thật gọi ai-service thật và PostgreSQL 17: nạp HSMT xong 0,6 giây thì chỉ mục báo `DONE`, câu trả lời lưu được `explanation` và chỉ trả khi đọc từng câu hỏi.

SmartBot thật, 18 câu tự đặt, mỗi câu hai lượt, một câu chỉ tính đúng khi đúng cả hai lượt:

| Cấu hình | Đúng | 10 câu dùng chữ của HSMT | 8 câu lời thường | Gửi đủ trang có đáp án |
|---|---|---|---|---|
| A, tìm theo trang | 10 trên 18 | 7 | 3 | 13 trên 18 |
| D không vector, điều khoản và dẫn chiếu | 12 trên 18 | 10 | 2 | 16 trên 18 |
| D có vector | 15 trên 18 | 10 | 5 | 18 trên 18 |

- Riêng khâu tìm trên 8 câu lời thường, không viết lại câu hỏi: 1, 2 và 8 câu gửi đủ trang theo thứ tự trên. Có viết lại câu hỏi: 4, 6 và 8. Vector là thứ giúp nhiều nhất khi người dùng không dùng chữ của HSMT.
- Cờ không phải là bộ phát hiện câu sai: 7 trên 13 câu trả lời sai có cờ, và 10 trên 55 câu đúng cũng có cờ.
- Mười tám câu do người viết mã tự đặt, trên một HSMT. Đủ để thấy hướng, chưa đủ để kết luận con số. Bộ 19 câu cũ không có trong repo nên chưa đo trên đó.
- Bộ câu hỏi và lệnh đo đã nằm trong repo: `seed/tovabot/cau_hoi.json`, `python -m app.pipeline.tovabot`.

**Soát chéo:** hai lượt soát mã ai-service bởi agent khác tìm ra 22 lỗi. Đã sửa 21 lỗi, mỗi lỗi có test. Lỗi còn lại là giới hạn đã biết: một dòng dài hơn 24.000 ký tự thành một điều khoản không bao giờ được gửi, cách tìm theo trang cũng có giới hạn này với một trang quá dài. Lượt soát backend không thấy lỗi chặn, năm điểm nêu ra đã sửa. Không lượt nào thấy dữ liệu của công ty này lộ sang công ty khác.

**Soát chéo cả nhánh ngày 31/12/2026**, ba agent chưa đọc mã, mỗi agent một vùng, chỉ đọc:

| Vùng | Tìm ra | Đã xử lý |
|---|---|---|
| Cắt, nối, tìm, giải thích | 6 điểm lớn, 8 điểm nhỏ, không có lỗi chặn | Sửa 13, mỗi điểm có test. Điểm thứ 14 (cột "gửi đủ trang" thiên về cách tìm theo điều khoản) ghi thành lời chú cạnh bảng đo |
| Kho, API, luồng trả lời | 4 điểm lớn, 8 điểm nhỏ, không có lỗi chặn | Sửa cả 12, có test. Riêng thứ tự hai lệnh nạp chỉ sửa một nửa: hai lệnh chạy lần lượt, lệnh tới sau được giữ; chưa có số phiên bản từ backend để từ chối lệnh nạp bản cũ tới muộn |
| Backend | 2 điểm lớn, 2 điểm nhỏ, không có lỗi chặn | Sửa cả 4 |

- Điểm đáng kể nhất: backend loại mọi câu trả lời không có câu trích, nên câu trả lời chỉ dựa trên ca trượt (đúng thứ `lossCases` sinh ra để làm) không bao giờ thành công. Nay response có `caseIds`, backend nhận khi mọi id là ca nó đã gửi kèm câu hỏi đó.
- Lần test backend hỏng một lần không rõ lý do nhiều khả năng do job lập chỉ mục chạy nền đua với lúc test khai mock. Các test nạp HSMT nay chờ job xong rồi mới đi tiếp.
- Lời giải thích từng có thể nói sai: báo một quyết định là luật, cho luật cũ mượn hiệu lực của luật mới, trỏ "Mục 2.2 Chương III" vào đoạn không có 2.2, coi "danh mục 18" là số mục. Các chỗ này đã sửa theo hướng không chắc thì nói ít đi.
- Không lượt nào thấy đường để công ty này đọc, ghi đè hay xóa dữ liệu của công ty khác.
- Khi đo với container BGE-M3 lộ thêm một lỗ hổng của khâu tìm: điều khoản được chọn để lấp phần ký tự còn trống không kéo theo nửa còn lại của nó (Mục 7.5 được gửi mà dòng E-CDNT 7.5 thì không). Đã sửa, có test.
- Riêng khâu tìm, không gọi mô hình và không viết lại câu hỏi, đo lại sau khi sửa trên 17 câu có ghi trang đáp án: có vector của container 17 trên 17 (câu lời thường 8 trên 8), không vector 13 trên 17 (câu lời thường 4 trên 8). Trước lượt sửa, không vector là 11 trên 17.
- Bảng đo với SmartBot ở trên lấy trước lượt sửa này và chưa đo lại.

Chuyển sang database đồ thị khi gặp một trong ba dấu hiệu: thường xuyên đi từ 4 bước trở lên trên hàng triệu quan hệ và đo thấy chậm, cần thuật toán đồ thị, hoặc người dùng cần tự khám phá đồ thị. Khi đó PostgreSQL vẫn là bản gốc, chỉ viết lại lớp truy vấn trong `embedding/`.

## 13. Cần chốt

| # | Câu hỏi | Ai | Đang tạm lấy |
|---|---|---|---|
| 1 | Embedder chạy ở đâu. VNPT có API tính vector không | Thịnh, ban tổ chức | Container riêng chạy BGE-M3, đã có trong `docker-compose.yml`. Còn mở: máy nào chạy nó ở nơi triển khai, và có GPU không (không GPU thì một HSMT 171 trang cần khoảng 6 phút mới đủ vector) |
| 2 | Một bộ tên loại yêu cầu (việc T3) | Thịnh, Hiếu | Tên trong `criteria.py` |
| 3 | Các bảng và job ở mục 9.2 | Hiếu | Như mục 9.2 |
| 4 | Bộ chấm xử lý `when` và `otherwise` thế nào | Hiếu | Chưa biết điều kiện thì Chưa rõ |
| 5 | Ai duyệt mẫu kiểm và quan hệ AI đề xuất (v7 mục 9.4 số 9) | Cả nhóm | Chưa có người |
| 6 | Danh sách loại trong bảng kiểm | Chuyên gia đấu thầu | Nhóm "mỗi gói một ngưỡng" trong mã |
| 7 | Nguồn văn bản luật (v7 mục 9.4 số 13) | Cả nhóm | Chưa có |
| 8 | Thời gian chờ lệnh trích và lệnh nạp | Hiếu, Thịnh | 180 giây, theo việc H6 |
| 9 | Kho 41 lượt trượt có lý do đang nằm ở đâu | Cả nhóm | Chưa thấy trong repo |

## 14. Cố ý không làm

| Bỏ | Vì sao |
|---|---|
| Để mô hình tự trích thực thể và tự gom cụm cho cả đồ thị | Quan hệ đã có sẵn trong HSMT, code đọc chắc hơn và giải thích được |
| Lấy lời mô hình tự kể làm lời giải thích | Không kiểm được |
| Xác suất trượt, điểm tin cậy | Kho ca còn nhỏ, con số sẽ gây hiểu nhầm |
| Dùng đồ thị để chấm | Chấm phải chạy trên bản gốc, bằng code |
| Dùng tìm kiếm cho bước trích | Dễ sót |
| AI diễn giải luật, tự duyệt mẫu kiểm, tự học từ chỗ người sửa | Người chịu trách nhiệm phải là người |
| Database đồ thị ngay từ đầu | Mục 12 |
