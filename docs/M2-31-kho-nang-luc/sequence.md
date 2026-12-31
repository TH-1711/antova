# M2-31: Sequence diagram kho năng lực

Công ty (`company_id`) luôn lấy từ token.

## Tải giấy tờ

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as CapabilityFileController
    participant S as CapabilityFileService
    participant L as CapabilityFileLogic
    participant DB as PostgreSQL

    U->>C: POST /api/v1/capabilities/files (file)
    alt Hơn giới hạn multipart 10 MB
        C-->>U: 413 file_too_large
    else Nhận được
        C->>S: upload(user, fileName, content)
        S->>L: add(companyId, userId, fileName, content)
        L->>L: kiểm rỗng và dung lượng
        L->>L: bỏ đường dẫn, so đuôi với byte đầu
        L->>DB: đếm file của công ty
        alt Rỗng hoặc sai loại
            L-->>U: 400 file_empty / file_type_not_allowed
        else Đã đủ 100 file
            L-->>U: 409 file_limit
        else Hợp lệ
            L->>DB: insert capability_file
            C-->>U: 201 {id, fileName, contentType, sizeBytes, uploadedAt}
        end
    end
```

## Lưu chỉ số và xác nhận

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as CapabilityFactController
    participant S as CapabilityFactService
    participant L as CapabilityFactLogic
    participant DB as PostgreSQL

    U->>C: POST /facts hoặc PUT /facts/{id}
    C->>C: kiểm dữ liệu (sai thì 400)
    C->>S: create / replace(user, request)
    S->>L: create / replace(companyId, request)
    L->>DB: ghi capability (field, amount), xóa xác nhận cũ
    L->>DB: kiểm fileId thuộc công ty
    alt File của công ty khác hoặc không có
        L-->>U: 404 (hủy cả giao dịch)
    else Hợp lệ
        L->>DB: thay capability_evidence
        S-->>U: chỉ số, confirmed = false
    end

    U->>C: POST /facts/{id}/confirmation
    C->>S: confirm(user, id)
    S->>L: confirm(user, id)
    L->>DB: tìm theo id và companyId
    alt Không có, hoặc mục không phải chỉ số
        L-->>U: 404
    else Chưa có giá trị
        L-->>U: 409 value_required
    else Chưa có minh chứng
        L-->>U: 409 evidence_required
    else Đủ điều kiện
        L->>DB: ghi confirmed_at, confirmed_by
        S-->>U: chỉ số, confirmed = true
    end
```

## Tải về và xóa file

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as CapabilityFileController
    participant L as Service / Logic
    participant DB as PostgreSQL

    U->>C: GET /files/{id}/content
    C->>L: download(user, id)
    L->>DB: tìm theo id và companyId
    alt Không thấy
        L-->>U: 404
    else Thấy
        C-->>U: byte, Content-Disposition attachment, nosniff
    end

    U->>C: DELETE /files/{id}
    C->>L: delete(user, id)
    L->>DB: kiểm file của công ty, kiểm minh chứng
    alt Không thấy
        L-->>U: 404
    else Đang làm minh chứng
        L-->>U: 409 file_in_use
    else Xóa được
        L->>DB: delete capability_file
        C-->>U: 204
    end
```

## Sửa mục qua endpoint cũ

`PUT /api/v1/capabilities/{id}` giữ `field` và minh chứng, xóa xác nhận. Mục là chỉ số mà request không gửi `amount` thì giữ giá trị cũ. `DELETE` cũ xóa luôn minh chứng.
