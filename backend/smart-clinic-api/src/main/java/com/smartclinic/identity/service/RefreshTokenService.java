package com.smartclinic.identity.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.identity.entity.RefreshToken;
import com.smartclinic.identity.entity.User;
import com.smartclinic.identity.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final Duration ttl;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repository, @Value("${app.refresh-token.ttl}") Duration ttl) {
        this.repository = repository;
        this.ttl = ttl;
    }

    /** Returns the raw token. It is only ever sent to the browser, inside an HttpOnly cookie. */
    @Transactional
    public String issue(User user) {
        repository.deleteExpiredOfUser(user.getId(), Instant.now());
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repository.save(new RefreshToken(user, hash(rawToken), Instant.now().plus(ttl)));
        return rawToken;
    }

    @Transactional(readOnly = true)
    public User findUser(String rawToken) {
        return repository.findUsable(hash(rawToken), Instant.now())
                .map(RefreshToken::getUser)
                .orElseThrow(() -> ApiException.unauthorized("SESSION_ENDED", "Please log in again"));
    }

    @Transactional
    public void revoke(String rawToken) {
        repository.deleteByTokenHash(hash(rawToken));
    }

    @Transactional
    public void revokeAll(UUID userId) {
        repository.deleteAllOfUser(userId);
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
