package com.smartclinic.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.Optional;
import java.util.UUID;

/** The signed-in user, read only from the verified token. */
public record CurrentUser(UUID userId, UUID clinicId, Role role) {

    public static Optional<CurrentUser> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                UUID.fromString(jwt.getClaimAsString(TokenClaims.CLINIC_ID)),
                Role.valueOf(jwt.getClaimAsString(TokenClaims.ROLE))));
    }

    public static CurrentUser get() {
        return find().orElseThrow(() -> new IllegalStateException("No signed-in user"));
    }
}
