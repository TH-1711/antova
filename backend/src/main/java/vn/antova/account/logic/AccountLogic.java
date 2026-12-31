package vn.antova.account.logic;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.entity.AppUser;
import vn.antova.account.repo.AppUserRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AccountLogic {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final AppUserRepo appUserRepo;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AccountLogic(AppUserRepo appUserRepo, PasswordEncoder passwordEncoder) {
        this.appUserRepo = appUserRepo;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("không-ai-dùng-mật-khẩu-này");
    }

    public void requireEmailAvailable(String email) {
        if (appUserRepo.existsByEmail(normalize(email))) {
            throw new ApiException(HttpStatus.CONFLICT, "email_taken", "Email này đã được đăng ký.");
        }
    }

    public AppUser create(UUID companyId, String fullName, String email, String password) {
        // BCrypt chỉ nhận 72 byte, mà một chữ có dấu chiếm 2 đến 3 byte.
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "password_too_long", "Mật khẩu quá dài.");
        }
        return appUserRepo.save(
                new AppUser(companyId, fullName.strip(), normalize(email), passwordEncoder.encode(password)));
    }

    /** Sai email hay sai mật khẩu đều báo giống nhau và tốn thời gian như nhau, để không dò được email. */
    public AppUser authenticate(String email, String password) {
        var user = appUserRepo.findByEmail(normalize(email));
        var hash = user.map(AppUser::getPasswordHash).orElse(dummyHash);
        if (!passwordEncoder.matches(password, hash) || user.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "bad_credentials", "Email hoặc mật khẩu không đúng.");
        }
        return user.get();
    }

    public AppUser get(UUID id) {
        return appUserRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản."));
    }

    public boolean isTokenCurrent(UUID id, int tokenVersion) {
        return appUserRepo.existsByIdAndTokenVersion(id, tokenVersion);
    }

    /** Mọi token đã cấp cho tài khoản này hết dùng được. */
    public void revokeTokens(UUID id) {
        appUserRepo.increaseTokenVersion(id);
    }

    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
