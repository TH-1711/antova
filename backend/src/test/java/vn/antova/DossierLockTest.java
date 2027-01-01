package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.dto.DossierLockResponse;
import vn.antova.forecast.service.DossierLockService;

/** Khóa hồ sơ có phiên bản. Chưa có endpoint nên gọi thẳng service. */
class DossierLockTest extends DossierTestSupport {

    @Autowired
    DossierLockService locks;

    @Test
    void khoaMoLaiKhoaThiPhienBanTangVaGiuLichSu() throws Exception {
        var token = register(newEmail());
        var user = userOf(token);
        var bid = bidId(saveBid(token));

        var first = locks.lock(user, bid, "ban 1");
        refused(() -> locks.lock(user, bid, "ban khác"), "dossier_locked");
        var opened = locks.unlock(user, bid, first.id(), "  Sửa giá  ");
        assertThat(opened.unlockReason()).isEqualTo("Sửa giá");
        assertThat(opened.unlockedBy()).isEqualTo(user.userId());
        locks.lock(user, bid, "ban 2");

        var history = locks.history(user, bid);
        assertThat(history).extracting(DossierLockResponse::version).containsExactly(2, 1);
        assertThat(history).extracting(DossierLockResponse::manifest).containsExactly("ban 2", "ban 1");
        assertThat(history.getFirst().unlockedAt()).isNull();
        refused(() -> locks.unlock(user, bid, first.id(), "Lại"), "lock_closed");
    }

    @Test
    void thieuLyDoHoacManifestThiTuChoi() throws Exception {
        var token = register(newEmail());
        var user = userOf(token);
        var bid = bidId(saveBid(token));
        refused(() -> locks.lock(user, bid, " "), "manifest_required");
        var lock = locks.lock(user, bid, "ban 1");

        refused(() -> locks.unlock(user, bid, lock.id(), null), "reason_required");
        refused(() -> locks.unlock(user, bid, lock.id(), "   "), "reason_required");
        refused(() -> locks.unlock(user, bid, lock.id(), "a".repeat(501)), "reason_required");
        assertThat(locks.history(user, bid).getFirst().unlockedAt()).isNull();
    }

    @Test
    void congTyKhacKhongKhoaMoVaXemDuoc() throws Exception {
        var token = register(newEmail());
        var user = userOf(token);
        var bid = bidId(saveBid(token));
        var stranger = userOf(register(newEmail()));
        var lock = locks.lock(user, bid, "ban 1");

        refused(() -> locks.lock(stranger, bid, "x"), "not_found");
        refused(() -> locks.unlock(stranger, bid, lock.id(), "x"), "not_found");
        refused(() -> locks.history(stranger, bid), "not_found");
    }

    private static void refused(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    static UUID bidId(String bidUrl) {
        return UUID.fromString(bidUrl.substring(bidUrl.lastIndexOf('/') + 1));
    }

    /** Đọc phần thân của token, để gọi service với đúng người mà API sẽ thấy. */
    static CurrentUser userOf(String token) {
        var payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        String userId = JsonPath.read(payload, "$.sub");
        String companyId = JsonPath.read(payload, "$.companyId");
        return new CurrentUser(UUID.fromString(userId), UUID.fromString(companyId));
    }
}
