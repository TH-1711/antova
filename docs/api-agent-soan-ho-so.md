# API cho đội agent soạn hồ sơ

Bản đề xuất ngày 30/12/2026. Phần FastAPI ở mục 5 đã có mã, phần còn lại chưa. Căn cứ: mã ở commit `97f2df5`, tài liệu kỹ thuật v7 mục 4.2, 5.4, 5.5, 5.6, 9.4.

## 1. Tóm tắt

Thêm **8 endpoint** cho frontend, **1 endpoint** nội bộ ở FastAPI, **5 bảng**. Phần còn lại dùng lại API đang có.

| Bạn cần | Giải pháp | API |
|---|---|---|
| AI và người dùng tương tác | AI thiếu dữ liệu thì hỏi. Người duyệt, trả lại kèm ghi chú, hoặc sửa thẳng | `info-requests`, `agent-tasks` |
| Ca trượt có lý do | Ca trượt gắn với gói đã trượt, có loại lý do và căn cứ. Cảnh báo hiện luôn lý do | Mở rộng `loss-cases`, `risk-scans` |
| Vòng lặp | Soạn, kiểm, soi, sửa. Tối đa 2 vòng sửa rồi chuyển người | Chạy trong `agent-runs`, không có endpoint riêng |
| Agent soạn nháp | 4 agent, mỗi agent giữ một mục hồ sơ và một loại dữ liệu | `agent-runs`, `agent-tasks` |
| Agent cá nhân hóa | Mỗi agent nhớ các dặn dò của công ty, người dùng xem, sửa, xóa được | `agent-profiles` |

Bốn nguyên tắc:

1. **AI soạn, code điều phối, người quyết.** Vòng lặp nằm ở Spring Boot. FastAPI không giữ trạng thái, mỗi request ứng với một bước, không chạy cả vòng lặp.
2. **Agent không nói chuyện trực tiếp với nhau.** Chúng dùng chung dữ liệu gói thầu và kho năng lực. Cách này dễ dò lỗi và ít tốn token.
3. **Duyệt gắn với phiên bản.** Có bản mới thì lượt duyệt cũ không còn hiệu lực.
4. **Giá dự thầu không vào mô hình.** Không trường nào gửi giá, agent không được hỏi giá. Ghi chú và câu trả lời là chữ tự do, code chưa chặn chắc được, nên giao diện phải nhắc người dùng đừng nhập giá.

## 2. Bốn agent

Mỗi agent ứng với một `kind` của bản nháp. Repo đã có ba, chỉ thêm `PERSONNEL`.

| Agent | `kind` | Nhận nhóm yêu cầu | Giữ loại năng lực | Ca trượt liên quan |
|---|---|---|---|---|
| Pháp chế | `COVER_LETTER` | `hop_le`, `bao_dam_du_thau`, `giay_to` | `DOCUMENT` | `LEGAL_DOCUMENT`, `BID_SECURITY` |
| Tài chính | `CAPABILITY` | `tai_chinh`, `kinh_nghiem` | `FINANCE`, `CONTRACT` | `FINANCE`, `EXPERIENCE` |
| Kỹ thuật | `TECHNICAL` | `ky_thuat`, `tien_do`, `bao_hanh` | `PRODUCT` | `TECHNICAL` |
| Nhân sự | `PERSONNEL` | `nhan_su` | `PERSONNEL` | `PERSONNEL` |

- Mỗi nhóm yêu cầu và mỗi loại năng lực chỉ thuộc một agent. Vì vậy hai agent không hỏi trùng, và mỗi lượt gọi chỉ gửi phần cần thiết.
- Ca trượt loại `OTHER`, hoặc ca cũ chưa có loại, thì gửi cho cả bốn. Loại `PRICE` không gửi cho agent nào.
- Bảng phân vai này nằm trong code, không phải cấu hình.
- **Phụ thuộc:** FastAPI đã trả `group` cho từng yêu cầu của HSMT dài, nhưng bảng `requirement` chưa có cột này. Phải có cột này trước khi bật vòng lặp: bước kiểm coi yêu cầu được giao mà không nhắc tới là lỗi phải sửa, nên gửi mọi yêu cầu cho cả bốn agent thì agent nào cũng hết 2 vòng sửa vô ích.

## 3. Vòng lặp

```mermaid
flowchart TD
    A[Tạo lượt, code đề xuất đội agent] --> B{Người duyệt đội agent}
    B -- duyệt --> C[Agent soạn]
    C --> D{Thiếu dữ liệu?}
    D -- có, chưa hỏi lần nào --> E[Hỏi người dùng]
    E -- trả lời hoặc báo không có --> C
    D -- không --> F[Code kiểm, rồi mô hình soi]
    F --> G{Còn lỗi phải sửa?}
    G -- còn, chưa đủ 2 vòng sửa --> C
    G -- hết lỗi, hoặc đủ 2 vòng --> H{Người duyệt bản nháp}
    H -- trả lại kèm ghi chú --> C
    H -- duyệt --> I[Xong mục này]
```

Bốn agent chạy song song. Một agent chờ người thì ba agent kia vẫn chạy.

**Quy tắc dừng**

- Mỗi lần soạn có tối đa 2 vòng sửa. Hết vòng mà còn lỗi thì vẫn đưa người duyệt, kèm danh sách lỗi còn lại.
- Người trả lại thì bắt đầu một lần soạn mới, đếm lại từ 0. AI không tự mở lần soạn mới.
- Mỗi lần soạn chỉ hỏi người dùng một lượt, gộp mọi thứ còn thiếu. Vẫn thiếu thì ghi `[Cần bổ sung: ...]`, không tự điền.
- Chỉ lỗi `BLOCKER` mới gây sửa lại. `SUGGESTION` chỉ hiện cho người xem.
- Code kiểm trước, đạt rồi mới gọi mô hình soi. Bản sai căn cứ quay lại sửa luôn, đỡ một lượt gọi.

**Số lượt gọi mô hình** cho một lần soạn của một agent: ít nhất 2 (soạn, soi), nhiều nhất 7 (4 lượt soạn, 3 lượt soi). Cả đội từ 8 tới 28 lượt. Đo thử một lần với 19 yêu cầu tài chính và kinh nghiệm: mỗi lượt soạn khoảng 5.000 tới 9.000 token vào và 1.000 tới 3.000 token ra, mỗi lượt soi khoảng 6.000 tới 8.000 vào và 700 tới 1.400 ra, mỗi lượt 7 tới 23 giây. Đo qua lệnh `claude`, chưa đo với mô hình VNPT.

### Trạng thái

| Lượt chạy (`agent-run`) | Nghĩa |
|---|---|
| `PROPOSED` | Chờ người duyệt đội agent |
| `ACTIVE` | Đang chạy, hoặc đang chờ người ở một mục nào đó |
| `DONE` | Mọi mục được bật đều đã duyệt |
| `CANCELLED` | Người dùng dừng. Kết quả tới muộn bị bỏ qua |

| Việc của một agent (`agent-task`) | Nghĩa | Ai làm tiếp |
|---|---|---|
| `PLANNED` / `SKIPPED` | Chưa chạy / người dùng tắt agent này | |
| `WRITING` / `REVIEWING` | Đang soạn / đang kiểm và soi | AI |
| `WAITING_INFO` | Đang chờ câu trả lời | Người |
| `WAITING_APPROVAL` | Có bản nháp chờ duyệt | Người |
| `APPROVED` | Đã duyệt | |
| `FAILED` | Lỗi mô hình hoặc quá giờ, chạy lại được | Người |

## 4. API cho frontend

Theo quy ước đang có: cần token, `company_id` lấy từ token, thành công bọc trong `{"data": ...}`, bản ghi của công ty khác trả 404.

| # | Endpoint | Việc | Mã |
|---|---|---|---|
| 1 | `POST /api/v1/bids/{bidId}/agent-runs` | Tạo lượt, trả kế hoạch do code đề xuất. Chưa gọi AI | 201, đang có lượt chưa xong thì 200 kèm lượt đó |
| 2 | `GET /api/v1/bids/{bidId}/agent-runs` | Các lượt của gói, mới nhất ở trên, tối đa 20 | 200 |
| 3 | `GET /api/v1/agent-runs/{id}` | Toàn cảnh một lượt. Màn hình chỉ cần hỏi lại endpoint này | 200 |
| 4 | `PATCH /api/v1/agent-runs/{id}` | Duyệt đội agent, hoặc dừng | 202 khi duyệt, 200 khi dừng |
| 5 | `PATCH /api/v1/agent-tasks/{id}` | Duyệt, trả lại, hoặc chạy lại một mục | 200, có AI chạy tiếp thì 202 |
| 6 | `PATCH /api/v1/info-requests/{id}` | Trả lời câu hỏi của agent | 200, đủ câu trả lời thì 202 |
| 7 | `GET /api/v1/agent-profiles` | Vai và các dặn dò của bốn agent | 200 |
| 8 | `PUT /api/v1/agent-profiles/{kind}` | Thay toàn bộ dặn dò của một agent | 200 |

### 4.1 Tạo và duyệt đội agent

`POST /api/v1/bids/{bidId}/agent-runs` không cần nội dung. Trả về:

```json
{
  "data": {
    "id": "6f1c...",
    "bidId": "a27e...",
    "status": "PROPOSED",
    "busy": false,
    "createdAt": "2026-12-30T08:00:00Z",
    "tasks": [
      {
        "id": "b810...",
        "kind": "CAPABILITY",
        "agentName": "Tài chính",
        "status": "PLANNED",
        "requirementCount": 12,
        "round": 0,
        "failureReason": null,
        "draft": null,
        "issues": [],
        "infoRequests": []
      }
    ]
  }
}
```

- `busy` là `true` khi có mục đang `WRITING` hoặc `REVIEWING`. Frontend hỏi lại cho tới khi `busy` là `false`.
- `requirementCount` là số yêu cầu giao cho agent. Bằng 0 thì đề xuất tắt.

Duyệt bằng `PATCH /api/v1/agent-runs/{id}`:

```json
{ "status": "ACTIVE", "kinds": ["COVER_LETTER", "CAPABILITY", "TECHNICAL"] }
```

Mục không có trong `kinds` thành `SKIPPED`. Dừng thì gửi `{ "status": "CANCELLED" }`.

### 4.2 Theo dõi một lượt

`GET /api/v1/agent-runs/{id}` trả cùng dạng trên. Khi một mục đã có bản nháp:

```json
{
  "id": "b810...",
  "kind": "CAPABILITY",
  "agentName": "Tài chính",
  "status": "WAITING_APPROVAL",
  "requirementCount": 12,
  "round": 2,
  "failureReason": null,
  "draft": {
    "id": "d93a...",
    "version": 3,
    "author": "AI",
    "content": "...",
    "citations": [{ "page": 51, "quote": "Có quy mô (giá trị) tối thiểu: 900.000.000 VND" }]
  },
  "issues": [
    {
      "source": "REVIEWER",
      "level": "BLOCKER",
      "text": "Hợp đồng nêu trong bản nháp chưa ghi giá trị, chưa thấy đạt mức 900 triệu.",
      "page": 51,
      "lossCase": { "title": "[Mẫu] Hợp đồng tương tự không đủ giá trị", "reason": "Hợp đồng kê khai thấp hơn mức tối thiểu trong HSMT." }
    }
  ],
  "infoRequests": []
}
```

- `draft` và `issues` là của phiên bản mới nhất. Bản cũ xem ở `GET /bids/{bidId}/drafts`.
- `source` là `CODE` hoặc `REVIEWER`. `page` và `lossCase` có thể là `null`.

### 4.3 Người duyệt trả lời agent

`PATCH /api/v1/agent-tasks/{id}`:

```json
{
  "decision": "REVISE",
  "draftId": "d93a...",
  "note": "Nêu hợp đồng với Sở Y tế trước, viết ngắn hơn.",
  "remember": true
}
```

| `decision` | Dùng khi | Trường kèm theo |
|---|---|---|
| `APPROVE` | Đồng ý bản này | `draftId`. Thêm `content` nếu người dùng đã tự sửa: lưu thành phiên bản mới, `author` là `USER`, rồi duyệt bản đó |
| `REVISE` | Muốn AI viết lại | `draftId`, `note` bắt buộc. `remember` là `true` thì lưu `note` vào dặn dò của agent |
| `RETRY` | Mục đang `FAILED`, hoặc một bước chạy quá 5 phút | Không |

`draftId` phải là phiên bản mới nhất. Không khớp thì trả 409, để không duyệt nhầm bản chưa đọc.

### 4.4 Agent hỏi người dùng

Câu hỏi nằm trong `infoRequests` của mục:

```json
{
  "id": "17fd...",
  "status": "OPEN",
  "capabilityKind": "CONTRACT",
  "question": "Cần một hợp đồng phần mềm đã hoàn thành từ 01/01/2022, giá trị từ 900 triệu đồng.",
  "page": 51
}
```

Trả lời bằng `PATCH /api/v1/info-requests/{id}`:

```json
{
  "status": "ANSWERED",
  "capability": {
    "name": "Hợp đồng bản quyền phần mềm số 12/2024",
    "detail": "Đã nghiệm thu 06/2024",
    "amount": 1200000000,
    "expiresOn": null
  }
}
```

- `capability` cùng dạng với `CapabilityRequest` đang có, và được lưu vào **kho năng lực**. Lần sau agent tự thấy, không hỏi lại.
- Không có thì gửi `{ "status": "UNAVAILABLE" }`. Agent soạn tiếp và ghi rõ chỗ thiếu.
- Trả lời hết các câu của một mục thì agent tự chạy tiếp.

### 4.5 Cá nhân hóa agent

`GET /api/v1/agent-profiles`:

```json
{
  "data": [
    {
      "kind": "CAPABILITY",
      "agentName": "Tài chính",
      "duty": "Đối chiếu tài chính, hợp đồng của công ty với yêu cầu của HSMT",
      "preferences": ["Nêu hợp đồng với cơ quan nhà nước trước", "Viết ngắn, tránh tính từ"]
    }
  ]
}
```

Sửa, thêm, xóa đều qua `PUT /api/v1/agent-profiles/{kind}` với cả danh sách: `{ "preferences": ["..."] }`. Tối đa 10 dặn dò, mỗi dặn dò 300 ký tự.

- Lưu theo **công ty và agent**, không theo từng người, vì cả đội cùng làm một bộ hồ sơ.
- Chỉ lưu khi người dùng chọn `remember` hoặc tự nhập. AI không tự rút ra thói quen.
- Dặn dò chỉ đổi cách viết và thứ tự ưu tiên. Code vẫn kiểm căn cứ sau đó, nên dặn dò không bỏ được bước kiểm.
- `note` dài quá 300 ký tự hoặc đã đủ 10 dặn dò mà gửi `remember` thì trả 409, không tự cắt.

### 4.6 Ca trượt có lý do

> Đã thay bằng [rút kinh nghiệm từ ca trượt](rut-kinh-nghiem-ca-truot/solution.md): `reasonCode` được tách thành nhóm yêu cầu (rớt ở đâu) và `cause` (vì sao).

`POST /api/v1/loss-cases` thêm ba trường, đều tùy chọn để không hỏng màn hiện tại:

```json
{
  "title": "Trượt gói bản quyền phần mềm 2026",
  "category": "Phần mềm",
  "reason": "Hợp đồng tương tự chỉ đạt 700 triệu, HSMT yêu cầu 900 triệu.",
  "lesson": "Đối chiếu giá trị từng hợp đồng trước khi nộp.",
  "bidId": "a27e...",
  "reasonCode": "EXPERIENCE",
  "source": { "document": "Thông báo kết quả lựa chọn nhà thầu", "page": 2, "quote": "..." }
}
```

- `reasonCode`: `LEGAL_DOCUMENT`, `BID_SECURITY`, `FINANCE`, `EXPERIENCE`, `PERSONNEL`, `TECHNICAL`, `PRICE`, `OTHER`. Không gửi thì là `OTHER`.
- Có `bidId` thì gói phải ở trạng thái `LOST`. Một gói có thể có nhiều lý do, mỗi lý do một ca.
- `GET /api/v1/loss-cases?bidId=...` cho biết gói đã trượt có lý do chưa. Chưa có thì màn hình nhắc nhập, **không chặn** việc chuyển gói sang `LOST`, vì thông báo kết quả có thể tới sau.
- Ca không có `source` vẫn dùng được, nhưng mô hình soi chỉ được nêu `SUGGESTION` từ ca đó, không được nêu `BLOCKER`.
- `GET /risk-scans/{id}` thêm `lossCaseReason` vào mỗi cảnh báo. Hiện cảnh báo chỉ có tên ca, người dùng không thấy lý do trượt.

Vòng học khép lại ở đây: gói trượt, người nhập lý do, ca đó được dùng để soi hồ sơ của gói sau.

### 4.7 Mã lỗi

| Mã | `code` | Khi nào |
|---|---|---|
| 400 | theo từng ô | Thiếu `note` khi trả lại, `kinds` rỗng, `reasonCode` lạ |
| 409 | `bid_not_preparing` | Gói chưa ở trạng thái `PREPARING` |
| 409 | `no_requirements` | Chưa trích yêu cầu. Mã này đang có |
| 409 | `requirements_unconfirmed` | Còn yêu cầu gây loại chưa có người xác nhận |
| 409 | `draft_outdated` | `draftId` không phải bản mới nhất |
| 409 | `invalid_state` | Duyệt mục đang chạy, trả lời câu hỏi đã đóng, sửa lượt đã dừng |
| 409 | `draft_in_agent_run` | Dùng `PATCH /drafts/{id}` cho bản thuộc một lượt agent |
| 409 | `too_many_preferences` | Quá 10 dặn dò, hoặc `note` quá dài để ghi nhớ |
| 409 | `bid_not_lost` | Ghi lý do trượt cho gói chưa trượt |

## 5. API nội bộ của FastAPI

### 5.1 `POST /v1/drafts`, mở rộng

Thêm `brief` tùy chọn. Không có `brief` thì chạy đúng như hiện tại.

```json
{
  "kind": "CAPABILITY",
  "context": { "tender": {}, "requirements": [], "capabilities": [] },
  "brief": {
    "preferences": ["Nêu hợp đồng với cơ quan nhà nước trước"],
    "canAsk": true,
    "previous": {
      "content": "...",
      "issues": [{ "level": "BLOCKER", "text": "..." }],
      "note": "Viết ngắn hơn."
    }
  }
}
```

Trả về, có thêm `missing`:

```json
{
  "mode": "API",
  "content": "...",
  "citations": [{ "page": 51, "quote": "..." }],
  "missing": [{ "capabilityKind": "CONTRACT", "question": "...", "page": 51 }]
}
```

- `canAsk` là `false` thì `missing` luôn rỗng. Backend dùng cờ này để giữ quy tắc hỏi một lượt.
- `context` đã được backend lọc theo vai ở mục 2.
- Có `brief` thì mô hình chỉ trả số thứ tự của yêu cầu đã dùng, code điền `page` và `quote` từ yêu cầu gốc. Mô hình không có chỗ để bịa câu trích, và tốn ít token hơn. Không có `brief` thì giữ cách cũ: mô hình chép câu trích, sai một câu là lỗi.
- `citations` có thể rỗng khi có `brief`. Bước soi sẽ nêu các yêu cầu bị bỏ quên.
- Code bỏ câu hỏi ngoài loại năng lực của agent (mục 2) và câu hỏi về giá dự thầu, giữ tối đa 10 câu. `page` là `null` khi mô hình ghi trang không có thật.
- Không có `brief` thì kết quả không có trường `missing`, để hợp đồng cũ giữ nguyên.

### 5.2 `POST /v1/draft-reviews`, mới

```json
{
  "kind": "CAPABILITY",
  "context": { "tender": {}, "requirements": [], "capabilities": [] },
  "draft": { "content": "...", "citations": [] },
  "lossCases": [{ "id": "...", "title": "...", "category": "...", "reason": "...", "lesson": "...", "hasSource": true }]
}
```

```json
{
  "mode": "API",
  "issues": [
    { "source": "CODE", "level": "BLOCKER", "text": "Câu trích ở trang 51 không có trong yêu cầu.", "page": 51, "lossCaseId": null }
  ]
}
```

Chạy theo thứ tự:

1. **Code kiểm:** câu trích có trong yêu cầu, yêu cầu nào được giao mà bản nháp không dẫn tới. Yêu cầu còn thiếu dữ liệu vẫn phải được dẫn. Có `BLOCKER` thì trả về luôn, không gọi mô hình.
2. **Mô hình soi:** nêu điểm yếu, so với ca trượt. Dự kiến dùng V Pro. Mô hình này không được sửa bản nháp. Khẳng định điều về công ty mà kho năng lực không có là `BLOCKER`.
3. **Code lọc:** bỏ ý dẫn trang hoặc ca trượt không có thật, hạ `BLOCKER` xuống `SUGGESTION` nếu ca không có `source`.

`mode` là `API` cả khi chỉ có code kiểm, chưa gọi mô hình. Ở chế độ `MOCK`, bản đầu luôn có một `BLOCKER` và bản sửa thì hết, để thử được cả vòng lặp.

Chỗ `[Cần bổ sung: ...]` là `SUGGESTION`, vì sửa lại cũng không có thêm dữ liệu.

Đây **không phải bộ chấm**. Kết luận Đạt, Không đạt, Chưa rõ vẫn là việc của bộ chấm bằng code. Khi có bộ chấm, thêm kết quả của nó vào `issues` với `source` là `CODE`.

### 5.3 Một vòng soạn

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant B as Spring Boot
    participant J as Job
    participant F as FastAPI
    U->>B: PATCH /agent-runs/{id} ACTIVE
    B-->>U: 202
    B->>J: sự kiện sau khi commit, mỗi agent một sự kiện
    J->>F: POST /v1/drafts
    F-->>J: bản nháp, missing rỗng
    J->>B: lưu phiên bản 1, phát sự kiện soi
    J->>F: POST /v1/draft-reviews
    F-->>J: có BLOCKER
    J->>B: lưu lỗi, phát sự kiện sửa
    J->>F: POST /v1/drafts kèm previous
    F-->>J: bản nháp mới
    J->>F: POST /v1/draft-reviews
    F-->>J: hết BLOCKER
    J->>B: chuyển WAITING_APPROVAL
    U->>B: GET /agent-runs/{id}
    B-->>U: bản nháp, căn cứ, lỗi còn lại
```

Mỗi bước là một job riêng và lưu ngay kết quả. Bước lỗi thì chỉ chạy lại bước đó, và mỗi request vẫn nằm trong mức chờ 60 giây.

## 6. Dữ liệu và chỗ đặt mã

| Bảng | Cột chính |
|---|---|
| `agent_run` (mới) | `company_id`, `bid_id`, `status`, `open`, `created_at`. Unique `(bid_id, open)`, cùng cách với cột `running` đang dùng |
| `agent_task` (mới) | `agent_run_id`, `kind`, `status`, `round`, `asked`, `step_started_at`, `failure_reason` |
| `info_request` (mới) | `agent_task_id`, `capability_kind`, `question`, `page_number`, `status`, `answered_by`, `answered_at` |
| `agent_preference` (mới) | `company_id`, `kind`, `text`, `created_by`, `created_at` |
| `draft_issue` (mới) | `draft_id`, `source`, `level`, `text`, `page_number`, tên và lý do ca trượt tại lúc soi |
| `draft` | Thêm `agent_task_id`, `version`, `author` |
| `loss_case` | Thêm `bid_id`, `reason_code`, `source_document`, `source_page`, `source_quote` |
| `risk_warning` | Thêm `loss_case_reason` |

Mọi bảng mới có `company_id` để lọc ngay trong repo, kể cả khi bảng trên không ghi lại.

**Module mới `vn.antova.agents`** giữ lượt chạy, câu hỏi và dặn dò. Không đặt trong `aihub`, vì vòng soi cần ca trượt của `riskradar`, mà `riskradar` đã gọi `aihub`. Đặt chung sẽ thành vòng tròn và ArchUnit chặn. Khi thêm module, ghi tên nó vào danh sách ở luật `moduleChiCoLopQuyDinh` để luật áp cho cả module mới.

Hai điểm khác mẫu đang có:

- `agent_run` không kế thừa `BidRun`. `BidRun` coi quá 5 phút là đã chết, còn lượt này có thể chờ người nhiều giờ. Mốc 5 phút tính theo `step_started_at` của từng mục.
- Bản nháp của agent được ghi khi đã soạn xong, không qua `PENDING`. Nhờ vậy bốn agent chạy song song mà không vướng unique `(bid_id, running)` của bảng `draft`.

## 7. Cố ý không làm

| Bỏ | Dùng gì thay |
|---|---|
| Chat tự do với agent | Ghi chú khi trả lại. Hỏi đáp về HSMT đã có TovaBot |
| Streaming, WebSocket | Hỏi lại `GET /agent-runs/{id}` như các màn khác |
| Agent tự gọi nhau, tự chọn công cụ | Code điều phối theo bảng ở mục 2 |
| Giao câu hỏi cho từng người, email, Zalo | Ai trong công ty cũng trả lời được. Tài khoản hiện chưa có phòng ban |
| AI tự trích lý do từ thông báo kết quả | Người nhập. Thêm sau bằng `POST /v1/loss-reasons`, kết quả vẫn phải có người xác nhận |
| AI tự học thói quen | Người dùng chọn điều cần nhớ |

## 8. Thứ tự làm

| Bước | Việc | Người, đề xuất | Dùng thử được gì |
|---|---|---|---|
| 1 | Ca trượt có lý do, cảnh báo hiện lý do | Hiếu, Minh | Ghi lý do cho gói đã trượt |
| 2 | Đã xong: `/v1/drafts` có `brief`, `/v1/draft-reviews`, cả hai có chế độ `mock` | Thịnh | Gọi thử bằng `curl` |
| 3 | `agent-runs`, `agent-tasks`, vòng lặp | Hiếu | Bốn agent soạn, soi, sửa, người duyệt |
| 4 | `info-requests` | Hiếu | Agent hỏi, người trả lời, agent chạy tiếp |
| 5 | `agent-profiles`, `remember` | Hiếu | Dặn một lần, gói sau tự áp dụng |

Bước 1 và 2 không chờ nhau. Minh dựng giao diện được ngay từ JSON ở mục 4. Thiếu thời gian thì cắt từ bước 5 ngược lên, bước 1 tới 3 đã đủ một vòng demo.

## 9. Cần chốt

| # | Câu hỏi | Ai | Đang tạm lấy |
|---|---|---|---|
| 1 | Agent soạn có vào vòng 2 không? Tài liệu v7 mục 10 xếp để sau, `backlog.md` xếp phase 3 | Cả nhóm | Có, sau khi đường chính chạy được |
| 2 | Tối đa mấy vòng sửa? Các tài liệu ghi 2 và 3 | Cả nhóm | 2 |
| 3 | Dặn dò theo công ty hay theo từng người? | Thịnh | Công ty |
| 4 | Tám loại `reasonCode` và cách ghép với agent ở mục 2 | Người có chuyên môn đấu thầu | Như trên, chưa ai duyệt |
| 5 | Bắt buộc xác nhận hết yêu cầu gây loại trước khi chạy? HSMT mẫu có vài chục yêu cầu loại này | Cả nhóm | Bắt buộc |
| 6 | Tên nhân sự có được gửi cho mô hình không? v7 mục 6.3 đòi thay mã giả, mã hiện chỉ che số điện thoại, email, căn cước | Cả nhóm | Chưa có mã giả thì chỉ chạy agent Nhân sự với dữ liệu mẫu |
