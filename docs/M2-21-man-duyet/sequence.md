# M2-21: Sequence diagram

Vẽ theo mã đã viết. Bài toán và lý do: [solution.md](solution.md).

## 1. Mở màn duyệt

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as DossierApprovalScreen
    participant BE as Spring Boot

    U->>FE: Mở /dossiers/:bidId/approval
    FE->>BE: GET /bids/:bidId
    alt Không có hoặc của công ty khác
        BE-->>FE: 404
        FE-->>U: Lời báo lỗi, nút Tải lại
    else Hợp lệ
        BE-->>FE: Gói, lockReason
        par Mỗi nguồn tải và báo lỗi riêng
            FE->>BE: GET /bids/:bidId/drafts và GET /approvals?bidId=
            Note over FE: Approvals lỗi thì bản nháp vẫn hiện, không ghi "Đã phê duyệt"
        and
            FE->>BE: GET /bids/:bidId/files
        and
            FE->>BE: GET /bids/:bidId/score
        and
            FE->>BE: GET /bids/:bidId/locks
        end
        FE-->>U: Ba cổng theo trường valid, trạng thái khóa
    end
```

## 2. Duyệt cổng 2, 3, 4 và khóa

```mermaid
sequenceDiagram
    autonumber
    actor A as ADMIN
    participant FE as Màn duyệt
    participant BE as Spring Boot

    A->>FE: Duyệt kế hoạch soạn (cổng 2)
    FE->>BE: POST /approvals gate 2
    A->>FE: Phê duyệt hoặc yêu cầu chỉnh sửa (cổng 3)
    FE->>BE: PATCH /drafts/:id
    alt Hồ sơ đang khóa hoặc bản nháp chưa xong
        BE-->>FE: 409
        FE-->>A: Lời báo của máy chủ, giữ ghi chú
    end
    A->>FE: Duyệt cả bộ và khóa
    alt Còn lý do chặn
        FE-->>A: Nút bị tắt, liệt kê lý do
    else Đủ điều kiện
        opt Cổng 4 chưa có lượt duyệt còn hiệu lực
            FE->>BE: POST /approvals gate 4
            alt Còn mục chưa duyệt hoặc AI đang soạn
                BE-->>FE: 409
                FE-->>A: Lời báo, không khóa
            end
        end
        FE->>BE: POST /bids/:bidId/locks
        alt Tài liệu vừa đổi
            BE-->>FE: 409 approval_required
            FE-->>A: Lời báo, đọc lại dữ liệu
        else Đã khóa
            BE-->>FE: lock, warnings
            FE->>BE: Đọc lại bid và dữ liệu các cổng
            FE-->>A: Đã khóa, phiên bản, cảnh báo
        end
    end
```

## 3. Tải bộ hồ sơ và mở khóa

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as Màn duyệt
    participant BE as Spring Boot

    U->>FE: Tải bộ hồ sơ (chỉ bật khi đang khóa)
    FE->>BE: GET /bids/:bidId/archive
    alt Chưa khóa hoặc nội dung không khớp mã băm
        BE-->>FE: 409 dossier_not_locked hoặc archive_mismatch
        FE-->>U: Lời báo, đọc lại dữ liệu
    else Khớp
        BE-->>FE: File zip
        FE-->>U: ho-so-(mã gói)-v(phiên bản).zip
    end

    Note over U,FE: Từ đây chỉ ADMIN
    U->>FE: Mở khóa, ghi lý do
    alt Lý do trống
        FE-->>U: Yêu cầu ghi lý do
    else Có lý do
        FE->>BE: PATCH /bids/:bidId/locks/:id
        BE-->>FE: Lần khóa đã mở
        FE->>BE: Đọc lại bid và dữ liệu các cổng
    end
```
