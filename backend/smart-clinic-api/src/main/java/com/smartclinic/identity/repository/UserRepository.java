package com.smartclinic.identity.repository;

import com.smartclinic.common.security.Role;
import com.smartclinic.identity.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Users are looked up by email before the clinic is known, so this table has no automatic tenant filter.
 * Every method that serves one clinic must take the clinic ID.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    Optional<User> findByEmailAndActiveTrueAndDeletedAtIsNull(String email);

    Optional<User> findByIdAndActiveTrueAndDeletedAtIsNull(UUID id);

    List<User> findByClinicIdAndRoleNotAndDeletedAtIsNullOrderByName(UUID clinicId, Role excludedRole);

    Optional<User> findByIdAndClinicIdAndRoleNotAndDeletedAtIsNull(UUID id, UUID clinicId, Role excludedRole);
}
