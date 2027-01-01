# M2-27: Sequence diagram màn năng lực

Xử lý phía máy chủ xem [sequence của M2-31](../M2-31-kho-nang-luc/sequence.md).

## Thêm hoặc sửa chỉ số

```mermaid
sequenceDiagram
    autonumber
    actor U as ADMIN
    participant P as FactsPanel
    participant F as FactForm
    participant API as Spring Boot

    U->>P: Mở "Chỉ số chấm hồ sơ"
    par
        P->>API: GET /capabilities/facts
    and
        P->>API: GET /capabilities/files
    end
    U->>P: Bấm Thêm chỉ số hoặc Sửa
    P->>F: mở form
    U->>F: Chọn chỉ số, nhập giá trị, gắn minh chứng, Lưu
    F->>F: đọc số và trang, sai thì báo ngay tại ô
    alt Thêm mới
        F->>API: POST /capabilities/facts
    else Sửa
        F->>API: PUT /capabilities/facts/{id}
    end
    API-->>F: chỉ số, confirmed = false
    F->>P: đóng form và tải lại
```

## Xác nhận

```mermaid
sequenceDiagram
    actor U as ADMIN
    participant T as FactTable
    participant API as Spring Boot

    U->>T: Bấm xác nhận
    T->>API: POST /capabilities/facts/{id}/confirmation
    alt Thiếu minh chứng hoặc giá trị
        API-->>T: 409
        T-->>U: Báo lý do
    else Đủ
        API-->>T: confirmed = true
        T-->>U: Chỉ số dùng được khi chấm
    end
```

## Tải giấy tờ

```mermaid
sequenceDiagram
    actor U as ADMIN
    participant F as UploadForm
    participant P as FilesPanel
    participant API as Spring Boot

    U->>F: Chọn file, tải lên
    F->>API: POST /capabilities/files (FormData)
    API-->>F: 201
    F->>P: đổi key để xóa ô chọn, tải lại danh sách
```
