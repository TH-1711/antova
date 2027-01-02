# Rút kinh nghiệm từ ca trượt

Thiết kế để Hiếu (Spring Boot), Minh (giao diện, dữ liệu) và Thịnh (ai-service) cùng xem. Trạng thái ngày 02/01/2027: **bản lõi đã có mã trên nhánh `feat/agent-ca-truot`**, theo các đề xuất ở mục 10 mà Thịnh đã đồng ý. Chưa nạp ca thật. Đã thử với SmartBot trên dữ liệu bịa, số đo ở `ai-service/README.md`. Sơ đồ: [sequence.md](sequence.md).

## 1. Tóm tắt

- **Mỗi ca trượt gắn với một yêu cầu HSMT đã trượt**, không phải một đoạn văn kể chung về cả gói.
- Người dùng chọn yêu cầu làm mình rớt, chọn nguyên nhân, viết cách né. Phần còn lại hệ thống tự chép.
- Gói mới được so với ca cũ bằng **chỉ số và nhóm yêu cầu**, do code so, không nhờ mô hình đoán.
- Việc hệ thống làm ở gói sau **tùy theo nguyên nhân**: thiếu năng lực thì báo sớm, thiếu giấy thì hỏi xin, viết chưa rõ thì agent viết khác đi.

## 2. Vấn đề trước khi làm

Ca trượt chỉ có bốn ô chữ tự do: tên, lĩnh vực, lý do, bài học (`LossCaseRequest`).

| Vấn đề | Hậu quả |
|---|---|
| Không biết ca trượt ở loại yêu cầu nào | Chỉ lọc được theo lĩnh vực, rồi mô hình tự đoán ca nào liên quan |
| Chuyển gói sang "Trượt thầu" xong là hết | Người dùng phải tự sang Radar gõ lại, ca không gắn với gói |
| Không phân biệt nguyên nhân | Thiếu năng lực và viết chưa rõ được xử lý như nhau, dù cách sửa khác hẳn |
| Không lưu văn bản căn cứ | Mọi góp ý từ ca trượt chỉ là gợi ý |

## 3. Luồng tổng thể

```mermaid
flowchart LR
    A[Gói chuyển sang<br/>Trượt thầu] ==>|yêu cầu và kết quả chấm đã lưu| B[Người dùng chọn<br/>yêu cầu bị rớt]
    B ==>|nguyên nhân, cách né| C[(Kho ca trượt)]
    C ==>|ca cùng chỉ số, cùng nhóm| D[So khớp<br/>với gói mới]
    E[Gói mới] ==>|yêu cầu, kết quả chấm| D
    D ==>|thiếu năng lực| F[Đánh giá trước<br/>khi dự thầu]
    D ==>|thiếu giấy, viết chưa rõ| G[Đội agent<br/>soạn hồ sơ]
    G ==>|gói này cũng trượt| A
```

Ví dụ xuyên suốt (số liệu minh họa): gói A đòi hợp đồng tương tự từ 900 triệu, công ty có 700 triệu, bị loại. Gói B đòi từ 1,2 tỷ.

## 4. Một ca trượt lưu gì

Một gói rớt vì ba yêu cầu thì ghi ba ca.

| Cột mới của `loss_case` | Ví dụ | Từ đâu |
|---|---|---|
| `bid_id` | Gói A | Tự điền |
| `requirement_name`, `requirement_condition`, `requirement_page`, `requirement_quote` | Hợp đồng tương tự, từ 900 triệu, trang 22 | Chép từ `requirement` |
| `requirement_group` | `kinh_nghiem` | Chép từ `requirement` |
| `requirement_metric` | `similar_contract_value` | Chép từ `requirement` |
| `scored_as` | `khong_dat` | Chép từ `dossier_check` |
| `cause` | `LACK_CAPACITY` | Người dùng chọn, xem mục 5 |
| `missed_clarification` | `false` | Người dùng đánh dấu |
| `source_document`, `source_page`, `source_quote` | Thông báo kết quả, trang 2 | Người dùng dán vào, không bắt buộc |

`title`, `category`, `reason`, `lesson` giữ nguyên. Trong form của gói trượt, `reason` được điền sẵn khi bộ chấm đã báo chưa đạt ("Hồ sơ ghi 700 triệu, yêu cầu từ 900 triệu"), và `lesson` có nhãn "Cách né lần sau".

- **Không có cột "mình có bao nhiêu":** lý do của bộ chấm đã ghi cả hai con số.
- **Điều kiện lưu bằng chữ, không lưu ngưỡng thành số:** ngưỡng luôn lấy từ gói mới, số của gói cũ chỉ để người đọc hiểu.

- **Chép chứ không trỏ tới `requirement`.** Trích lại HSMT tạo bản ghi yêu cầu mới, và ca trượt phải đọc được lâu dài.
- **Mọi cột mới được để trống**, để ca cũ và ca nhập tay không theo gói vẫn dùng được.
- **Xóa gói thì giữ ca**, `bid_id` về trống.
- **Yêu cầu không có trong danh sách** (lúc trích bị sót): người dùng tự nhập tên và chọn nhóm.

`scored_as` cho biết hệ thống đã nghĩ gì trước khi nộp. Gói đã nộp thì `DossierService.save` không ghi đè kết quả chấm, nên giá trị này đáng tin:

| Chấm trước khi nộp | Thực tế rớt, nghĩa là |
|---|---|
| `khong_dat` | Đã cảnh báo mà vẫn nộp |
| `chua_ro` | Còn câu hỏi chưa trả lời |
| `dat` | Bộ chấm sai, hoặc hồ sơ không chứng minh được điều công ty có. **Ca đáng xem nhất** |
| Không có yêu cầu này | Bước trích bị sót |

## 5. Nguyên nhân quyết định cách xử lý

| `cause` | Nhãn | Ở gói sau |
|---|---|---|
| `LACK_CAPACITY` | Chưa đủ năng lực | Báo ở màn đánh giá trước khi dự thầu. Viết hay hơn không cứu được |
| `MISSING_DOCUMENT` | Thiếu hoặc hết hạn giấy tờ | Agent viết được nhắc hỏi xin giấy |
| `NOT_PROVEN` | Có nhưng hồ sơ chưa chứng minh được | Agent viết làm theo cách né, agent soi kiểm lại |
| `PRICE` | Thua giá | Chỉ để thống kê, không gửi cho agent |
| `UNKNOWN` | Chưa rõ | Chỉ nhắc ở bước soi |

- **"Không trả lời làm rõ" là ô đánh dấu riêng** (`missed_clarification`), không phải một nguyên nhân. Trong 21 ca thật có 3 ca như vậy, và cả 3 đều kèm một lý do khác. Ô này để nhắc theo dõi yêu cầu làm rõ sau khi nộp.
- `PRICE` không gắn với yêu cầu nào. Không lưu con số giá.

## 6. So khớp

Backend so, vì nó giữ quyền xem theo công ty và cả bốn nơi dùng (Radar, TovaBot, đội agent, agent phòng ban) lấy ca từ cùng một chỗ là `LossCaseLogic`.

Với từng yêu cầu đã xác nhận của gói mới, lấy ca theo thứ tự:

| Bậc | `matchedBy` | Điều kiện |
|---|---|---|
| 1 | `METRIC` | Cùng `metric`. Bỏ qua `other`, vì đó là nhóm "không xếp được" |
| 2 | `GROUP` | Cùng `requirement_group` |
| 3 | `TEXT` | Ca cũ chưa có nhóm: so chữ như đang làm ở ai-service |

Trong cùng một bậc: ca của công ty trước ca dùng chung, cùng lĩnh vực trước, mới trước. Backend gửi tối đa 30 ca. Agent viết nhận tối đa 5 cách né, agent soi tối đa 3 ca. Các bước này chia lượt giữa các chỉ số và nhóm, để một chỉ số có nhiều ca không đẩy mất ca duy nhất của chỉ số khác.

- Ca ghi cho chính gói đang xét thì không tính, vì đó không phải lần trước.
- Gói được ghi nhầm là trượt rồi lùi lại thì ca của nó thôi nhắc, nhưng không bị xóa.
- HSMT trích từ trước khi có nhóm yêu cầu thì ca đã gắn yêu cầu được so bằng chữ như ca cũ.
- TovaBot vẫn thấy mọi ca, kể cả thua giá và ca không liên quan, vì người dùng có thể hỏi về mọi lần trượt.
- Agent phòng ban nhận ca giống đội agent, nhưng chỉ khi phòng đó bật phạm vi đọc `LOSS_CASES`. Cài đặt mặc định đang tắt.
- Ca có [mẫu kiểm](../M3-03-mau-kiem/solution.md) đã duyệt thì cách né gửi cho AI có thêm tên các điểm kiểm đó.

Sau đó ghép với kết quả chấm của chính yêu cầu đó ở gói mới:

| Gói mới đang được chấm | Mức báo, với ca cùng chỉ số |
|---|---|
| `khong_dat` | "Đang lặp lại" |
| `chua_ro`, hoặc chưa xác nhận yêu cầu | "Chưa đủ dữ liệu" |
| `dat` | "Nhắc lại". Ca cũ từng được chấm `dat` mà vẫn rớt thì ghi rõ điều đó |

Giao diện ghép hai phần này (`matchRows` trong `frontend/src/lib/lossReasons.ts`), vì kết quả chấm đã có sẵn ở màn đánh giá.

Ca chỉ cùng nhóm luôn là nhắc nhẹ. Ca chỉ so được bằng chữ không hiện ở màn đánh giá.

**Ngưỡng luôn lấy từ gói mới.** Ở ví dụ, gói B đòi 1,2 tỷ thì so với 1,2 tỷ. Con số 900 triệu chỉ để người dùng hiểu ca cũ.

## 7. Agent dùng ca trượt thế nào

| Agent | Nhận gì | Không nhận |
|---|---|---|
| Viết | Cách né của ca `NOT_PROVEN` và `MISSING_DOCUMENT`, kèm số thứ tự yêu cầu liên quan | Lý do, con số, tên gói cũ |
| Soi | Cả ca, trừ `PRICE` | Ca của công ty khác |

- **Agent viết cần đọc cách né**, nếu không nó chỉ sửa sau khi bị góp ý, và không tránh lỗi từ đầu.
- **Cách né là việc phải làm, không phải dữ liệu công ty.** Bản nháp không được nhắc ca trượt. Số chép từ cách né sẽ bị bước kiểm số liệu (`NUMBER_WITHOUT_SOURCE`) bắt, vì số đó không có trong yêu cầu hay năng lực.
- **Agent soi hỏi về ca trượt ở một lượt riêng**, tách khỏi lượt soi bản nháp. Thử với SmartBot, gộp chung làm nó bỏ sót lỗi của chính bản nháp.
- **Khi nào được buộc viết lại (`BLOCKER`):** ca `NOT_PROVEN`, cùng chỉ số và có căn cứ, và chỉ ở bản nháp đầu. Code xếp mức, không phải mô hình. Còn lại chỉ là `SUGGESTION`: thiếu năng lực hay thiếu giấy thì viết lại cũng không thêm được gì.
- **Góp ý cũng không mang chuyện gói cũ sang agent viết:** khi viết lại, góp ý dựa vào ca trượt được đổi thành cách né của ca đó. Người dùng vẫn thấy góp ý đầy đủ kèm ca gốc.
- Giá dự thầu trong ca trượt bị che trước khi gửi ra mô hình bên ngoài, như mọi dữ liệu công ty.

## 8. API và màn hình

| API | Dùng để |
|---|---|
| `POST /api/v1/loss-cases` | Thêm ca, nhận thêm các trường tùy chọn bên dưới |
| `GET /api/v1/loss-cases?bidId=` | Ca đã ghi cho một gói |
| `GET /api/v1/tenders/{tenderId}/loss-matches` | Ca cũ cùng chỉ số hoặc cùng nhóm với yêu cầu của gói thầu. Theo gói thầu, vì màn đánh giá xem trước khi công ty tham gia |


```json
{
  "title": "Gói A: Hợp đồng tương tự",
  "category": "Phần mềm",
  "reason": "Hợp đồng lớn nhất 700 triệu, HSMT đòi 900 triệu.",
  "lesson": "Tìm đối tác liên danh có hợp đồng đạt ngưỡng của HSMT trước khi quyết định dự thầu.",
  "bidId": "a27e...",
  "requirementId": "5c1b...",
  "cause": "LACK_CAPACITY",
  "missedClarification": false,
  "source": { "document": "Thông báo kết quả", "page": 2, "quote": "..." }
}
```

- Backend tự chép nhóm, chỉ số, điều kiện, trang, câu trích và `scored_as` từ `requirementId`, không nhận các giá trị đó từ request.
- Một yêu cầu của một gói chỉ ghi được một ca, ghi lần hai báo 409 `loss_case_exists`.
- Có `bidId` thì gói phải của công ty mình (không thì 404) và đang ở `LOST` (không thì 409).
- `requirementId` phải thuộc HSMT của gói đó. Không có `requirementId` thì nhận `requirementName` và `requirementGroup`.
- Ca gửi sang ai-service có thêm `cause`, `matchedBy`, `requirementIds`, và `hasSource` khi có căn cứ.

**Nút "Ghi kết quả trượt"** nằm ở trang gói dự thầu khi gói đang chờ kết quả, kèm nút "Ghi nhầm, chờ kết quả" để lùi lại. Giao diện trước đó cố ý không cho bấm tay kết quả, nhưng chưa có nguồn nào tự chuyển gói sang "Trượt thầu", nên không có nút này thì vòng học không bắt đầu được. Khi có nguồn kết quả tự động thì bỏ nút.

**Form "Vì sao gói này trượt?"** hiện sau khi chuyển gói sang "Trượt thầu":

1. Nguyên nhân, kèm một câu nói gói sau hệ thống sẽ làm gì.
2. Yêu cầu bị rớt, yêu cầu chấm `khong_dat` rồi `chua_ro` lên đầu. Mỗi lần lưu một yêu cầu, lưu xong thì yêu cầu đó không còn trong danh sách. Yêu cầu trượt cổng chống bịa mà chưa ai sửa thì không hiện, vì backend không dùng nó.
3. Cụ thể thiếu gì, cách né.
4. Căn cứ nằm trong phần mở rộng, không bắt buộc.
5. **Bỏ qua được**, vì thông báo kết quả có thể tới sau. Gói trượt chưa có ca thì hiện nút "Ghi lý do trượt".

Trạng thái cần có: gói chưa trích yêu cầu, gói chưa chấm, danh sách yêu cầu dài, lưu lỗi, màn hình hẹp.

## 9. Dữ liệu 21 ca thật

`seed/ca_truot.json` có 21 ca lấy từ kết quả lựa chọn nhà thầu. Trước khi nạp làm ca dùng chung:

1. **Che tên nhà thầu trong ô `reason`.** Trường `bidder` đã ẩn nhưng phần lý do của vài ca vẫn ghi tên thật.
2. Chỉ nạp ca nói rõ trượt vì điều gì. Ca ghi chung chung như "không đáp ứng năng lực, kinh nghiệm" chỉ dùng để thống kê.
3. Người gán `requirement_group`, `cause` và viết cách né, rồi mới đổi `approved` thành `true`. Lệnh nạp bỏ qua ca chưa duyệt.
4. `source_url` dùng làm căn cứ, kèm câu trích là lý do gốc.

## 10. Đã làm theo đề xuất, cả nhóm vẫn đổi được

| # | Câu hỏi | Người chốt | Đang làm theo |
|---|---|---|---|
| 1 | Năm nguyên nhân ở mục 5 đã đủ chưa | Cả nhóm | Dùng như trên, thêm sau nếu thiếu |
| 2 | Agent viết có được đọc cách né không | Thịnh | Có |
| 3 | So khớp đặt ở backend | Hiếu, Thịnh | Có, vì ba nơi dùng chung |
| 4 | Ai viết cách né cho các ca thật | Minh | Người hiểu đấu thầu trong nhóm, không để AI tự viết rồi nạp thẳng |

## 11. Đã làm và còn lại

| Việc | Ai | Trạng thái |
|---|---|---|
| Cột mới, API, chép dữ liệu từ yêu cầu (`033-loss-case-requirement.sql`) | Thịnh, cần Hiếu xem lại | Đã có mã và test |
| Nút ghi kết quả, form lý do trượt, khối "Bài học từ ca trượt cũ" ở màn đánh giá | Thịnh, cần Minh xem lại | Đã có mã |
| So khớp theo bậc, gửi kèm `matchedBy` | Thịnh, cần Hiếu xem lại | Đã có mã và test |
| Agent viết nhận cách né, agent soi dùng ca khớp | Thịnh | Đã có mã và test, đã thử với SmartBot trên dữ liệu bịa |
| Chọn, che tên, viết cách né và nạp ca thật (mục 9) | Minh | Chưa làm |

Giới hạn đã biết: bản trích mẫu (`mock`) có chỉ số nhưng không có nhóm, nên ở chế độ mẫu chỉ thấy ca khớp theo chỉ số, và đội agent chưa mở được phiên.

**Kịch bản nghiệm thu:** gói A trượt vì hợp đồng tương tự, ghi lý do bằng form. Mở gói B có yêu cầu cùng chỉ số: màn đánh giá báo đang lặp lại lỗi của gói A, với ngưỡng của gói B. Công ty khác mở gói B thì không thấy gì.

## 12. Làm sau

- AI gợi ý cách né và tự đọc thông báo kết quả. Người dùng vẫn phải xem rồi lưu.
- Thống kê: rớt nhiều nhất ở nhóm nào, bao nhiêu ca từng được chấm `dat`, bài học nào được dùng ở gói trúng.
- Nhắc theo dõi yêu cầu làm rõ sau khi nộp.
- Mẫu kiểm do chuyên gia duyệt (`docs/kho-kien-thuc-dau-thau.md`, mục 8.3).

## 13. Khác với tài liệu trước

[api-agent-soan-ho-so.md](../api-agent-soan-ho-so.md) mục 4.6 đề xuất một trường `reasonCode` gồm `EXPERIENCE`, `PERSONNEL`, `PRICE`... Thiết kế này tách nó làm hai, vì trường đó trộn "rớt ở đâu" với "vì sao":

- **Rớt ở đâu:** `requirement_group` và `metric`, dùng lại đúng giá trị của yêu cầu nên không phải đổi mã.
- **Vì sao:** `cause`.

Các phần khác của mục 4.6 giữ nguyên: `bidId`, `source`, không chặn việc chuyển gói sang `LOST`.
