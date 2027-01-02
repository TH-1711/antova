# Hợp đồng chung D2, D5: chủ đầu tư và tin vnSocial

Để Hiếu (Spring Boot) và Thịnh (data-pipeline, ai-service) làm song song. Trạng thái: **đề xuất, chờ hai người chốt**. Căn cứ: mã trên `main` tại `3b0fc3f` ngày 02/01/2027, [vnsocial-cho-po.docx](../vnsocial-cho-po.docx), và skill [api-design](../../.agent/skills/api-design/SKILL.md).

Tên trường dùng chung với [ke-hoach-d1-d3-viec-8.md](ke-hoach-d1-d3-viec-8.md).

## 1. Tóm tắt

- **Bài báo lưu ở bảng nghiệp vụ do Spring Boot ghi**, không lưu ở schema `ai`. Đây là điểm khác lớn nhất so với file gốc.
- **Cụm dữ liệu đẩy bài vào Spring Boot**, giống cách đang đẩy gói thầu.
- **Spring Boot nối bài với chủ đầu tư và mã gói.** Từ điển tên đã nằm ở đó, nên không cần làm D6.
- **ai-service chỉ gắn nhãn**, nhận tối đa 10 bài một lần, không lưu gì.
- Giai đoạn 1 chỉ có **báo chí** và **Radar**. Mạng xã hội và ba màn còn lại ở giai đoạn 2, hợp đồng đã chừa chỗ.

## 2. Hai bên đang có gì

| Phần | Hiện có | Còn thiếu cho D2, D5 |
|---|---|---|
| data-pipeline tới backend | `POST /api/v1/tender-imports` và `/deadline-reminders/runs`, khóa `X-Import-Key` | Đường gửi bài. Bài đang ghi ra file rồi mất khi lượt chạy kết thúc |
| backend tới ai-service | `POST /v1/investor-news`: ai-service tự đọc RSS, chọn bài, gắn nhãn | Lệnh chỉ gắn nhãn cho bài gửi sang |
| backend tới giao diện | `POST /api/v1/bids/{bidId}/investor-news`, mỗi lần bấm là một lượt AI, không lưu | Đường đọc bài đã lưu |
| Chủ đầu tư | `tender.investor` là chữ tự do | Bảng, khóa, tên gọi khác |
| data-pipeline tới ai-service | Không có, `vercel.json` cũng không nối | Không cần |

### Khác gì so với file gốc

| File gốc | Hợp đồng này | Vì sao |
|---|---|---|
| Thịnh lưu bài ở schema `ai`, Hiếu làm API đọc | Hiếu lưu ở bảng nghiệp vụ | Quy ước của repo: backend không truy vấn schema `ai`, và chỉ `AiClient` của backend được gọi ai-service. Lưu ở `ai` thì bài không có đường vào lẫn đường ra |
| D6: API cho ai-service lấy danh sách gói, tên, tỉnh | Bỏ | Việc dò tên nằm ở backend |
| D7: cụm dữ liệu dò mã trong nội dung | Backend dò, cụm dữ liệu gửi kèm nội dung | Một chỗ dò, một bộ luật |
| Khóa chủ đầu tư là tên kèm tỉnh | Mã định danh, chưa có thì theo tên | Tỉnh là nơi thực hiện gói. Viettel có gói ở Hà Nội và Thái Nguyên, sẽ bị tách đôi |

Hệ quả: phần của Hiếu lớn hơn file gốc ghi, phần của Thịnh nhỏ đi.

## 3. Luồng và người giữ

```mermaid
sequenceDiagram
    autonumber
    participant V as vnSocial, RSS
    participant P as data-pipeline
    participant B as Spring Boot
    participant D as Database
    participant A as ai-service
    participant F as Giao diện

    P->>V: lấy bài mỗi ngày
    P->>B: POST /api/v1/tender-imports
    B->>D: gói thầu, chủ đầu tư
    P->>B: POST /api/v1/article-imports
    B->>D: bỏ trùng, nối, lưu bài PENDING
    B-->>P: 200 kèm số đếm
    Note over B,A: Job chạy sau khi transaction đã đóng
    B->>A: POST /v1/article-labels, 10 bài
    A-->>B: nhãn kèm câu trích đã kiểm
    B->>D: lưu nhãn
    F->>B: GET /api/v1/bids/{bidId}/articles
```

Gửi gói thầu trước, gửi bài sau. Ngược lại thì bài về chủ đầu tư mới sẽ không nối được.

| Việc | Ai |
|---|---|
| Đăng nhập vnSocial, phân trang, `province=all`, đổi sắc thái sang ba giá trị chung, bỏ tên người đăng | Thịnh, data-pipeline |
| Bỏ trùng trong một lượt chạy | Thịnh, data-pipeline |
| Bỏ trùng với bài đã lưu, nối với chủ đầu tư và mã gói, lưu, chọn công ty nào thấy | Hiếu, backend |
| Gắn nhãn, kiểm câu trích có trong bài | Thịnh, ai-service |
| Trạng thái gắn nhãn, chạy lại | Hiếu, backend |

## 4. Giá trị dùng chung

| Tên | Giá trị |
|---|---|
| `sourceType` | `PRESS`, `SOCIAL` |
| `sentiment` | `POSITIVE`, `NEUTRAL`, `NEGATIVE`, `null` |
| `label` | `LATE_PAYMENT`, `CANCELLED`, `SCHEDULE_CHANGE`, `COMPLAINT`, `AWARD`, `OTHER` (đang có), `EARLY_LEAD`, `POLICY` (thêm) |
| `labelStatus` | `PENDING`, `DONE`, `FAILED` |
| `mention` | `CODE` (có mã gói), `INVESTOR` (có tên chủ đầu tư), `PROVINCE` (chỉ cùng tỉnh) |
| `topicGoal` | `EARLY_ALERT`, `RISK`, `GO_NO_GO`, `KNOWLEDGE` |

Quy ước chung của repo vẫn áp dụng: JSON camelCase, thời gian ISO-8601, ID là UUID. Response của backend bọc trong `{"data": ...}`, của ai-service thì không bọc.

---

## 5. data-pipeline gọi Spring Boot

Cả ba đường dùng header `X-Import-Key`. Sai hoặc thiếu khóa thì 401 `unauthorized`. Một phần tử sai thì cả lô nhận 400 `validation_error`, không lưu gì, `details` ghi từng ô.

### 5.1 `POST /api/v1/tender-imports`, thêm trường (D2)

| Trường mới | Bắt buộc | Quy tắc |
|---|---|---|
| `investorCode` | Không | Tối đa 30. Mã định danh của đơn vị mời thầu trên muasamcong. Nguồn không có thì không gửi, không tự đặt |
| `sourceUrl` | Không | Xem D3 |

Response giữ nguyên `{"data": {"created", "updated"}}`. Bên gửi cũ không phải sửa gì.

### 5.2 `POST /api/v1/investor-aliases` (D2)

Tên gọi khác do người soạn, ví dụ báo viết "Viettel" thay cho tên đầy đủ. Chạy lại nhiều lần không sao.

```json
{
  "aliases": [
    { "investor": "TẬP ĐOÀN CÔNG NGHIỆP - VIỄN THÔNG QUÂN ĐỘI", "alias": "Viettel" }
  ]
}
```

- `aliases`: 1 tới 200 dòng. `investor`, `alias`: bắt buộc, tối đa 300.
- Chủ đầu tư chưa có, hoặc tên gọi khác đã thuộc đơn vị khác, thì bỏ dòng đó và báo lại. Các dòng còn lại vẫn lưu.

```json
{ "data": { "created": 1, "existing": 0, "unknownInvestors": [], "conflicts": [] } }
```

### 5.3 `POST /api/v1/article-imports` (D5)

```json
{
  "articles": [
    {
      "url": "https://vietnam.vn/bai-1.html",
      "title": "Bệnh viện đa khoa Đồng Nai gia hạn đóng thầu",
      "summary": "Thời điểm đóng thầu lùi thêm 10 ngày.",
      "content": "Toàn văn bài báo...",
      "publishedAt": "2027-01-02T02:00:00Z",
      "sourceType": "PRESS",
      "sourceName": "vietnam.vn",
      "sentiment": "NEUTRAL",
      "provinces": ["Đồng Nai"],
      "topicCode": "A5",
      "topicGoal": "RISK"
    }
  ]
}
```

| Trường | Bắt buộc | Quy tắc |
|---|---|---|
| `articles` | Có | 1 tới 50 bài một lần |
| `url` | Có | `http` hoặc `https`, tối đa 1000. Là khóa của bài |
| `title` | Có | Tối đa 500. Bài mạng xã hội không có tiêu đề thì lấy phần đầu đoạn trích |
| `summary` | Có | Tối đa 2000, được là `""`, không được `null` |
| `content` | Không | Tối đa 20.000. Chỉ để dò mã và tên. **Không lưu, không ghi log, không gửi cho mô hình** |
| `publishedAt` | Có | Có múi giờ |
| `sourceType`, `sourceName` | Có | `sourceName` tối đa 200, là tên báo, tên trang hoặc tên nền tảng. Không gửi tên cá nhân ở bất cứ trường nào |
| `sentiment` | Không | Giá trị lạ từ vnSocial thì gửi `null` |
| `provinces` | Không | Tối đa 5, viết giống `tender.province`, ví dụ "TP. Hồ Chí Minh" |
| `topicCode`, `topicGoal` | Không | Từ file cấu hình chủ đề. RSS không có |

**Làm sạch `url` trước khi gửi:** bài báo thì bỏ phần sau `?` và `#` như hiện nay. Bài mạng xã hội thì **chỉ bỏ tham số theo dõi** (`utm_*`, `fbclid`). `_to_article` trong `jobs/mentions.py` đang bỏ hết phần sau `?`, sẽ làm mọi video `youtube.com/watch?v=...` thành một đường dẫn.

**Trả về 200:**

```json
{ "data": { "created": 12, "updated": 3, "duplicates": 15, "unmatched": 20 } }
```

Tổng bốn số bằng số bài đã gửi. Backend xét từng bài theo thứ tự:

| Bước | Điều kiện | Đếm vào |
|---|---|---|
| 1 | `url` đã có trong database | `updated`, chỉ cập nhật `sentiment` |
| 2 | `url` lặp trong cùng lô, hoặc là bài `PRESS` trùng tiêu đề với bài đã có, đăng cách nhau tối đa 7 ngày | `duplicates`, không lưu |
| 3 | Không có mã gói, không có tên chủ đầu tư nào đã biết, và `topicGoal` không phải `EARLY_ALERT` hay `KNOWLEDGE` | `unmatched`, không lưu |
| 4 | Còn lại | `created`, lưu với `labelStatus` là `PENDING` |

Bài chỉ trùng tỉnh không đủ để lưu, vì gần như bài nào cũng nhắc tới một tỉnh.

---

## 6. Spring Boot gọi ai-service

### `POST /v1/article-labels` (mới)

Theo mẫu: `app/news/`. Dùng lại `NewsPages`, `INSTRUCTIONS` và cổng kiểm câu trích. `/v1/investor-news` giữ nguyên.

**Gửi:**

```json
{
  "articles": [
    { "id": "0b7c...", "title": "Bệnh viện đa khoa Đồng Nai gia hạn đóng thầu", "summary": "Thời điểm đóng thầu lùi thêm 10 ngày." }
  ]
}
```

**Nhận:**

```json
{
  "mode": "API",
  "labels": [
    { "id": "0b7c...", "label": "SCHEDULE_CHANGE", "quote": "Thời điểm đóng thầu lùi thêm 10 ngày" }
  ]
}
```

| Trường | Quy tắc |
|---|---|
| `articles` | 1 tới 10, `id` không trùng. `title` tối đa 500, `summary` tối đa 2000 |
| `labels` | Đúng một dòng cho mỗi bài, đủ mọi `id` đã gửi, không thêm `id` lạ |
| `label`, `quote` | Cùng có hoặc cùng `null`. Câu trích không có trong bài thì cả hai là `null`. `quote` tối đa 1000 |
| `mode` | `MOCK` hoặc `API`, bắt buộc |

- Chỉ gửi tiêu đề và tóm tắt bài công khai. Không gửi tên công ty, gói đang dự thầu hay `content`.
- Chế độ `mock`: trả `OTHER` kèm câu trích là phần đầu tiêu đề. Ghi `GIẢ LẬP` và `TODO` trong `mock.py`.
- Cả lệnh phải xong dưới 60 giây.

| Mã | Khi nào |
|---|---|
| 422 | Đầu vào sai |
| 502 | Mô hình lỗi hoặc trả sai mẫu, kèm `detail` tiếng Việt tối đa 300 ký tự |
| 503, 504 | Chưa sẵn sàng, quá thời gian |

### Backend xử lý kết quả

- `id` lạ, thiếu `id`, nhãn ngoài danh sách, hoặc chỉ có một trong hai trường `label` và `quote`: cả lô thành `FAILED`.
- `label` là `null`: bài vẫn `DONE` và vẫn hiện, ghi "Chưa gắn nhãn".
- Một lô lỗi không chặn lô khác.
- Mỗi lượt nhập nhặt thêm tối đa 100 bài còn lại, mới nhất trước: bài `FAILED`, hoặc `PENDING` bắt đầu quá 10 phút trước. Thử tối đa 3 lần mỗi bài.

**Khác mẫu:** quy ước của repo là không tự gọi lại khi AI lỗi, người dùng bấm chạy lại. Ở đây không có người bấm, nên chạy lại ở lượt ngày hôm sau và có trần 3 lần.

---

## 7. Giao diện gọi Spring Boot

Cần token. Công ty lấy từ token.

### `GET /api/v1/bids/{bidId}/articles?page=1&perPage=20`

Bài liên quan tới gói công ty đang làm. Gói không có hoặc của công ty khác thì 404. Không gọi AI.

```json
{
  "data": [
    {
      "id": "0b7c...",
      "title": "Bệnh viện đa khoa Đồng Nai gia hạn đóng thầu",
      "summary": "Thời điểm đóng thầu lùi thêm 10 ngày.",
      "url": "https://vietnam.vn/bai-1.html",
      "publishedAt": "2027-01-02T02:00:00Z",
      "sourceType": "PRESS",
      "sourceName": "vietnam.vn",
      "sentiment": "NEUTRAL",
      "verified": true,
      "mention": "INVESTOR",
      "labelStatus": "DONE",
      "label": "SCHEDULE_CHANGE",
      "quote": "Thời điểm đóng thầu lùi thêm 10 ngày",
      "aiMode": "API"
    }
  ],
  "meta": { "page": 1, "perPage": 20, "total": 1, "totalPages": 1 }
}
```

- Thứ tự: `CODE`, `INVESTOR`, `PROVINCE`; trong mỗi nhóm nhãn rủi ro đứng trước `AWARD`, `OTHER` và bài chưa có nhãn; rồi tới bài mới hơn.
- Một bài khớp nhiều cách thì chỉ hiện một lần, lấy cách mạnh nhất.
- `aiMode`, `label`, `quote` là `null` khi chưa gắn nhãn xong.
- `verified` do backend đặt: `PRESS` là `true`, `SOCIAL` là `false`.

### `GET /api/v1/article-coverage`

Để giao diện nói được "chưa có tin" khác với "nguồn đang tắt".

```json
{ "data": { "lastImportedAt": "2027-01-02T23:05:00Z", "since": "2026-12-26T00:00:00Z", "until": "2027-01-02T22:40:00Z" } }
```

Chưa nhập lần nào thì cả ba là `null`. `since`, `until` tính trên các lượt nhập 7 ngày gần nhất.

### Giai đoạn 2: `GET /api/v1/articles?label=EARLY_LEAD&page=1&perPage=20`

Cho Cảnh báo sớm (`EARLY_LEAD`), Go/No-Go (`AWARD`), Kho kiến thức (`POLICY`). Thêm `province` nếu cần lọc. `label` bắt buộc và chỉ nhận ba giá trị này. Response như trên, không có `mention`.

### Chuyển từ cách cũ

`POST /api/v1/bids/{bidId}/investor-news` giữ nguyên tới khi cách mới chạy ổn. Tên trường hai bên giống nhau nên thẻ tin dùng lại được. Tài khoản vnSocial hết hạn thì vẫn còn đường này, và RSS Báo Đấu thầu cũng đi được qua `article-imports`.

---

## 8. Database

Số changeset tính từ 034, vì 033 dành cho D3. Kiểm lại ngay trước khi gộp.

```sql
--changeset antova:034-investor
create table investor (
    id uuid primary key,
    identity_key varchar(310) not null unique,
    code varchar(30),
    name varchar(300) not null,
    name_key varchar(300) not null
);
create index investor_by_name_key on investor (name_key);

--changeset antova:034-investor-alias
create table investor_alias (
    id uuid primary key,
    investor_id uuid not null references investor (id),
    alias varchar(300) not null,
    alias_key varchar(300) not null unique
);
create index investor_alias_by_investor on investor_alias (investor_id);

--changeset antova:034-tender-investor
alter table tender add column investor_id uuid references investor (id);
create index tender_by_investor on tender (investor_id);

--changeset antova:035-article
create table article (
    id uuid primary key,
    url varchar(1000) not null unique,
    title varchar(500) not null,
    title_key varchar(500) not null,
    summary varchar(2000) not null,
    source_type varchar(10) not null,
    source_name varchar(200) not null,
    sentiment varchar(10),
    verified boolean not null,
    topic_code varchar(10),
    topic_goal varchar(20),
    published_at timestamp with time zone not null,
    created_at timestamp with time zone not null,
    label_status varchar(10) not null,
    label_attempts int not null,
    label_started_at timestamp with time zone,
    label varchar(20),
    quote varchar(1000),
    ai_mode varchar(10),
    failure_reason varchar(300)
);
create index article_by_title_key on article (title_key, published_at);
create index article_by_label_status on article (label_status, published_at);
create index article_by_label on article (label, published_at);

--changeset antova:035-article-mention
create table article_mention (
    id uuid primary key,
    article_id uuid not null references article (id) on delete cascade,
    kind varchar(10) not null,
    code varchar(30),
    investor_id uuid references investor (id),
    province varchar(100)
);
create index article_mention_by_article on article_mention (article_id);
create index article_mention_by_code on article_mention (code);
create index article_mention_by_investor on article_mention (investor_id);
create index article_mention_by_province on article_mention (province);

--changeset antova:035-article-import
create table article_import (
    id uuid primary key,
    imported_at timestamp with time zone not null,
    published_from timestamp with time zone not null,
    published_to timestamp with time zone not null
);
create index article_import_by_time on article_import (imported_at);
```

- Các bảng này là dữ liệu công khai, dùng chung mọi công ty, nên không có `company_id`. Công ty nào thấy bài nào được tính lúc đọc, từ gói của chính công ty đó.
- Không có bảng nối bài với gói. Bài giữ mã và chủ đầu tư, nên gói nhập sau vẫn thấy bài cũ của cùng chủ đầu tư.
- Mã `PL` cũng được lưu ở `article_mention.code`. Khi D4 có kế hoạch thật thì nối được ngay.
- `tender.investor` giữ nguyên để hiện. `investor_id` trống nghĩa là chưa xác định.

## 9. Luật nhận ra chủ đầu tư

Chỉ viết ở backend, bên khác gửi tên nguyên văn.

**Chuẩn hóa tên (`name_key`, `alias_key`, `title_key`):** chuẩn NFC, chữ thường, đưa kiểu bỏ dấu cũ về một kiểu (`hoá` thành `hóa`, `uỷ` thành `ủy`), đổi mọi ký tự không phải chữ hoặc số thành khoảng trắng, gộp khoảng trắng.

**Khóa (`identity_key`):** `CODE:<mã>` khi có mã định danh, không thì `NAME:<name_key>`.

| Khi nhập gói | Làm gì |
|---|---|
| Có `investorCode`, đã có `CODE:` đó | Dùng lại |
| Có `investorCode`, chưa có, nhưng có dòng `NAME:` cùng tên | Gắn mã vào dòng đó |
| Có `investorCode`, chưa có gì | Tạo mới |
| Không có mã, đúng một đơn vị cùng `name_key` | Dùng lại |
| Không có mã, chưa có đơn vị nào | Tạo mới theo tên |
| Không có mã, nhiều đơn vị cùng tên | Để `investor_id` trống, không đoán |

Gói đã có từ trước thì được gắn ở lần nhập gói kế tiếp, tối đa 500 gói mỗi lần.

**Dò trong bài:** chuẩn hóa tiêu đề, tóm tắt và nội dung như trên, chỉ khớp nguyên từ, **tên dài trước**. Khớp xong thì bỏ đoạn đó ra khỏi bài rồi mới dò tên ngắn hơn. Mã gói dò bằng `IB` hoặc `PL` kèm 10 số, bỏ đuôi phiên bản nếu có.

### Đã thử trên 60 gói thật trong `data/raw`

| Trường hợp | Kết quả |
|---|---|
| 60 gói | 45 chủ đầu tư, Viettel ở hai tỉnh thành một đơn vị |
| "Bệnh viện Bệnh nhiệt đới Hải Dương mời thầu" | Ra đúng bệnh viện Hải Dương, không ra Bệnh viện Bệnh nhiệt đới |
| "... Thanh Hóa ..." với tên trong dữ liệu ghi "THANH HOÁ" | Khớp |
| "Uỷ ban nhân dân xã Phụ Dực" với "Ủy ban ..." | Khớp |
| "Viettel trúng thầu", "Điện lực Thanh Hóa chậm thanh toán" | **Không khớp.** Phải có tên gọi khác ở 5.2 |

Hai dòng cuối cho thấy danh sách tên gọi khác quyết định nối được nhiều hay ít. Chưa đo trên bài báo thật.

## 10. Chia việc

### Hiếu: Spring Boot

| Bước | Làm gì | Cần có trước |
|---|---|---|
| H1 | Bảng chủ đầu tư, chuẩn hóa tên, gắn khi nhập gói. Nằm trong module `forecast` | D1, D3 |
| H2 | `POST /investor-aliases` | H1 |
| H3 | Module mới `news`: bảng bài, `POST /article-imports`, bỏ trùng, dò và nối | H1 |
| H4 | `articleLabels` trong `AiClient`, job gắn nhãn, chạy lại | H3, bản `mock` của T1 |
| H5 | `GET /bids/{bidId}/articles`, `GET /article-coverage` | H3 |

- `news` gọi service của `forecast`, không có chiều ngược lại, để không bị vòng.
- Thêm `vn.antova.news..` vào luật `moduleChiCoLopQuyDinh` trong `ArchitectureTest`, để luật áp dụng cho cả module mới. Đây là siết thêm, không phải nới.
- Thêm hai đường nhập vào `ImportSecurityConfig`. Quên bước này thì đường mới đòi token người dùng thay vì khóa máy.

### Thịnh: data-pipeline và ai-service

| Bước | Làm gì | Cần có trước |
|---|---|---|
| T1 | `/v1/article-labels`, bản `mock` gộp trước, rồi bản `api` với hai nhãn mới | Chốt hợp đồng |
| T2 | Client vnSocial: `province=all`, phân trang, sắc thái, bỏ tên người đăng | Không |
| T3 | Gửi bài theo 5.3, thay cho ghi file và `link_tenders` | H3 |
| T4 | Danh sách tên gọi khác, gửi theo 5.2 | H2 |
| T5 | Tìm `investorCode` trong nguồn, có thì gửi | Không |

**Giới hạn 300 giây của Vercel:** riêng chủ đề thử đã cần 36 trang cho 7 ngày báo chí. Nên lấy 2 ngày gần nhất mỗi lượt, backend tự bỏ bài đã có. Nếu vẫn quá giờ thì tách thành một lịch riêng, chạy sau lịch lấy gói thầu.

### Giai đoạn

| Giai đoạn | Gồm |
|---|---|
| 1 | H1 tới H5, T1 tới T4. Chỉ `PRESS`, chỉ màn Radar |
| 2 | `EARLY_ALERT`, `KNOWLEDGE`, `GET /articles`, rồi `SOCIAL`. File gốc yêu cầu nhiều bài cùng nói một việc mới hiện tin mạng xã hội, luật này chưa có trong hợp đồng |

Ai cần đổi hợp đồng thì báo người kia trước, và sửa cả hai bên trong cùng một lần gộp.

## 11. Xong khi

| Trường hợp | Kết quả | Ai |
|---|---|---|
| Hai gói Viettel ở hai tỉnh | Một chủ đầu tư | Hiếu |
| Gói không có mã, sau đó nhập lại có mã | Vẫn một chủ đầu tư, có thêm mã | Hiếu |
| Gửi cùng một lô bài hai lần | Lần hai `created` 0, không gọi AI lại cho bài đã xong | Hiếu |
| Hai báo đăng cùng tiêu đề trong 7 ngày | Lưu một bài | Hiếu |
| Mã gói chỉ có trong `content` | Nối được, và `content` không nằm trong database hay log | Hiếu |
| Mở tin của gói thuộc công ty khác | 404 | Hiếu |
| Tắt ai-service rồi nhập bài | Bài vẫn lưu, `FAILED`, lượt sau gắn nhãn tiếp | Hiếu |
| Hai video YouTube khác nhau | Hai đường dẫn khác nhau | Thịnh |
| Bài mạng xã hội có tên người đăng | Tên không xuất hiện trong dữ liệu gửi đi | Thịnh |
| Câu trích không có trong bài | `label` và `quote` là `null` | Thịnh |
| Test hợp đồng hai bên | Cùng một bộ tên trường ở `schemas.py`, `mock.py` và `AiClient` | Cả hai |

## 12. Cần chốt

| # | Câu hỏi | Ai | Đề xuất |
|---|---|---|---|
| 1 | Bài lưu ở bảng nghiệp vụ thay vì schema `ai`? | Cả hai | Có, lý do ở mục 2 |
| 2 | Gửi `content` để dò rồi bỏ? | Cả hai | Có. Chỉ lưu tiêu đề, tóm tắt, đường dẫn, như nguồn RSS đang làm |
| 3 | Tự chạy lại nhãn lỗi ở lượt hôm sau, tối đa 3 lần? | Hiếu | Có |
| 4 | Thêm module `news` hay để trong `riskradar`? | Hiếu | Module riêng, vì bốn màn cùng dùng |
| 5 | Ai soạn danh sách tên gọi khác? | Cả nhóm | Thịnh soạn cho các chủ đầu tư dùng trong demo |

**Chưa biết, phải xem dữ liệu thật:**

- muasamcong có mã định danh đơn vị mà Apify lấy được không. Không có thì hai đơn vị trùng tên vẫn bị gộp làm một.
- vnSocial ghi sắc thái bằng giá trị gì. Repo chưa có mẫu thật, chỉ biết tên trường là `senti`.
- Job chạy nền trên Vercel có chạy hết sau khi đã trả lời request không.
