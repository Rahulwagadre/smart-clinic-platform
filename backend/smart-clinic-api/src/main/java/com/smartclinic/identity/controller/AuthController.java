package com.smartclinic.identity.controller;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.identity.dto.ChangePasswordRequest;
import com.smartclinic.identity.dto.DemoAccountResponse;
import com.smartclinic.identity.dto.DemoLoginRequest;
import com.smartclinic.identity.dto.LoginRequest;
import com.smartclinic.identity.dto.LoginResponse;
import com.smartclinic.identity.dto.MeResponse;
import com.smartclinic.identity.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService authService;
    private final Duration refreshTtl;
    private final boolean secureCookie;

    public AuthController(AuthService authService,
                          @Value("${app.refresh-token.ttl}") Duration refreshTtl,
                          @Value("${app.refresh-token.secure-cookie}") boolean secureCookie) {
        this.authService = authService;
        this.refreshTtl = refreshTtl;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return withCookie(authService.login(request));
    }

    @GetMapping("/auth/demo-accounts")
    public List<DemoAccountResponse> demoAccounts() {
        return authService.demoAccounts();
    }

    @PostMapping("/auth/demo-login")
    public ResponseEntity<LoginResponse> demoLogin(@Valid @RequestBody DemoLoginRequest request) {
        return withCookie(authService.demoLogin(request.userId()));
    }

    @PostMapping("/auth/refresh")
    public LoginResponse refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null) {
            throw ApiException.unauthorized("SESSION_ENDED", "Please log in again");
        }
        return authService.refresh(refreshToken);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken != null) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO))
                .build();
    }

    @PostMapping("/auth/change-password")
    public ResponseEntity<LoginResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return withCookie(authService.changePassword(request));
    }

    @GetMapping("/me")
    public MeResponse me() {
        return authService.me();
    }

    private ResponseEntity<LoginResponse> withCookie(AuthService.Session session) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), refreshTtl))
                .body(session.response());
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
