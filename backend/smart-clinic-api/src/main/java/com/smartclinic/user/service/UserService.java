package com.smartclinic.user.service;

import com.smartclinic.clinic.entity.Clinic;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.JwtService;
import com.smartclinic.common.security.Role;
import com.smartclinic.user.dto.LoginRequest;
import com.smartclinic.user.dto.LoginResponse;
import com.smartclinic.user.dto.MeResponse;
import com.smartclinic.user.entity.User;
import com.smartclinic.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public User createAdminUser(Clinic clinic, String email, String rawPassword) {
        String normalizedEmail = normalize(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        }

        User user = new User();
        user.setClinic(clinic);
        user.setName("Admin");
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(Role.CLINIC_ADMIN);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmailAndDeletedAtIsNull(normalize(request.getEmail()))
                .filter(found -> passwordEncoder.matches(request.getPassword(), found.getPassword()))
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong email or password"));

        String token = jwtService.createToken(user.getId(), user.getClinic().getId(), user.getRole());
        return new LoginResponse(token, MeResponse.from(user));
    }

    @Transactional(readOnly = true)
    public MeResponse me() {
        return userRepository.findByIdAndDeletedAtIsNull(CurrentUser.get().userId())
                .map(MeResponse::from)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Please log in to continue"));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
