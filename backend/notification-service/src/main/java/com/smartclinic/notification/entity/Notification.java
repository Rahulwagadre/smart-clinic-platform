package com.smartclinic.notification.entity;

import com.smartclinic.common.security.Role;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.time.Instant;
import java.util.UUID;

/** For one user or for everyone with a role. A role shares its list: once one person reads it, it is read. */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @Column(updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private Role role;

    @Column(nullable = false)
    private String text;

    /** The page to open, as a path inside the website. */
    @Column(nullable = false)
    private String link;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant readAt;

    protected Notification() {
    }

    private Notification(UUID userId, Role role, String text, String link, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.role = role;
        this.text = text;
        this.link = link;
        this.createdAt = createdAt;
    }

    public static Notification forUser(UUID userId, String text, String link, Instant createdAt) {
        return new Notification(userId, null, text, link, createdAt);
    }

    public static Notification forRole(Role role, String text, String link, Instant createdAt) {
        return new Notification(null, role, text, link, createdAt);
    }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public String getLink() {
        return link;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
