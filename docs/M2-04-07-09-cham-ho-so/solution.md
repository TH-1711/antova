# M2-04, M2-07, M2-09: Chấm hồ sơ

`POST /api/v1/score` so ngưỡng của yêu cầu với chỉ số năng lực đã xác nhận. Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Bảng hồ sơ đang hiện kết quả mẫu. Bộ chấm ở ai-service chỉ chạy bằng dòng lệnh, chưa nối vào giao diện.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Chỉ mã quyết định đạt hay không, không gọi LLM | Kết quả lặp lại được, không tốn tiền |
| Thiếu bằng chứng không bao giờ là "không đạt" hay "đạt" | Trả "Chưa rõ" để người đọc lại |
| Chỉ dùng yêu cầu và chỉ số **đã xác nhận** | Số chưa ai kiểm không được dùng để chấm |
| Trả kết quả ngay, không qua job. Controller gọi ai-service sau khi transaction đã đóng | Không giữ kết nối database khi chờ |
| Yêu cầu đã sửa câu chữ thì bỏ `op` và `value` | Ngưỡng cũ không còn đúng với điều kiện mới |
| `op` là `==` thì để "Chưa rõ" | `==` có thể nghĩa là "ít nhất" |
| So ngày với tháng chỉ kết luận khi tháng 28 và 31 ngày cho cùng đáp án | Tháng không có độ dài cố định |
| Giá trị hợp đồng tương tự: một hợp đồng đủ lớn là đạt | Công ty có nhiều hợp đồng lớn nhỏ khác nhau |
| Chỉ số đạt nhưng còn thiếu giấy tờ thì "Chưa rõ" | Chưa chứng minh được |

## Sơ đồ giải pháp

```mermaid
flowchart LR
    X["Trích HSMT dài"] -->|"metric, op, value, unit"| RQ[("requirement")]
    UI["Bảng hồ sơ"] --> SC["ScoreController"]
    RQ -->|"đã xác nhận"| SC
    CAP[("capability đã xác nhận")] --> SC
    SC -->|"POST /v1/score"| EV["evaluate()"]
    F["fields.yaml"] --> EV
    EV --> SC
    SC --> UI
```

## Cách kết luận một yêu cầu

```mermaid
flowchart TD
    A{"Có field, op, value?"} -->|"không"| U1["Chưa rõ: NOT_COMPARABLE"]
    A -->|"có"| B{"Có chỉ số còn hạn?"}
    B -->|"không"| U2["Chưa rõ: NO_FACT hoặc FACT_EXPIRED"]
    B -->|"có"| C{"So các chỉ số"}
    C -->|"tất cả đạt"| D{"Còn thiếu giấy tờ?"}
    D -->|"không"| P["Đạt"]
    D -->|"có"| U3["Chưa rõ: MISSING_DOCS"]
    C -->|"tất cả trượt"| FA["Không đạt"]
    C -->|"lẫn lộn hoặc khác đơn vị"| U4["Chưa rõ"]
```

## Kết luận cả hồ sơ

| Giá trị | Khi nào |
|---|---|
| `chua_nop_duoc` | Có yêu cầu gây loại bị "Không đạt" |
| `can_bo_sung` | Còn chỗ chưa đạt, hoặc không có gì để kiểm |
| `san_sang_duyet` | Đã kiểm và không còn gì vướng |

Giao diện còn hạ kết luận khi có yêu cầu chưa xác nhận (`cho_xac_nhan`).

## Ánh xạ chỉ số (`app/rules/fields.yaml`)

| Yêu cầu | Kho năng lực |
|---|---|
| `avg_revenue` | `finance.avg_revenue` |
| `net_worth` | `finance.net_worth` |
| `similar_contract_value` | `contract.similar_value` |
| `similar_contract_count` | `contract.similar_count` |
| `key_personnel_count` | `personnel.key_count` |

## Hợp đồng API

Request: `{"dossier_id": "<id gói thầu>"}`.

Response trong vỏ `data`: `dossier_id`, `results[]` (`requirement_id`, `status`, `severity`, `reason`, `page`, `missing_docs`), `conclusion`. Lỗi từ ai-service trả 502.

## Chưa làm

- Hạn của chỉ số đang xét theo ngày hôm nay, chưa theo ngày đóng thầu.
- Chưa có quy tắc nói lỗi nào sửa được. Tạm coi lỗi không gây loại và không được bổ sung sau là `sua_duoc`.
- Yêu cầu "N hợp đồng, mỗi hợp đồng từ X" đang chấm thành hai yêu cầu rời.
- `rank()` chưa được gọi vì M2-09 chưa định nghĩa đặc trưng và trọng số.
- Chú thích TODO đầu `fields.yaml` đã cũ: màn M2-27 đã dùng đúng các mã này.

## Kiểm thử

`ai-service/tests/scoring/test_evaluate.py`, `backend/src/test/java/vn/antova/ScoreTest.java`.
