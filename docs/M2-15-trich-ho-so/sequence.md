# M2-15: Sequence diagram trích hồ sơ năng lực

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant F as Màn "Năng lực công ty"
    participant B as Spring Boot
    participant A as ai-service

    U->>F: Bấm "Trích chỉ số" trên một file PDF
    F->>B: POST /capabilities/files/{id}/extractions
    B->>B: Đọc file theo company_id, đóng transaction
    B->>A: POST /v1/documents/pages
    A-->>B: Chữ theo trang, trang không đọc được
    B->>A: POST /v1/company-facts
    A->>A: Cắt giá, gọi mô hình, kiểm câu trích và con số
    A-->>B: facts, dropped
    B-->>F: Đề xuất, chưa lưu gì
    U->>F: "Xem và lưu", sửa nếu cần
    F->>B: POST /capabilities/facts
    U->>F: Xác nhận ở "Chỉ số chấm hồ sơ"
    F->>B: POST /capabilities/facts/{id}/confirmation
```
