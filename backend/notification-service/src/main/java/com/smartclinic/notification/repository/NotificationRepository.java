package com.smartclinic.notification.repository;

import com.smartclinic.common.security.Role;
import com.smartclinic.notification.entity.Notification;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query("select n from Notification n where n.userId = :userId or n.role = :role order by n.createdAt desc")
    List<Notification> findLatest(UUID userId, Role role, Limit limit);

    @Query("select count(n) from Notification n where n.readAt is null and (n.userId = :userId or n.role = :role)")
    long countUnread(UUID userId, Role role);

    @Modifying
    @Query("delete from Notification n where n.clinicId = :clinicId")
    void deleteAllOfClinic(UUID clinicId);

    @Query("select n from Notification n where n.id = :id and (n.userId = :userId or n.role = :role)")
    Optional<Notification> findVisible(UUID id, UUID userId, Role role);
}
