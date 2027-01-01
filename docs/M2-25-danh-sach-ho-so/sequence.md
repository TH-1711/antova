# M2-25: Danh sách hồ sơ

Đường dẫn: `/dossiers`. Công ty (`company_id`) luôn lấy từ token.

## Mở danh sách

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as DossierListScreen
    participant M as StageMeter (mỗi dòng)
    participant API as Spring Boot
    participant DB as Database

    U->>FE: Mở /dossiers
    Note over FE: ?page không phải số nguyên 1 đến 100000 thì dùng 1
    FE->>API: GET /api/v1/bids?status=&page=1&perPage=10
    alt Token không hợp lệ
        API-->>FE: 401
        FE-->>U: Đăng xuất, về /login
    else Lỗi máy chủ hoặc mất mạng
        API-->>FE: Lỗi
        FE-->>U: Báo lỗi và nút Tải lại
    else Thành công
        API->>DB: Bid của company_id, mới đổi trạng thái trước
        API-->>FE: data và meta
        alt Không có dòng nào và total bằng 0
            FE-->>U: Chưa có hồ sơ, link Thông tin thầu
        else Không có dòng nào và total lớn hơn 0
            FE-->>U: Trang này không có hồ sơ, link Về trang 1
        else Có hồ sơ
            FE-->>U: Bảng hồ sơ
            loop Từng dòng, chạy song song
                M->>API: GET /api/v1/bids/{bidId}/stage
                alt Lỗi hoặc không tìm thấy
                    API-->>M: Lỗi
                    M-->>U: Báo lỗi ở dòng đó, nút Tải lại
                else Thành công
                    API->>DB: Suy giai đoạn theo company_id
                    API-->>M: stage
                    M-->>U: Thanh 7 đoạn và tên giai đoạn
                end
            end
        end
    end
```

## Mở hồ sơ

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant FE as DossierTable
    participant B as DossierBoardScreen

    U->>FE: Bấm Mở hồ sơ
    FE->>B: Chuyển tới /tenders/{tenderId}/dossier
```
