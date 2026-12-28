package com.smartclinic.identity.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.identity.security.JwtService;
import com.smartclinic.identity.dto.ChangePasswordRequest;
import com.smartclinic.identity.dto.DemoAccountResponse;
import com.smartclinic.identity.dto.LoginRequest;
import com.smartclinic.identity.dto.LoginResponse;
import com.smartclinic.identity.dto.MeResponse;
import com.smartclinic.identity.entity.User;
import com.smartclinic.identity.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    /** The refresh token travels separately because it goes into a cookie, not the response body. */
    public record Session(LoginResponse response, String refreshToken) {
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginLimiter loginLimiter;
    private final boolean demoEnabled;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenService refreshTokenService, LoginLimiter loginLimiter,
                       @Value("${app.demo.enabled}") boolean demoEnabled) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.loginLimiter = loginLimiter;
        this.demoEnabled = demoEnabled;
    }

    @Transactional
    public Session login(LoginRequest request) {
        String email = Emails.normalize(request.getEmail());
        loginLimiter.check(email);
        User user = userRepository.findByEmailAndActiveTrueAndDeletedAtIsNull(email)
                .filter(found -> passwordEncoder.matches(request.getPassword(), found.getPassword()))
                .orElseThrow(() -> {
                    loginLimiter.failed(email);
                    return ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong email or password");
                });
        loginLimiter.succeeded(email);
        return newSession(user);
    }

    /** Empty when the demo is off. The login page shows one button for each account. */
    @Transactional(readOnly = true)
    public List<DemoAccountResponse> demoAccounts() {
        return demoEnabled ? userRepository.findDemoUsers().stream().map(DemoAccountResponse::from).toList() : List.of();
    }

    /** Needs no password. Only the sample logins can be entered this way, and only while the demo is on. */
    @Transactional
    public Session demoLogin(UUID userId) {
        return userRepository.findByIdAndDemoTrue(userId)
                .filter(user -> demoEnabled)
                .map(this::newSession)
                .orElseThrow(() -> ApiException.notFound("Demo account not found"));
    }

    @Transactional(readOnly = true)
    public LoginResponse refresh(String refreshToken) {
        return toResponse(refreshTokenService.findUser(refreshToken));
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    /** Ends every other login of this user, in case someone else knew the old password. */
    @Transactional
    public Session changePassword(ChangePasswordRequest request) {
        User user = currentUser();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "The current password is not correct");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw ApiException.badRequest("SAME_PASSWORD", "Choose a password you have not used here before");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        refreshTokenService.revokeAll(user.getId());
        return newSession(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me() {
        return MeResponse.from(currentUser());
    }

    private User currentUser() {
        return userRepository.findByIdAndActiveTrueAndDeletedAtIsNull(CurrentUser.get().userId())
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Please log in to continue"));
    }

    private Session newSession(User user) {
        return new Session(toResponse(user), refreshTokenService.issue(user));
    }

    private LoginResponse toResponse(User user) {
        String token = jwtService.createToken(
                user.getId(), user.getClinic().getId(), user.getRole(), user.isMustChangePassword());
        return new LoginResponse(token, MeResponse.from(user));
    }
}
