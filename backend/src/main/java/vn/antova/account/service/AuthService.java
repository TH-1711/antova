package vn.antova.account.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.AuthResponse;
import vn.antova.account.dto.LoginRequest;
import vn.antova.account.dto.RegisterRequest;
import vn.antova.account.dto.UserResponse;
import vn.antova.account.entity.AppUser;
import vn.antova.account.logic.AccountLogic;
import vn.antova.account.logic.AuthAttemptLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.security.TokenIssuer;
import vn.antova.common.security.TokenVersions;
import vn.antova.company.dto.CompanyResponse;
import vn.antova.company.service.CompanyService;

@Service
@Transactional
public class AuthService implements TokenVersions {

    private final AccountLogic accountLogic;
    private final AuthAttemptLogic attemptLogic;
    private final CompanyService companyService;
    private final TokenIssuer tokenIssuer;

    public AuthService(
            AccountLogic accountLogic,
            AuthAttemptLogic attemptLogic,
            CompanyService companyService,
            TokenIssuer tokenIssuer) {
        this.accountLogic = accountLogic;
        this.attemptLogic = attemptLogic;
        this.companyService = companyService;
        this.tokenIssuer = tokenIssuer;
    }

    public AuthResponse register(RegisterRequest request) {
        accountLogic.requireEmailAvailable(request.email());
        var company = companyService.create(request.companyName());
        var user = accountLogic.create(company.id(), request.fullName(), request.email(), request.password());
        return signIn(user, company);
    }

    /** Controller đã lấy một lượt thử ở transaction trước. Sai mật khẩu thì rollback, lượt đó vẫn bị tính. */
    public AuthResponse login(LoginRequest request, String address) {
        var user = accountLogic.authenticate(request.email(), request.password());
        attemptLogic.giveBackLogin(request.email(), address);
        return signIn(user, companyService.get(user.getCompanyId()));
    }

    @Transactional(readOnly = true)
    public UserResponse me(CurrentUser current) {
        var user = accountLogic.get(current.userId());
        return toResponse(user, companyService.get(user.getCompanyId()));
    }

    public void logout(CurrentUser current) {
        accountLogic.revokeTokens(current.userId());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTokenCurrent(UUID userId, int tokenVersion) {
        return accountLogic.isTokenCurrent(userId, tokenVersion);
    }

    private AuthResponse signIn(AppUser user, CompanyResponse company) {
        var token = tokenIssuer.issue(user.getId(), company.id(), user.getTokenVersion());
        return new AuthResponse(token, toResponse(user, company));
    }

    private static UserResponse toResponse(AppUser user, CompanyResponse company) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), company.id(), company.name());
    }
}
