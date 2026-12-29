package vn.antova.account.controller;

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
import vn.antova.account.service.AuthService;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public DataResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return new DataResponse<>(authService.register(request));
    }

    @PostMapping("/login")
    public DataResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return new DataResponse<>(authService.login(request));
    }

    @GetMapping("/me")
    public DataResponse<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return new DataResponse<>(authService.me(CurrentUser.from(jwt)));
    }
}
