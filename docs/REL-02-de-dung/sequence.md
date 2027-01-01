# REL-02: "Dùng dữ liệu mẫu"

Nằm trên trang `/tenders`. Công ty (`company_id`) luôn lấy từ token.

## Khi nào hiện khối hướng dẫn

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as SampleGuide
    participant API as Spring Boot

    U->>FE: Mở Thông tin thầu
    FE->>API: GET /api/v1/bids
    opt Công ty đang theo gói mẫu
        FE->>API: GET /api/v1/bids/{bidId}/files
    end
    alt Tải lỗi
        API-->>FE: lỗi
        FE-->>U: "Chưa kiểm tra được dữ liệu mẫu" kèm nút Tải lại
    else Đang có lần chạy, hoặc lần chạy vừa lỗi
        FE-->>U: Giữ khối, nút đang chạy hoặc lời báo lỗi
    else Chưa theo gói nào
        FE-->>U: Hiện khối
    else Gói mẫu chưa khóa, còn thiếu file mẫu
        FE-->>U: Hiện khối
    else Hồ sơ chỉ có file thật, đã đủ file mẫu, đã khóa, hoặc chỉ theo gói khác
        FE-->>U: Ẩn khối
    end
```

## Chạy chuỗi mẫu

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as useSampleRun
    participant R as runSample (lib)
    participant API as Spring Boot
    participant J as ExtractionJob
    participant AI as FastAPI
    participant DB as Database

    U->>FE: Bấm "Dùng dữ liệu mẫu"
    alt Người này đang có lần chạy
        FE-->>U: Nút vẫn hiện đang chạy, không mở chuỗi thứ hai
    else Chưa có
        FE->>R: runSample(isAdmin)
    end

    R->>API: GET /api/v1/tenders?q=IB2500123582
    alt Không thấy đúng mã
        R-->>FE: lỗi bước "Tìm gói mẫu" (khẩu vị loại, hoặc chưa có gói demo)
    end

    R->>API: GET /api/v1/tenders/{tenderId}/document
    opt Chưa nạp HSMT
        R->>API: PUT /api/v1/tenders/{tenderId}/document
        API->>DB: lưu tender_document
        API->>J: tự tạo lần trích
        J->>AI: POST /v1/requirement-extractions
        AI-->>J: 2 yêu cầu mẫu (mock)
        J->>DB: lưu extraction, requirement
    end

    opt ADMIN
        R->>API: GET /api/v1/capabilities/facts
        alt Chưa có chỉ số nào
            R->>API: GET rồi POST /api/v1/capabilities/files (PDF giả, nếu chưa có)
            R->>API: POST /api/v1/capabilities/facts
            R->>API: POST /api/v1/capabilities/facts/{id}/confirmation
        else Chỉ số mẫu còn nguyên nhưng chưa xác nhận
            R->>API: POST /api/v1/capabilities/facts/{id}/confirmation
        end
    end

    R->>API: GET /api/v1/tenders/{tenderId}/extractions
    opt Không có lần nào đang chạy hoặc đã xong
        R->>API: POST /api/v1/tenders/{tenderId}/extractions
    end

    R->>API: GET /api/v1/tenders/{tenderId}/bids
    opt Chưa theo gói
        R->>API: POST /api/v1/tenders/{tenderId}/bids
        API-->>R: bid SAVED
    end
    opt Bid đang SAVED
        R->>API: PATCH /api/v1/bids/{bidId} {status PREPARING}
    end

    opt Hồ sơ chưa khóa
        R->>API: GET /api/v1/bids/{bidId}/files
        alt Có file nhưng không file nào là file mẫu
            R->>R: không tải gì
        else Còn lại
            loop Mỗi file mẫu còn thiếu tên
                R->>API: POST /api/v1/bids/{bidId}/files
            end
        end
    end

    alt Một bước lỗi
        R-->>FE: SampleError(bước, lời báo)
        FE-->>U: Alert kèm nút Thử lại, bấm lại làm tiếp từ chỗ thiếu
    else Phiên đăng nhập đã đổi
        R-->>FE: dừng, không gọi thêm API
    else Xong, người dùng còn ở trang
        FE-->>U: Mở /tenders/{tenderId}/requirements
    else Xong, người dùng đã rời trang
        FE->>FE: không chuyển màn
    end
```

Người dùng tự xác nhận từng yêu cầu ở màn yêu cầu, xem [M2-12](../M2-12-xac-nhan-yeu-cau/sequence.md).
