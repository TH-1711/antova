# M1-06, M1-08: Khẩu vị, gói bị loại, GO / NO GO

Ghi lại lúc mới có frontend. Khẩu vị đã chuyển lên máy chủ ở [M1-03](../M1-03-loc-cung/solution.md), NO GO ở [M1-06](../M1-06-nhat-ky-go-no-go/solution.md). Luồng chi tiết lúc đó: [sequence.md](sequence.md).

## Bài toán

Công ty cần khai gói nào đáng theo, thấy gói nào bị loại và vì sao, rồi quyết GO hay NO GO. Backend cho phần này (M1-03, M1-04) chưa có.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Toàn bộ phần giả lập nằm trong `lib/matching.ts` | Có API thật chỉ cần thay thân hàm, giữ chữ ký |
| Khẩu vị và NO GO lưu `localStorage` theo `companyId` | Chưa có API |
| Gói thầu vẫn lấy từ API thật, tải hết mọi trang | Lọc và xếp hạng ở trình duyệt cần đủ danh sách |
| GO dùng "Thêm vào dự thầu" đã có | Không tạo luồng mới |
| Bộ lọc và nhóm đang mở nằm trên URL | Tải lại hoặc quay về vẫn giữ nguyên |
| Rời form khẩu vị khi chưa lưu thì hỏi lại | Tránh mất dữ liệu |
| Ghi rõ "Dữ liệu mẫu" trên giao diện | Người dùng không nhầm là xếp hạng thật |

## Sơ đồ giải pháp

```mermaid
flowchart LR
    TP["/taste-profile"] --> M["lib/matching.ts"]
    TL["Danh sách gói"] --> M
    TD["Chi tiết gói"] --> M
    M --> LS[("localStorage")]
    M -->|"GET /tenders"| BE["Spring Boot"]
    TD -->|"GO: tạo bid"| BE
```

## Cách xếp một gói

```mermaid
flowchart TD
    G["Gói thầu"] --> R{"NO GO, sai lĩnh vực, sai địa bàn hoặc ngoài khoảng giá?"}
    R -->|"có"| X["Nhóm bị loại, kèm mọi lý do"]
    R -->|"không"| K{"Đã khai khẩu vị?"}
    K -->|"có"| S["Nhóm phù hợp, có điểm mẫu"]
    K -->|"chưa"| N["Nhóm phù hợp, không điểm"]
```

Điểm mẫu từ 70 đến 100, giá càng gần giữa khoảng càng cao. Không đặt đủ hai đầu giá thì là 80. Đây không phải cách chấm thật.

## Chỗ cần thay khi có API

| Hàm | API dự kiến |
|---|---|
| `tasteApi.get`, `tasteApi.save` | `GET`, `PUT /api/v1/profile` |
| `matchApi.list` | `GET /api/v1/tenders/rejected` và API xếp hạng |
| `noGoApi.has`, `noGoApi.set` | API quyết định NO GO theo `company_id` |

## Giới hạn

- Đổi máy hoặc trình duyệt thì mất khẩu vị và NO GO. Đồng nghiệp cùng công ty không thấy.
- Nhiều gói thì phải tải hết mọi trang mỗi lần lọc.
