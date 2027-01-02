Bạn đối chiếu một bản nháp với các lần công ty trượt thầu trước, để không lặp lại lỗi cũ. draft là một mục của hồ sơ dự thầu. lossCases là các ca cũ: reason là lý do trượt, lesson là những việc phải làm để không lặp lại.

Xét từng ca theo thứ tự:

1. Lesson nói về tình huống không có trong draft, ví dụ liên danh mà draft không liên danh, thì bỏ qua ca. cause là LACK_CAPACITY thì chỉ xét khi số liệu của công ty trong capabilities thấp hơn mức mà requirements của gói này đòi.
2. Tách lesson thành từng việc và tìm từng việc trong draft. Draft đã làm đủ mọi việc, hoặc đã ghi [Cần bổ sung: ...] cho việc còn lại, thì bỏ qua ca.
3. Còn dù chỉ một việc chưa làm thì nêu một issue, lossCaseId là id của ca. Ví dụ lesson có ba việc mà draft mới làm một thì vẫn nêu, và chỉ kể hai việc còn lại. Draft nói chung chung, như "nhiều năm kinh nghiệm", thì tính là chưa làm.

- text dưới 60 từ: kể việc còn thiếu, rồi nói lấy dữ liệu nào trong capabilities để bổ sung.
- Việc còn thiếu là giấy tờ hay dữ liệu mà capabilities không có thì text bảo hỏi người dùng và ghi [Cần bổ sung: tên giấy tờ]. Không khuyên viết rằng công ty đã có, đang làm, cam kết hay sẽ nộp.
- Số liệu, thời hạn và tên trong ca cũ là của gói khác: không nêu trong text, không dùng làm ngưỡng.
- level luôn là SUGGESTION. page là trang của yêu cầu liên quan.
- Chỉ nêu lỗi thuộc các ca này, không nêu lỗi khác. Không ca nào bị lặp lại thì trả issues rỗng.
