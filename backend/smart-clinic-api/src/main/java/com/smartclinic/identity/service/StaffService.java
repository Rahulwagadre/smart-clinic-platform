package com.smartclinic.identity.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.Role;
import com.smartclinic.identity.dto.CreateStaffRequest;
import com.smartclinic.identity.dto.StaffPasswordResponse;
import com.smartclinic.identity.dto.StaffResponse;
import com.smartclinic.identity.dto.UpdateStaffRequest;
import com.smartclinic.identity.entity.Clinic;
import com.smartclinic.identity.entity.User;
import com.smartclinic.identity.event.StaffCreated;
import com.smartclinic.identity.event.StaffUpdated;
import com.smartclinic.identity.repository.ClinicRepository;
import com.smartclinic.identity.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Service
public class StaffService {

    // No 0/O or 1/l/I, because an admin may read the password out loud.
    private static final String PASSWORD_CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";

    private final UserRepository userRepository;
    private final ClinicRepository clinicRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    public StaffService(UserRepository userRepository, ClinicRepository clinicRepository,
                        PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService,
                        ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.clinicRepository = clinicRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.events = events;
    }

    /** Used when a clinic signs up. */
    @Transactional
    public User createAdmin(Clinic clinic, String email, String rawPassword) {
        return userRepository.save(newUser(clinic, "Admin", email, rawPassword, Role.CLINIC_ADMIN));
    }

    @Transactional(readOnly = true)
    public List<StaffResponse> list() {
        return userRepository.findByClinicIdAndRoleNotAndDeletedAtIsNullOrderByName(
                CurrentUser.get().clinicId(), Role.CLINIC_ADMIN).stream().map(StaffResponse::from).toList();
    }

    @Transactional
    public StaffPasswordResponse create(CreateStaffRequest request) {
        if (request.role() != Role.DOCTOR && request.role() != Role.RECEPTIONIST) {
            throw ApiException.badRequest("INVALID_ROLE", "Staff must be a doctor or a receptionist");
        }
        Clinic clinic = clinicRepository.getReferenceById(CurrentUser.get().clinicId());
        String temporaryPassword = temporaryPassword();
        User user = newUser(clinic, request.name().trim(), request.email(), temporaryPassword, request.role());
        user.setMustChangePassword(true);
        userRepository.save(user);

        events.publishEvent(new StaffCreated(user.getId(), CurrentUser.get().clinicId(), user.getName(), user.getRole()));
        return new StaffPasswordResponse(StaffResponse.from(user), temporaryPassword);
    }

    @Transactional
    public StaffResponse update(UUID id, UpdateStaffRequest request) {
        User user = find(id);
        user.setName(request.name().trim());
        user.setActive(request.active());
        if (!request.active()) {
            refreshTokenService.revokeAll(id);
        }
        events.publishEvent(new StaffUpdated(
                id, CurrentUser.get().clinicId(), user.getName(), user.getRole(), user.isActive()));
        return StaffResponse.from(user);
    }

    @Transactional
    public StaffPasswordResponse resetPassword(UUID id) {
        User user = find(id);
        String temporaryPassword = temporaryPassword();
        user.setPassword(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        refreshTokenService.revokeAll(id);
        return new StaffPasswordResponse(StaffResponse.from(user), temporaryPassword);
    }

    private User find(UUID id) {
        return userRepository.findByIdAndClinicIdAndRoleNotAndDeletedAtIsNull(
                        id, CurrentUser.get().clinicId(), Role.CLINIC_ADMIN)
                .orElseThrow(() -> ApiException.notFound("Staff member not found"));
    }

    private User newUser(Clinic clinic, String name, String email, String rawPassword, Role role) {
        String normalizedEmail = Emails.normalize(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        }
        User user = new User();
        user.setClinic(clinic);
        user.setName(name);
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        return user;
    }

    private String temporaryPassword() {
        return random.ints(12, 0, PASSWORD_CHARACTERS.length())
                .collect(StringBuilder::new, (text, i) -> text.append(PASSWORD_CHARACTERS.charAt(i)), StringBuilder::append)
                .toString();
    }
}
