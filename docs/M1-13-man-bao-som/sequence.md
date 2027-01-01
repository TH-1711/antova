# M1-13: Màn báo sớm

Màn `/bao-som`, gọi `GET /api/v1/early-alerts`. Xem [solution.md](solution.md).

## Mở trang

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant S as EarlyAlertScreen
    participant P as params.ts
    participant Q as useQuery
    participant A as API early-alerts

    U->>S: Mở /bao-som?page=n
    S->>P: pageFrom(n)
    P-->>S: số trang, giá trị sai thì 1
    S->>Q: key early-alerts và số trang
    Q->>A: GET page, perPage=20, kèm token
    Note over S: Lần tải đầu hiện "Đang tải kế hoạch…"
    alt Token hết hiệu lực
        A-->>Q: 401
        Q-->>U: Đăng xuất, về trang đăng nhập
    else Lỗi mạng hoặc máy chủ
        A-->>Q: Lỗi
        S-->>U: Alert và nút Tải lại
    else Có kế hoạch
        A-->>Q: data, meta
        S-->>U: Số kế hoạch, bảng, nhãn mẫu, phân trang
    else data rỗng, total lớn hơn 0
        A-->>Q: data rỗng
        S-->>U: Trang này không còn kế hoạch, nút Về trang đầu
    else total bằng 0
        A-->>Q: data rỗng
        S-->>U: Lý do trống, nút Sửa khẩu vị
    end
```

## Link nguồn của một kế hoạch

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as columns.tsx
    participant P as params.ts
    participant W as Trang nguồn

    C->>P: sourceLinkOf(sourceUrl)
    alt URL http hoặc https hợp lệ
        P-->>C: URL gốc
        C-->>U: Link Xem nguồn
        U->>W: Bấm link, mở tab mới, không gửi referrer
    else Trống, sai dạng hoặc scheme khác
        P-->>C: null
        C-->>U: Không hiện link
    end
```
