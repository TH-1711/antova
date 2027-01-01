package vn.antova.aihub.dto;

import jakarta.validation.constraints.Size;

/** Bỏ trống nghĩa là "chấm và cho biết còn thiếu gì". Cắt khoảng trắng trước rồi mới đếm. */
public record ScoreTurnRequest(@Size(max = 1000, message = "Tin nhắn tối đa 1000 ký tự.") String message) {

    public ScoreTurnRequest {
        message = message == null ? "" : message.strip();
    }
}
