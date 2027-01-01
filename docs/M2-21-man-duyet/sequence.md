# M2-21: Sequence diagram

Vẽ theo mã đã viết. Bài toán và lý do: [solution.md](solution.md). "Lưu thử" là `lib/approvals.ts` trên `localStorage`.

## 1. Mở màn duyệt

```mermaid
sequenceDiagram
    autonumber
    actor U as Người duyệt
    participant FE as DossierApprovalScreen
    participant BE as Spring Boot
    participant L as Lưu thử

    U->>FE: Mở /dossiers/:bidId/approval
    FE->>BE: GET /bids/:bidId
    alt Không có hoặc của công ty khác
        BE-->>FE: 404
        FE-->>U: Lời báo lỗi, nút Tải lại
    else Hợp lệ
        BE-->>FE: Gói, trạng thái khóa
        par Mỗi nguồn tải và báo lỗi riêng
            FE->>BE: GET /bids/:bidId/drafts
        and
            FE->>BE: GET /bids/:bidId/files
        and
            FE->>BE: GET /bids/:bidId/score
            Note over FE,BE: 404 nghĩa là chưa chấm
        and
            FE->>L: list(bidId)
        end
        FE-->>U: Ba cổng, trạng thái chờ, đã duyệt hoặc hết hiệu lực
    end
```

## 2. Duyệt cổng 2, 3, 4

```mermaid
sequenceDiagram
    autonumber
    actor U as Người duyệt
    participant FE as Màn duyệt
    participant BE as Spring Boot
    participant L as Lưu thử

    U->>FE: Duyệt đội agent (cổng 2)
    FE->>L: approve(bidId, 2, dấu kế hoạch)
    Note over L: Bỏ luôn lượt khóa cổng 4 cũ

    U->>FE: Duyệt hoặc đánh dấu cần sửa (cổng 3)
    FE->>BE: PATCH /drafts/:id
    alt Bản nháp chưa soạn xong
        BE-->>FE: 409 draft_not_ready
        FE-->>U: Báo lỗi, giữ ghi chú
    else Đã lưu
        BE-->>FE: Trạng thái mới
        FE->>L: revoke(bidId, 4) nếu đang khóa
        alt Không bỏ được khóa
            FE-->>U: Báo đã lưu bản nháp, nhắc mở khóa
        end
    end

    U->>FE: Duyệt cả bộ và khóa (cổng 4)
    alt Cổng 2 hoặc một mục chưa duyệt
        FE-->>U: Nút khóa bị tắt, liệt kê lý do
    else Đủ điều kiện
        FE->>L: approve(bidId, 4, dấu bản nháp và file)
        alt Trình duyệt chặn lưu
            L-->>FE: Lỗi
            FE-->>U: Không lưu được lượt duyệt
        else Đã lưu
            FE->>BE: Tải lại toàn bộ dữ liệu
            FE-->>U: Đã khóa thử
        end
    end
```

## 3. Tải bộ hồ sơ

```mermaid
sequenceDiagram
    autonumber
    actor U as Người duyệt
    participant FE as downloadPackage
    participant BE as Spring Boot
    participant L as Lưu thử

    U->>FE: Tải bộ hồ sơ
    FE->>BE: Đọc lại bid, drafts, files
    opt Gói chưa nộp
        FE->>BE: GET /bids/:bidId/score
        FE->>L: list(bidId)
        alt Tài liệu đã đổi
            FE-->>U: Lượt khóa hết hiệu lực, không tải
        end
    end
    loop Từng file đính kèm
        FE->>BE: GET /bids/:bidId/files/:id/content
        alt Một file lỗi
            BE-->>FE: Lỗi
            FE-->>U: Nêu tên file, không tạo zip
        else Đủ
            BE-->>FE: Nội dung
        end
    end
    FE-->>U: ho-so-(mã gói).zip
```
