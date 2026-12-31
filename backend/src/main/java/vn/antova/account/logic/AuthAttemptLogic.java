package vn.antova.account.logic;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.repo.AuthAttemptRepo;
import vn.antova.common.web.ApiException;

/** Mức thử đăng nhập và đăng ký. Khoảng thời gian tính từ lần thử đầu tiên. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AuthAttemptLogic {

    private static final int LIMIT = 5;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final Duration REGISTER_WINDOW = Duration.ofHours(1);

    private final AuthAttemptRepo attemptRepo;
    private final Clock clock;

    public AuthAttemptLogic(AuthAttemptRepo attemptRepo, Clock clock) {
        this.attemptRepo = attemptRepo;
        this.clock = clock;
    }

    /** Lấy lượt trước khi so mật khẩu, để gửi nhiều request cùng lúc cũng không thử được quá mức. */
    public void takeLogin(String email, String address) {
        take(loginKey(email, address), LOGIN_WINDOW, "too_many_logins", "Bạn đã đăng nhập sai quá nhiều lần.");
    }

    /** Đăng nhập đúng thì không tính là một lần sai. */
    public void giveBackLogin(String email, String address) {
        attemptRepo.giveBackOne(loginKey(email, address));
    }

    public void takeRegister(String address) {
        take(hash("register\n" + address), REGISTER_WINDOW, "too_many_registrations", "Bạn đã đăng ký quá nhiều lần.");
    }

    public void deleteExpired() {
        attemptRepo.deleteExpired(clock.instant());
    }

    private void take(String key, Duration window, String code, String reason) {
        var now = clock.instant();
        attemptRepo.restartIfExpired(key, now, now.plus(window));
        attemptRepo.openIfAbsent(key, now.plus(window));
        if (attemptRepo.takeOne(key, LIMIT) == 0) {
            var wait = Duration.between(now, attemptRepo.findExpiresAt(key).orElse(now));
            // Làm tròn lên: báo 1 phút khi chỉ còn vài giây, không báo 0 phút.
            var minutes = Math.max(1, wait.plusSeconds(59).toMinutes());
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, code,
                    "%s Vui lòng thử lại sau %d phút.".formatted(reason, minutes));
        }
    }

    /** Email đứng cuối vì người gửi tự đặt được nội dung của nó. */
    private static String loginKey(String email, String address) {
        return hash("login\n" + address + "\n" + AccountLogic.normalize(email));
    }

    private static String hash(String value) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
