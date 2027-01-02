package vn.antova.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * TODO(M2-MAIL): chưa gửi mail thật, người khác trong đội viết phần này. Làm thật thì thay lớp này bằng
 * một TaskMailer gửi qua SMTP hoặc dịch vụ mail, không phải sửa chỗ gọi. Không ghi địa chỉ mail vào log.
 */
@Component
public class LoggingTaskMailer implements TaskMailer {

    private static final Logger LOG = LoggerFactory.getLogger(LoggingTaskMailer.class);

    @Override
    public void taskAssigned(String toEmail, String taskTitle) {
        LOG.warn("[MAIL GIẢ LẬP] Task mới gửi người đại diện phòng: {}", taskTitle);
    }
}
