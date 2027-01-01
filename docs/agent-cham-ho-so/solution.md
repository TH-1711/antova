# Agent chấm hồ sơ

Giải pháp để Hiếu (Spring Boot) và Thịnh (ai-service) làm song song. Trạng thái: **đề xuất, chờ hai người chốt**. Căn cứ: mã trên `main` ngày 01/01/2027.

## Đọc trước nếu bạn làm ai-service (T1 tới T3)

**Hiện trạng ngày 01/01/2027:**

- Spring Boot H1 tới H4 đã viết xong và qua test với `AiClient` giả. Chưa chạy cùng ai-service thật.
- `POST /v1/score-turns` **chưa có** trong ai-service. Đó là việc của bạn.
- Giao diện (mục 9) và S4, S5 (mục 16) chưa làm.

**Làm theo:** [AGENTS.md](../../AGENTS.md), rồi mục 4, 6, 8 và 13 của tài liệu này. T1 (bản `mock`) gộp trước.

**So với bản đề xuất đầu, hợp đồng đã đổi:**

1. Response có thêm `asked`: `{"requirementId", "field"}` hoặc `null`.
2. `proposal.value` phải lấy theo chữ người dùng gõ, không lấy số của mô hình.
3. Lỗi trả 502, 503 hoặc 504 kèm `detail`.

**Những chỗ dễ sai, theo mã Spring Boot đang gửi và nhận:**

- `id` thật là chuỗi UUID, không phải `yc-1`. Trả `asked.requirementId` đúng chuỗi đã nhận.
- `proposal.unit` là `VND`, `hợp đồng` hoặc `người`, viết có dấu. Khác với `hop_dong`, `nguoi` trong `score.requirements`. Sai chữ thì Spring Boot bỏ gợi ý.
- `mode` phải là `MOCK` hoặc `API`. Thiếu `mode` thì lượt thành `FAILED`.
- `proposal.value` là số JSON nguyên, ví dụ `6200000000`.
- `score.requirements` có thể có `metric`, `op`, `value` là `null`. `score.facts` chỉ gồm chỉ số đã xác nhận.
- `message` có thể là `""`. `history` chỉ gồm `message` và `reply`, cũ trước mới sau.
- `detail` dài quá 300 ký tự thì người dùng chỉ thấy lời báo lỗi chung.

Mẫu JSON Spring Boot đọc được nằm ở test `luotChamGuiDungTenTruongVaDocGoiY` trong `backend/src/test/java/vn/antova/AiClientTest.java`.

## 1. Tóm tắt

- Người dùng trao đổi được với agent ngay lúc chấm: hỏi vì sao chưa đạt, được hỏi lại số còn thiếu, bổ sung rồi chấm lại.
- **Spring Boot vẫn là lõi.** Nó giữ dữ liệu, phân quyền, lịch sử trao đổi, và là nơi duy nhất giao diện gọi tới.
- ai-service nhận dữ liệu, xử lý một lượt rồi trả kết quả. Nó không đọc và không ghi bảng nghiệp vụ.
- **Code kết luận đạt hay không đạt, AI không được đổi.** AI chỉ giải thích, hỏi và gợi ý.
- `/api/v1/score` và `/v1/score` của Hiếu giữ nguyên. Phần mới hỏng thì bảng hồ sơ vẫn chấm như cũ.
- Đội agent soạn hồ sơ cũng đọc kết quả chấm trước khi viết: xem mục 16.

## 2. Vấn đề hiện tại

1. Spring Boot gọi ai-service trích yêu cầu từ HSMT, lưu vào database. Người dùng xác nhận từng yêu cầu.
2. ADMIN nhập chỉ số năng lực kèm file minh chứng, rồi xác nhận.
3. Mở trang hồ sơ thì giao diện gọi `/api/v1/score`. Spring Boot lấy yêu cầu và chỉ số đã xác nhận, gửi sang `/v1/score`, lưu và trả kết quả.

| Nhược điểm | Giải quyết ở |
|---|---|
| Người dùng chỉ xem kết quả, không hỏi lại hay bổ sung được ngay lúc chấm | Giai đoạn 1 |
| Thiếu chỉ số thì chỉ hiện "Chưa rõ", người dùng phải tự tìm chỗ nhập | Giai đoạn 1 |
| Yêu cầu bằng chữ luôn "Chưa rõ", vì code chỉ so được 5 chỉ số | Giai đoạn 2 |
| Giấy tờ đã tải lên nhưng chưa ai đọc nội dung | Giai đoạn 2 |

## 3. Ai giữ việc gì

| Việc | Spring Boot (Hiếu) | ai-service (Thịnh) |
|---|---|---|
| Đăng nhập, quyền, lọc theo công ty | Có | Không |
| Yêu cầu, chỉ số, lịch sử trao đổi | Lưu và gửi sang mỗi lượt | Nhận, không lưu |
| So số, kết luận đạt hay không | Không tự tính | Hàm `evaluate()` Hiếu đã viết |
| Chọn chỉ số nào cần hỏi | Không | Code chọn, không phải AI |
| Viết lời giải thích và câu hỏi | Không | AI |
| Lưu chỉ số mới | API kho năng lực sẵn có, người dùng xác nhận | Chỉ gợi ý |

## 4. Giai đoạn 1: trao đổi khi chấm

Mỗi tin nhắn là một **lượt chấm** (`score turn`). Vòng lặp là: agent chấm và hỏi, người dùng bổ sung, agent chấm lại.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as Giao diện
    participant SB as Spring Boot
    participant DB as Database
    participant AI as ai-service
    participant M as Mô hình AI

    U->>FE: "Vì sao chưa đạt?"
    FE->>SB: POST /api/v1/bids/{bidId}/score-turns
    SB->>DB: lưu lượt PENDING, đọc yêu cầu, chỉ số, 5 lượt trước
    SB-->>FE: 202
    Note over SB,AI: Job chạy sau khi transaction đã đóng
    SB->>AI: POST /v1/score-turns
    AI->>AI: evaluate() chấm, code chọn chỉ số còn thiếu
    AI->>M: kết quả chấm, câu hỏi của người dùng
    M-->>AI: lời giải thích, số người dùng vừa nêu
    AI->>AI: kiểm số đó có thật trong tin nhắn
    AI-->>SB: reply, proposal, asked
    SB->>DB: lưu lượt DONE
    FE->>SB: GET /api/v1/score-turns/{id}, tới khi xong
    FE-->>U: lời giải thích, thẻ "Bổ sung vào kho năng lực"
    opt Người dùng là ADMIN và bấm thẻ
        U->>FE: kiểm số, gắn file minh chứng, xác nhận
        FE->>SB: API /api/v1/capabilities/facts sẵn có
        U->>FE: quay lại trang hồ sơ
        FE->>SB: POST /api/v1/score, bảng tự chấm lại
    end
```

### Ví dụ

| Ai | Nội dung |
|---|---|
| Agent | Doanh thu bình quân chưa rõ. HSMT yêu cầu từ 5 tỷ, trang 50. Doanh thu bình quân của công ty là bao nhiêu? |
| Người dùng | Khoảng 6,2 tỷ |
| Agent | Con số này cao hơn mức yêu cầu. Gắn báo cáo tài chính và xác nhận thì hệ thống mới tính. **[Bổ sung vào kho năng lực]** |
| Người dùng | Gắn file, xác nhận, quay lại hồ sơ |
| Bảng hồ sơ | Doanh thu bình quân: **Đạt** |

## 5. Hợp đồng giữa giao diện và Spring Boot

| Endpoint | Việc | Trả về |
|---|---|---|
| `POST /api/v1/bids/{bidId}/score-turns` | Tạo lượt | 202, kèm `Location` |
| `GET /api/v1/bids/{bidId}/score-turns` | 20 lượt mới nhất | 200 |
| `GET /api/v1/score-turns/{id}` | Hỏi lại tới khi khác `PENDING` | 200 |

Body khi tạo: `{"message": "Khoảng 6,2 tỷ"}`. Để trống nghĩa là "chấm và cho biết còn thiếu gì".

- `message` được bỏ trống hoặc không gửi. Backend cắt khoảng trắng hai đầu, lưu thành `""`, rồi mới so trùng và đếm tối đa 1000 ký tự.
- `POST` trả 202 với `status: "PENDING"`. Khi đó `aiMode`, `failureReason`, `reply`, `proposal`, `asked` đều là `null`.
- Danh sách xếp mới nhất trước.

```json
{
  "data": {
    "id": "<uuid>",
    "bidId": "<uuid>",
    "message": "Khoảng 6,2 tỷ",
    "status": "DONE",
    "aiMode": "API",
    "failureReason": null,
    "reply": "Con số này cao hơn mức yêu cầu. Gắn báo cáo tài chính và xác nhận thì hệ thống mới tính.",
    "proposal": { "field": "finance.avg_revenue", "value": 6200000000, "unit": "VND" },
    "asked": { "requirementId": "<id yêu cầu>", "field": "finance.avg_revenue" },
    "createdAt": "2027-01-01T11:00:00Z"
  }
}
```

`proposal` là `null` khi người dùng không nêu số nào dùng được. Mỗi lượt tối đa một chỉ số.

`asked` là yêu cầu agent đang hỏi trong `reply`, để giao diện tô sáng đúng dòng. `asked` là `null` khi không còn chỉ số nào cần hỏi.

| Lỗi | HTTP | Khi nào |
|---|---|---|
| `validation_error` | 400 | Tin nhắn quá 1000 ký tự |
| Không tìm thấy | 404 | Gói không có, hoặc của công ty khác |
| `no_confirmed_requirement` (mới) | 409 | Chưa xác nhận yêu cầu nào |
| `ai_running` | 409 | Gói đang có lượt khác chạy dở. Gửi lại đúng tin đó thì trả lại lượt đang chạy |

AI lỗi thì lượt thành `FAILED` kèm `failureReason`, người dùng gửi lại. Không tự chạy lại.

## 6. Hợp đồng giữa Spring Boot và ai-service

`POST /v1/score-turns`. Phần `score` là nguyên `ScoreInput` đang gửi cho `/v1/score`, nên Hiếu dùng lại được `ScoreService.input()`.

**Gửi:**

```json
{
  "score": {
    "dossierId": "<id gói thầu>",
    "requirements": [
      { "id": "yc-1", "metric": "avg_revenue", "op": ">=", "value": 5000000000,
        "unit": "VND", "page": 50, "severity": "Gây loại" }
    ],
    "facts": []
  },
  "details": [
    { "id": "yc-1", "name": "Doanh thu bình quân năm",
      "condition": "Từ 5 tỷ đồng trở lên", "page": 50, "quote": "<câu trích từ HSMT>" }
  ],
  "history": [
    { "message": "", "reply": "Doanh thu bình quân của công ty là bao nhiêu?" }
  ],
  "message": "Khoảng 6,2 tỷ"
}
```

**Nhận:**

```json
{
  "mode": "API",
  "reply": "Con số này cao hơn mức yêu cầu. Gắn báo cáo tài chính và xác nhận thì hệ thống mới tính.",
  "proposal": { "field": "finance.avg_revenue", "value": 6200000000, "unit": "VND" },
  "asked": { "requirementId": "yc-1", "field": "finance.avg_revenue" }
}
```

| Trường | Quy tắc |
|---|---|
| `details` | Chỉ yêu cầu đã xác nhận, cùng `id` với `score.requirements` |
| `history` | Tối đa 5 lượt `DONE` gần nhất, cũ trước mới sau |
| `message` | Chuỗi rỗng khi người dùng không gõ gì, không gửi `null` |
| `reply` | 1 tới 4000 ký tự |
| `proposal.field`, `unit` | Chỉ nhận các cặp trong bảng dưới |
| `proposal.value` | Số nguyên từ 0, tối đa 18 chữ số, đã quy về đơn vị gốc theo chữ trong `message`, không lấy số của mô hình. "6,2 tỷ" là 6200000000 |
| `asked` | Do code chọn, không phải AI. `requirementId` là một `id` trong `score.requirements`, `field` nằm trong bảng dưới. Không hỏi gì thì `null` |
| Lỗi | ai-service trả 502, 503 hoặc 504 kèm `detail` là câu tiếng Việt. Lỗi, quá 60 giây, hoặc `reply` sai độ dài thì lượt thành `FAILED` |

| `field` | `unit` |
|---|---|
| `finance.avg_revenue`, `finance.net_worth`, `contract.similar_value` | `VND` |
| `contract.similar_count` | `hợp đồng` |
| `personnel.key_count` | `người` |

## 7. Việc của Hiếu: Spring Boot

Theo mẫu: luồng `Question` trong module `aihub`. Khác mẫu: không có `citation`, thêm ba cột gợi ý chỉ số và hai cột câu đang hỏi.

| Bước | Làm gì | File |
|---|---|---|
| H1 | Bảng, entity, repo, logic | `021-score-turn.sql`, `ScoreTurn`, `ScoreTurnRepo`, `ScoreTurnLogic` |
| H2 | Service và API cho giao diện | `ScoreTurnService`, `ScoreTurnController`, `ScoreTurnRequest`, `ScoreTurnResponse` |
| H3 | Gọi ai-service | `ScoreTurnRequested`, `ScoreTurnJob`, hàm `scoreTurn` trong `AiClient` |
| H4 | Test | `ScoreTurnTest` |

**Đã làm xong H1 tới H4.** Thêm ngoài bảng trên: `ScoreTurnProposal`, `ScoreTurnAsked`, `ScoreTurnTestSupport`.

```sql
--liquibase formatted sql

--changeset antova:021-score-turn
create table score_turn (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null,
    running boolean,
    message varchar(1000) not null,
    reply varchar(4000),
    proposed_field varchar(60),
    proposed_value numeric(18, 0),
    proposed_unit varchar(20),
    asked_requirement_id uuid,
    asked_field varchar(60),
    constraint score_turn_one_running unique (bid_id, running)
);
create index score_turn_by_company_bid on score_turn (company_id, bid_id, created_at);
```

- `ScoreTurn` kế thừa `BidRun`, `ScoreTurnLogic` kế thừa `BidRunLogic`. Chống chạy trùng và lọc theo công ty đã có sẵn ở đó.
- Service đọc đủ dữ liệu rồi phát sự kiện. Job gọi `AiClient` ngoài transaction, như `QuestionJob`.
- Logic kiểm lại `proposal` trước khi lưu: `field` và `unit` đúng bảng ở mục 6, giá trị là số nguyên không âm, tối đa 18 chữ số. Sai thì bỏ gợi ý, vẫn lưu `reply`.
- Logic kiểm `asked`: `requirementId` thuộc các yêu cầu đã gửi đi, `field` đúng bảng ở mục 6. Sai thì lưu `null`, vẫn lưu `reply`. Cột `asked_requirement_id` không có khóa ngoại, để trích lại HSMT không vướng lượt cũ.
- **Lượt chấm không ghi `dossier_score`.** Chỉ `/api/v1/score` ghi. Nếu cả hai cùng ghi, lượt chạy chậm có thể đè kết quả mới bằng kết quả cũ.
- Số 018 tới 020 đã dùng, 021 đang trống trên `main` ở máy Hiếu. Kiểm lại ngay trước khi gộp.

## 8. Việc của Thịnh: ai-service

Theo mẫu: `/v1/score` về cách chia file, `/v1/answers` về cách gọi mô hình và chế độ `mock`.

| Bước | Làm gì | File |
|---|---|---|
| T1 | Kiểu dữ liệu, router, bản `mock` | `model/score_turn.py`, `router/score_turn_router.py`, `service/score_turn_mock.py`, `main.py` |
| T2 | Chấm, chọn chỉ số thiếu, gọi mô hình, kiểm số | `service/score_turn.py` |
| T3 | Test hai chế độ và test hợp đồng | `tests/scoring/test_score_turn.py`, `tests/test_api.py` |

Một lượt chạy theo thứ tự cố định:

1. Gọi `score_request()` có sẵn để chấm. AI không tham gia.
2. Code chọn **một** yêu cầu cần hỏi: đang "Chưa rõ", có ngưỡng, và kho chưa có chỉ số đó còn hạn. Ưu tiên yêu cầu "Gây loại".
3. Gọi mô hình một lần, gửi kết quả chấm, yêu cầu cần hỏi, lịch sử và tin nhắn.
4. Kiểm `proposal`: `field` phải có trong `fields.yaml`, số phải có trong tin nhắn. Sai thì bỏ gợi ý.
5. Trả `reply`, `proposal` và `asked`. `asked` lấy từ yêu cầu chọn ở bước 2.

- Bước 4 dùng `number_in_quote()` trong `app/service/numbers.py`, lấy giá trị theo chữ người dùng gõ (`key` của số tìm được). Hàm này cũng khớp khi mô hình trả `6.2` cho "6,2 tỷ", nên không lấy số của mô hình. Loại số có đơn vị thời gian, để "3 năm" không thành doanh thu.
- Dùng mô hình qua `AnswererDep` như TovaBot, nên bật SmartBot thì lượt chấm cũng chạy bằng SmartBot.
- Ở `mock`, bước 1, 2 và 4 vẫn chạy thật, chỉ câu chữ là mẫu.
- Chưa dùng LangGraph, vì mỗi lượt chỉ gọi mô hình một lần và lịch sử do Spring Boot giữ.

## 9. Việc của giao diện (chưa phân người)

- Khung trao đổi trên trang hồ sơ, dùng lại `useRuns` và cách làm của `AskPanel`. Gói chưa vào dự thầu thì hướng dẫn thêm vào.
- Có `proposal` thì hiện thẻ "Bổ sung vào kho năng lực". Bấm vào mở form chỉ số ở `/company` đã điền sẵn. Truyền số bằng router state, không đặt lên URL.
- Nhân viên (STAFF) không vào được kho năng lực, nên thẻ ghi "Nhờ quản trị viên bổ sung chỉ số này".
- Chỉ số đã có thì sửa mục cũ, không tạo mục thứ hai, vì hai số khác nhau sẽ thành "Chưa rõ". Riêng `contract.similar_value` thì mỗi hợp đồng một mục.
- Ghi rõ "Dữ liệu mẫu" khi `aiMode` là `MOCK`.
- Có `asked` ở lượt mới nhất thì tô sáng dòng `requirementId` trên bảng hồ sơ. Không còn dòng đó thì bỏ qua.

## 10. Quyết định và lý do

| Quyết định | Vì sao |
|---|---|
| Giao diện không gọi thẳng ai-service | ai-service không có đăng nhập và phân quyền |
| Chạy nền qua job, không chờ trong request | Gọi AI có thể mất hàng chục giây |
| Agent gọi thẳng `evaluate()`, không gọi vòng qua HTTP | Hàm nằm cùng dịch vụ, bảng và agent luôn dùng chung một luật |
| Số người dùng gõ trong chat chưa được tính | Kho năng lực bắt buộc có minh chứng mới xác nhận được. Giữ nguyên luật này |
| Mỗi lượt hỏi một chỉ số | Người dùng dễ trả lời, code dễ kiểm |

## 11. Giai đoạn 2: đọc giấy tờ và chấm yêu cầu bằng chữ

Chỉ làm sau khi giai đoạn 1 chạy ổn và nhóm đã chốt câu hỏi 1 ở mục 14.

| Phần | Hiếu | Thịnh |
|---|---|---|
| Đọc file | Job gửi file PDF trong kho tới `/v1/documents/pages`, lưu chữ theo từng trang | Đã có API đọc PDF. Cần thêm đọc ảnh JPG, PNG |
| Nhận định | Gửi thêm các trang giấy tờ trong lượt chấm | Dùng lại `read_company()` và `score()`, trả nhận định kèm file, trang, câu trích |
| Xác nhận | Lưu nhận định, người xác nhận và thời điểm | Không tính nhận định chưa xác nhận |
| Kết luận chung | Gửi nhận định đã xác nhận vào `/v1/score` bằng một trường tùy chọn | `evaluate()` tính lại kết luận |

- Nhận định của AI chỉ điền vào dòng "Chưa rõ", không đè lên kết quả code đã so.
- Không có câu trích thật trong giấy tờ thì không được ghi "Đạt".
- Nhiều giấy tờ thì phải gọi mô hình nhiều lần, có thể quá 60 giây mà `AiClient` chờ. Phải chia nhỏ theo nhóm yêu cầu.

Nhận định đã xác nhận cũng phải tới được đội agent soạn hồ sơ. Cách gửi dữ liệu chấm cho đội này nằm ở mục 16, làm được trước giai đoạn 2.

## 12. Thứ tự làm

1. Hai người chốt mục 5 và 6. Từ đây làm song song được.
2. Thịnh gộp T1 trước, để Hiếu có bản `mock` mà gọi.
3. Hiếu làm H1 tới H4, Thịnh làm T2 và T3.
4. Giao diện làm theo mục 9, trên bản `mock`.
5. Chạy thử cả luồng theo mục 13 rồi mới bật mô hình thật.

Mỗi người một nhánh tách từ `main`. Ai cần đổi hợp đồng thì báo người kia trước và sửa cả hai bên trong cùng một lần gộp.

## 13. Xong khi

| Tình huống | Kết quả đúng | Ai kiểm |
|---|---|---|
| Tin nhắn trống, kho thiếu doanh thu | Agent hỏi doanh thu, nêu mức yêu cầu và số trang | Thịnh |
| Người dùng gõ "6,2 tỷ" | `proposal.value` là 6200000000, bảng chưa đổi | Cả hai |
| Người dùng gõ "5 tỷ", mô hình trả số 5 | `proposal.value` là 5000000000 | Thịnh |
| Agent hỏi doanh thu | `asked` trỏ đúng yêu cầu doanh thu | Cả hai |
| AI trả số không có trong tin nhắn | Không có `proposal` | Thịnh |
| AI nói "đạt" khi code chấm không đạt | Bảng vẫn "Không đạt" | Cả hai |
| Chỉ còn yêu cầu bằng chữ | Agent nói rõ cần người đọc, không tự kết luận | Thịnh |
| Xác nhận chỉ số kèm minh chứng rồi quay lại | Dòng doanh thu thành "Đạt" | Giao diện |
| Bấm gửi hai lần | Chỉ một lượt chạy | Hiếu |
| Mở lượt của công ty khác | 404 | Hiếu |
| Tắt ai-service | Lượt `FAILED` có lời báo, không kẹt `PENDING` | Hiếu |

Cả hai bên: `npm run test:arch` và `npm test` đạt.

### Cần chuẩn bị để demo

Agent chỉ hỏi được khi yêu cầu có ngưỡng số. Ngưỡng chỉ có khi HSMT dài hơn 12.000 ký tự và trích ở chế độ `api`. Nên trích sẵn một HSMT thật và xác nhận yêu cầu trước buổi demo, không trích trực tiếp.

## 14. Câu hỏi cần chốt

| # | Câu hỏi | Ai chốt | Đề xuất |
|---|---|---|---|
| 1 | Có gửi dữ liệu công ty cho mô hình bên ngoài không? Giai đoạn 1 gửi chỉ số và tin nhắn, giai đoạn 2 gửi cả giấy tờ | Cả nhóm | Demo bằng công ty giả. Chưa gửi giấy tờ thật |
| 2 | Có kịp làm giai đoạn 1 trước hạn nộp 02/01/2027 không? | Cả nhóm | Không kịp thì demo luồng hiện tại, không nộp bản dở |
| 3 | Ai làm phần giao diện? | Cả nhóm | Chốt trước bước 4 ở mục 12 |
| 4 | Hợp đồng ở mục 5 và 6 đã đủ chưa? | Hiếu, Thịnh | Chốt trước khi viết mã |
| 5 | Agent soạn viết gì cho yêu cầu `khong_dat` và `chua_ro`? Đây là quy tắc nghiệp vụ, chưa có trong mã | Hiếu, Thịnh | `khong_dat`: không khẳng định đáp ứng, ghi `[Cần bổ sung: ...]` kèm lý do. `chua_ro`: viết như hiện nay |
| 6 | Bộ chấm đưa cho agent qua máy chủ MCP hay bằng một tool dạng hàm? | Thịnh | Chưa chốt, so sánh ở mục 16 |
| 7 | Ai làm job gọi `/v1/agent-runs`, có kịp hạn 02/01/2027 không? | Cả nhóm | Chưa chốt. Không kịp thì phần ai-service vẫn thử được bằng test |

## 15. Rủi ro còn lại

- Lời của AI có thể lệch với bảng, dù bảng luôn đúng theo code. Giao diện cần ghi "Kết quả chính thức nằm ở bảng".
- Bảng mức "Gây loại" (`severity.yaml`) là bản tạm, chưa có người chuyên môn duyệt. Agent ưu tiên câu hỏi theo bảng này.
- Hạn của chỉ số đang xét theo ngày hôm nay, chưa theo ngày đóng thầu.

## 16. Đội agent soạn đọc kết quả chấm

**Mục tiêu:** trước khi viết, mỗi agent soạn hồ sơ (`finance`, `technical`, `people`, `legal`) biết yêu cầu nào thuộc phần mình đang đạt, không đạt hay chưa rõ. Code kết luận, AI không được đổi.

Phần này độc lập với lượt chấm ở mục 4 tới 9. Hai phần chỉ dùng chung bộ chấm.

### Hiện trạng trên `main`

- Đội agent đã chạy được trong ai-service qua `/v1/agent-runs`, nhưng `backend/` và `frontend/` chưa gọi.
- Yêu cầu gửi cho agent chưa có `id` và ngưỡng, nên agent chưa chấm được.
- Mỗi yêu cầu **bắt buộc có `group`** để biết giao cho agent nào. ai-service trả `group` khi trích HSMT dài, nhưng bảng `requirement` chưa lưu.
- `docs/api-agent-soan-ho-so.md` mô tả vòng lặp nằm ở Spring Boot. Mã hiện tại đặt vòng lặp và trạng thái ở ai-service. Khi nối thì theo mã, không theo mục 3, 5 và 6 của tài liệu đó.

### Hợp đồng: thêm trường tùy chọn

`POST /v1/agent-runs` thêm `id` trên từng yêu cầu và `score`. Ví dụ chỉ ghi phần liên quan, các trường bắt buộc khác giữ nguyên:

```json
{
  "requirements": [
    { "id": "yc-1", "group": "tai_chinh", "name": "Doanh thu bình quân năm",
      "condition": "Từ 5 tỷ đồng trở lên", "page": 50, "quote": "<câu trích từ HSMT>" }
  ],
  "score": {
    "dossierId": "<id gói thầu>",
    "requirements": [
      { "id": "yc-1", "metric": "avg_revenue", "op": ">=", "value": 5000000000,
        "unit": "VND", "page": 50, "severity": "Gây loại" }
    ],
    "facts": [
      { "field": "finance.avg_revenue", "value": 4000000000, "unit": "VND",
        "expiresOn": null, "missingDocs": [] }
    ]
  }
}
```

- `score` là nguyên `ScoreInput` đang gửi cho `/v1/score`, lấy từ `ScoreService.input()`.
- Gửi **đầu vào chấm**, không gửi kết quả đã lưu. ai-service tự chấm bằng cùng `evaluate()`, nên bảng và agent theo một luật.
- Thiếu `score`, hoặc yêu cầu chưa xác nhận, thì agent được báo "chưa có kết quả chấm" và viết như hiện nay.
- `POST /v1/agent-runs/{id}/tasks/{agent}/replies` cũng nhận `score` tùy chọn. Một lượt soạn có thể chờ người dùng nhiều giờ. Không gửi lại thì agent chấm theo chỉ số lúc bắt đầu, dù kho đã có số mới.

### Agent nhận được gì

Mỗi yêu cầu của mình một dòng: `number`, `status`, `severity`, `reason`, `missingDocs`. `number` là số thứ tự mô hình đang thấy trong `context`. Mô hình không thấy `id`, nên trả `id` thì nó không ghép được. Agent không nhận dòng của phòng khác và không nhận kết luận chung.

### Hai cách nối bộ chấm, chưa chốt

| | Tool dạng hàm | Máy chủ MCP `scoring` |
|---|---|---|
| Là gì | Một hàm trong `app/agents/tools.py` gọi `score_request()` | Tool `score_dossier` bọc đúng `score_request()`, chạy trong tiến trình. Mỗi agent khai `McpTool` tên `score_results` |
| Được gì | Ít mã, cùng kiểu với các tool đang có | Agent và client khác dùng chung một tool |
| Phụ thuộc | Không | Khung MCP trên nhánh `feat/kho-kien-thuc`, chưa có trên `main` |
| Trả theo `number` | Hàm tự đổi `id` sang `number` | Gửi `number` làm `id` khi gọi tool. Trường trả về vẫn tên `requirementId`, giá trị là `number` |
| Chế độ `mock` vẫn chấm thật | Không phải sửa gì | Phải sửa nhỏ: hiện ở `mock` mọi `McpTool` trả mẫu |

Nếu chỉ đội agent soạn dùng thì tool dạng hàm gọn hơn. MCP đáng công hơn nếu lượt chấm ở mục 8 cũng dùng chung tool này. Hiện mục 8 gọi thẳng hàm. Cả hai cách dùng cùng hợp đồng ở trên, nên Hiếu không phải chờ câu này.

### Việc của ai

| Bước | Ai | Làm gì |
|---|---|---|
| S1 | Cả hai | Chốt hợp đồng ở mục này và câu 5, 6, 7 ở mục 14 |
| S2 | Thịnh | Nếu chọn MCP: commit nhánh `feat/kho-kien-thuc`, gộp `main` vào, xử lý các file hai bên cùng sửa |
| S3 | Thịnh | Nhận `id` và `score`, đưa kết quả chấm vào bước `collect`, sửa `_rules.md` theo câu 5, viết test |
| S4 | Hiếu | Lưu `group` của yêu cầu, kèm một migration |
| S5 | Chưa phân | Job gọi `/v1/agent-runs`, gửi `closingAt`, `id`, `score`, chuyển phản hồi của người dùng |
| S6 | Cả hai | Chạy thử một gói có yêu cầu `khong_dat` và `chua_ro` |

S3 không chờ backend. S5 cần S4 xong trước.

### Xong khi

| Tình huống | Kết quả đúng |
|---|---|
| Yêu cầu doanh thu `khong_dat` | `finance` nhận `khong_dat` cho đúng yêu cầu đó, bản nháp không viết rằng công ty đáp ứng |
| Không có `score` | Agent vẫn viết, và được báo là chưa có kết quả chấm |
| Yêu cầu của phòng khác | Không xuất hiện trong kết quả của agent này |
| Cùng đầu vào gửi `/v1/score` và qua tool | Từng dòng giống nhau |
| Phản hồi kèm `score` mới | Agent chấm lại theo chỉ số mới |
| Chế độ `mock` | Bộ chấm vẫn chạy thật như `/v1/score`, chỉ câu chữ của mô hình là mẫu |

### Rủi ro

- Mới có 5 chỉ số so được, nên phần lớn yêu cầu sẽ là `chua_ro` cho tới khi xong giai đoạn 2.
- `CapabilityService.listAll()` trả cả chỉ số chưa xác nhận, còn bộ chấm chỉ dùng số đã xác nhận. Job S5 dùng nguyên danh sách đó thì agent có thể thấy một con số mà bộ chấm báo là chưa có.
- `reason` có số liệu công ty và đi vào prompt. Đây không phải loại dữ liệu mới, vì agent vốn đã nhận năng lực công ty. Vẫn theo câu 1 ở mục 14.
