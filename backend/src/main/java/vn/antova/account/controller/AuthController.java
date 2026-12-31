package vn.antova.account.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.account.dto.AuthResponse;
import vn.antova.account.dto.LoginRequest;
import vn.antova.account.dto.RegisterRequest;
import vn.antova.account.dto.UserResponse;
import vn.antova.account.service.AuthAttemptService;
import vn.antova.account.service.AuthService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ClientAddress;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthAttemptService attemptService;
    private final ClientAddress clientAddress;

    public AuthController(AuthService authService, AuthAttemptService attemptService, ClientAddress clientAddress) {
        this.authService = authService;
        this.attemptService = attemptService;
        this.clientAddress = clientAddress;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        attemptService.takeRegister(clientAddress.of(http));
        return new DataResponse<>(authService.register(request));
    }

    @PostMapping("/login")
    public DataResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        var address = clientAddress.of(http);
        attemptService.takeLogin(request.email(), address);
        return new DataResponse<>(authService.login(request, address));
    }

    /** Đăng xuất trên mọi thiết bị của tài khoản. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Jwt jwt) {
        authService.logout(CurrentUser.from(jwt));
    }

    @GetMapping("/me")
    public DataResponse<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(authService.me(CurrentUser.from(jwt)));
    }
}
