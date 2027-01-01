# M3-04: Radar Rủi Ro

Đường dẫn: `/risk-radar`. Công ty (`company_id`) luôn lấy từ token. Chưa đăng nhập thì chuyển về trang đăng nhập.

## Mở tab "Cảnh báo" và xem căn cứ

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as RiskRadarScreen
    participant C as RiskScanController
    participant S as RiskScanService
    participant L as RiskScanLogic / Repo
    participant DB as PostgreSQL

    U->>FE: Mở /risk-radar
    FE->>FE: tải gói đang dự thầu, chọn theo ?bid=
    alt Tải gói lỗi
        FE-->>U: Báo lỗi và nút "Tải lại"
    else Chưa có gói
        FE-->>U: Link đến Thông tin thầu
    else Có gói
        FE->>C: GET /api/v1/bids/{bidId}/risk-scans
        C->>S: list(user, bidId)
        S->>L: list(companyId, bidId)
        L->>DB: select risk_scan, risk_warning
        alt Tải lỗi
            FE-->>U: Báo lỗi
        else Chưa quét lần nào
            FE-->>U: "Chưa quét lần nào"
        else Có lần quét DONE
            FE-->>U: "Đang tải cảnh báo…"
            FE->>C: GET /api/v1/risk-scans/{id}
            C->>S: get(user, id)
            S->>L: get(companyId, id)
            L->>DB: select theo id và company_id
            alt Không tồn tại hoặc của công ty khác
                S-->>FE: 404
                FE-->>U: Báo lỗi và nút "Tải lại"
            else Lỗi mạng hoặc máy chủ
                FE-->>U: Báo lỗi và nút "Tải lại"
            else Tìm thấy
                S-->>FE: 200 cảnh báo kèm explanation hoặc null
                FE-->>U: Các dòng cảnh báo, dòng chú thích nếu có ít nhất một cảnh báo
                U->>FE: Bấm "Xem chi tiết"
                alt Có explanation
                    FE-->>U: Mức hậu quả, ca gốc, câu trích, link "Xem yêu cầu"
                    opt requirement có giá trị
                        FE-->>U: Câu trích khớp với yêu cầu nào
                    end
                else Không có explanation
                    FE-->>U: Cần kiểm tra, mức hậu quả, tên ca, câu trích, link "Xem yêu cầu"
                end
            end
        end
    end
```

## Quét rủi ro

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as ScanPanel
    participant C as RiskScanController
    participant S as RiskScanService
    participant L as RiskScanLogic / Repo
    participant J as RiskScanJob
    participant AI as FastAPI

    U->>FE: Bấm "Quét rủi ro" hoặc "Quét lại"
    FE->>C: POST /api/v1/bids/{bidId}/risk-scans
    C->>S: request(user, bidId)
    alt Gói không tồn tại hoặc của công ty khác
        S-->>FE: 404
        FE-->>U: Báo lỗi
    else Đang có lần quét chạy
        S-->>FE: 202 lần đang chạy
    else Chưa trích yêu cầu hoặc chưa có ca trượt
        S-->>FE: 409 no_requirements / no_loss_cases
        FE-->>U: Báo cách xử lý
    else AI đang bận với gói này
        S-->>FE: 409 ai_running
        FE-->>U: Báo chờ rồi thử lại
    else Hợp lệ
        S->>L: start (PENDING)
        S-->>FE: 202
        S--)J: RiskScanRequested (sau khi commit)
        J->>AI: scanRisks, ngoài transaction
        alt AI trả lời
            AI-->>J: cảnh báo kèm explanation
            J->>S: complete
            S->>L: kiểm tra căn cứ
            alt Thiếu trang, câu trích hoặc ca trượt không thấy được
                L->>L: FAILED
            else Đủ căn cứ
                L->>L: lưu cảnh báo, DONE
            end
        else AI lỗi
            J->>S: fail
            S->>L: FAILED kèm lý do nếu có
        end
        loop Mỗi giây khi còn PENDING
            FE->>C: GET /api/v1/bids/{bidId}/risk-scans
            C-->>FE: trạng thái các lần quét
        end
        alt DONE
            FE->>C: GET /api/v1/risk-scans/{id}
            C-->>FE: cảnh báo của lần mới
        else FAILED
            FE-->>U: Báo lỗi, vẫn hiện lần xong trước nếu có
        end
    end
```

## Tab "Kho ca trượt"

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as LossCasesPanel
    participant C as LossCaseController
    participant S as LossCaseService
    participant L as LossCaseLogic / Repo

    U->>FE: Bấm tab "Kho ca trượt" (?tab=cases, giữ ?bid=)
    FE->>C: GET /api/v1/loss-cases?page=1
    C->>S: list(user, page, perPage)
    S->>L: ca dùng chung và ca của companyId
    alt Tải lỗi
        FE-->>U: Báo lỗi và nút "Tải lại"
    else Thành công
        C-->>FE: 200 danh sách và số trang
        FE-->>U: Bảng ca trượt hoặc "Chưa có ca trượt nào"
    end

    alt Thêm ca
        U->>FE: Điền form, bấm "Lưu ca trượt"
        FE->>C: POST /api/v1/loss-cases
        alt Dữ liệu sai
            C-->>FE: 400 kèm lỗi từng ô
        else Hợp lệ
            C-->>FE: 201, tải lại trang 1
        end
    else Xóa ca
        U->>FE: Bấm xóa, xác nhận
        FE->>C: DELETE /api/v1/loss-cases/{id}
        alt Ca dùng chung hoặc của công ty khác
            C-->>FE: 404
        else Ca của công ty
            C-->>FE: 204, tải lại trang 1
        end
    end
```
