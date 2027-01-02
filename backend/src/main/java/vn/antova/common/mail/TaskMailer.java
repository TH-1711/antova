package vn.antova.common.mail;

/** Gửi mail báo có task mới cho người đại diện phòng nhận. */
public interface TaskMailer {

    void taskAssigned(String toEmail, String taskTitle);
}
