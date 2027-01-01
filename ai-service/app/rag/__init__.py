"""Tìm đoạn liên quan rồi mới hỏi mô hình. Gói này trống: mã nằm ở các gói dưới đây.

- Cắt HSMT thành điều khoản và đọc dẫn chiếu: app/etl/clauses.py, app/etl/links.py.
- Tìm theo điều khoản, đi theo dẫn chiếu, vector: app/embedding. Chỉ ở đó có SQL vào ai.document, ai.node,
  ai.edge, ai.node_vector và ai.trace.
- Gọi máy chủ vector: app/embedding/embedder.py.
- Trả lời và giải thích: app/answers/by_clause.py.

Mặc định TovaBot vẫn tìm trang bằng so chữ (app/etl/relevance.py). Đặt ANTOVA_TOVABOT_SEARCH=clauses để dùng
cách tìm theo điều khoản.
"""
