package com.smartclinic.identity.repository;

import com.smartclinic.identity.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Query("""
            select t from RefreshToken t join fetch t.user u join fetch u.clinic
            where t.tokenHash = :hash and t.expiresAt > :now and u.active = true and u.deletedAt is null""")
    Optional<RefreshToken> findUsable(String hash, Instant now);

    void deleteByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from RefreshToken t where t.user.id = :userId")
    void deleteAllOfUser(UUID userId);

    @Modifying
    @Query("delete from RefreshToken t where t.user.id = :userId and t.expiresAt <= :now")
    void deleteExpiredOfUser(UUID userId, Instant now);
}
