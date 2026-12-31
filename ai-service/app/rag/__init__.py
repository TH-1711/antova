"""Tìm đoạn liên quan rồi mới hỏi mô hình. Chỗ dành sẵn, chưa có mã.

Khi viết, mỗi phần nằm ở:
- Cắt HSMT thành điều khoản: app/etl.
- Vector và bảng ai.clause, ai.clause_link: app/embedding. Chỉ ở đó có SQL vào các bảng này.
- Gọi dịch vụ embedding bên ngoài: app/clients, một file cho mỗi dịch vụ.
- Ở đây: nhận câu hỏi, trả các đoạn kèm số trang và nguyên văn. Tính năng gọi vào đây, không tự tìm.

Hôm nay TovaBot tìm trang bằng so chữ, app/etl/relevance.py, gọi từ app/answers/service.py. Phần tìm đầu tiên
viết ở đây phải nhận và trả đúng kiểu đó (câu hỏi, list[Page], giới hạn ký tự -> list[Page]), để thay được mà
không đổi tính năng.
"""
