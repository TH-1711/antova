# M2-27: Màn năng lực công ty (giấy tờ và chỉ số)

Giao diện cho API kho năng lực [M2-31](../M2-31-kho-nang-luc/solution.md). Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

API upload và xác nhận chỉ số đã có, nhưng chưa có màn hình, nên bộ chấm không có số đã xác nhận để so.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Thêm hai mục "Chỉ số chấm hồ sơ" và "File minh chứng" vào `/company` | Giữ một chỗ cho năng lực công ty |
| Chọn chỉ số từ danh sách cố định `METRICS`, không gõ mã | `field` và `unit` phải đúng thứ bộ chấm hiểu |
| Sửa chỉ số thì báo phải xác nhận lại | Backend xóa xác nhận khi sửa |
| Sửa thì gửi lại `missingDocs` đã có | `PUT` thay toàn bộ |
| Xóa file phải xác nhận trước | Không hoàn tác được |

## Sơ đồ giải pháp

```mermaid
flowchart TD
    P["CompanyProfileScreen"] --> K["Nhóm nhập tay"]
    P --> FP["FactsPanel"]
    P --> FI["FilesPanel"]
    FP --> FF["FactForm, FactFields, EvidenceFields"]
    FP --> FT["FactTable"]
    FI --> UF["UploadForm, DownloadButton"]
    FF --> API["factApi"]
    FT --> API
    UF --> FA["fileApi"]
    API --> BE["/api/v1/capabilities/facts"]
    FA --> BE2["/api/v1/capabilities/files"]
```

## Trạng thái một chỉ số

```mermaid
stateDiagram-v2
    [*] --> ChuaXacNhan: thêm chỉ số
    ChuaXacNhan --> DaXacNhan: xác nhận (đã có minh chứng)
    DaXacNhan --> ChuaXacNhan: sửa
    ChuaXacNhan --> ChuaXacNhan: sửa
```

## Danh sách chỉ số

| `field` | Đơn vị | Nhóm |
|---|---|---|
| `contract.similar_value` | VND | Hợp đồng |
| `contract.similar_count` | hợp đồng | Hợp đồng |
| `finance.avg_revenue` | VND | Tài chính |
| `finance.net_worth` | VND | Tài chính |
| `personnel.key_count` | người | Nhân sự |

## Lưu ý

- `METRICS` trong `lib/capabilities.ts` chép tay từ `fields.yaml`. Đổi một bên thì phải sửa bên kia.
- Toàn bộ màn chỉ `ADMIN` vào được, xem [DEP-02](../DEP-02-07-vai-tro-ma-moi/solution.md).
- Lúc commit `dbe4c09` chưa chạy được tsc, ESLint, test, build và chưa mở màn hình.
