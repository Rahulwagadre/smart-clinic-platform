package com.smartclinic.identity.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.JwtService;
import com.smartclinic.identity.dto.ChangePasswordRequest;
import com.smartclinic.identity.dto.LoginRequest;
import com.smartclinic.identity.dto.LoginResponse;
import com.smartclinic.identity.dto.MeResponse;
import com.smartclinic.identity.entity.User;
import com.smartclinic.identity.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** The refresh token travels separately because it goes into a cookie, not the response body. */
    public record Session(LoginResponse response, String refreshToken) {
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public Session login(LoginRequest request) {
        User user = userRepository.findByEmailAndActiveTrueAndDeletedAtIsNull(Emails.normalize(request.getEmail()))
                .filter(found -> passwordEncoder.matches(request.getPassword(), found.getPassword()))
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong email or password"));
        return newSession(user);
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
