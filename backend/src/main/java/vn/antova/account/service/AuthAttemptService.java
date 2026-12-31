package vn.antova.account.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.logic.AuthAttemptLogic;

/**
 * Controller gọi trước AuthService, thành một transaction riêng. Nhờ vậy lần thử vẫn được đếm khi đăng nhập
 * hay đăng ký báo lỗi và rollback.
 */
@Service
@Transactional
public class AuthAttemptService {

    private final AuthAttemptLogic attemptLogic;

    public AuthAttemptService(AuthAttemptLogic attemptLogic) {
        this.attemptLogic = attemptLogic;
    }

    public void takeLogin(String email, String address) {
        attemptLogic.takeLogin(email, address);
    }

    public void takeRegister(String address) {
        attemptLogic.takeRegister(address);
    }

    public void deleteExpired() {
        attemptLogic.deleteExpired();
    }
}
