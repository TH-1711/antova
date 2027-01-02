# M3-03: Mẫu kiểm và cảnh báo

## Soạn và sửa mẫu

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant C as TemplateController
    participant S as TemplateService
    participant DB as Database

    U->>C: POST /api/v1/templates
    alt thiếu ô, chỉ số hoặc nhóm sai
        C-->>U: 400
    else hợp lệ
        C->>S: create(user, request)
        S->>DB: tìm ca trượt công ty thấy được
        alt không có hoặc của công ty khác
            S-->>U: 404
        else có
            S->>DB: lưu check_template DRAFT, chụp tên và lĩnh vực của ca
            S-->>U: 201
        end
    end

    U->>C: PUT /api/v1/templates/{id}
    alt mẫu của công ty khác
        C-->>U: 404
    else mẫu đã duyệt
        C-->>U: 409 template_approved
    else hợp lệ
        C->>DB: sửa nội dung, trạng thái DRAFT
        C-->>U: 200
    end
```

## Cảnh báo cho một gói

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant C as AlertController
    participant S as AlertService
    participant DB as Database
    participant AI as ai-service

    U->>C: GET /api/v1/dossiers/{bidId}/alerts
    C->>S: plan(user, bidId)
    S->>DB: gói đang dự thầu của công ty
    alt không phải gói của công ty
        S-->>U: 404
    else có
        S->>DB: yêu cầu và chỉ số đã xác nhận
        S->>DB: bản gói mới nhất của lĩnh vực
        Note over S: ghép mỗi mẫu với yêu cầu cùng chỉ số hoặc cùng nhóm.<br/>Chiều ngược thì phép so trống
        S-->>C: kế hoạch chấm, transaction đã đóng
        opt có phép so để chấm
            loop mỗi lô tối đa 500
                C->>AI: POST /v1/score
                alt ai-service lỗi
                    AI-->>C: lỗi
                    C-->>U: 502, không đổi dữ liệu
                else chấm được
                    AI-->>C: dat, khong_dat, chua_ro
                end
            end
        end
        C->>S: report(plan, kết quả)
        Note over S: bỏ yêu cầu đạt.<br/>Core không trả dòng thì coi là chua_ro
        C-->>U: một cảnh báo cho mỗi mẫu còn yêu cầu không đạt
    end
```
