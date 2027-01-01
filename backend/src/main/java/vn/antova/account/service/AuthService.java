package vn.antova.account.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.account.dto.AuthResponse;
import vn.antova.account.dto.LoginRequest;
import vn.antova.account.dto.MeResponse;
import vn.antova.account.dto.RegisterRequest;
import vn.antova.account.dto.UserResponse;
import vn.antova.account.entity.AppUser;
import vn.antova.account.entity.Role;
import vn.antova.account.logic.AccountLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.security.TokenIssuer;
import vn.antova.company.dto.CompanyResponse;
import vn.antova.company.service.CompanyService;

@Service
@Transactional
public class AuthService {

    private final AccountLogic accountLogic;
    private final CompanyService companyService;
    private final TokenIssuer tokenIssuer;

    public AuthService(AccountLogic accountLogic, CompanyService companyService, TokenIssuer tokenIssuer) {
        this.accountLogic = accountLogic;
        this.companyService = companyService;
        this.tokenIssuer = tokenIssuer;
    }

    public AuthResponse register(RegisterRequest request) {
        accountLogic.requireEmailAvailable(request.email());
        var role = accountLogic.roleFor(request.inviteCode());
        var company = role == Role.ADMIN
                ? companyService.create(request.companyName())
                : companyService.findByInviteCode(request.inviteCode());
        var user = accountLogic.create(
                company.id(), role, request.fullName(), request.email(), request.password());
        return signIn(user, company);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        var user = accountLogic.authenticate(request.email(), request.password());
        return signIn(user, companyService.get(user.getCompanyId()));
    }

    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser current) {
        var user = accountLogic.get(current.userId());
        var company = companyService.get(user.getCompanyId());
        var inviteCode = user.getRole() == Role.ADMIN ? companyService.inviteCode(company.id()) : null;
        return new MeResponse(user.getId(), user.getFullName(), user.getEmail(), company.id(), company.name(),
                user.getRole(), inviteCode, user.getDepartmentId());
    }

    private AuthResponse signIn(AppUser user, CompanyResponse company) {
        var token = tokenIssuer.issue(user.getId(), company.id(), user.getRole().name());
        return new AuthResponse(token, toResponse(user, company));
    }

    private static UserResponse toResponse(AppUser user, CompanyResponse company) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), company.id(), company.name(),
                user.getRole());
    }
}
