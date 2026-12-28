package com.smartclinic.scheduling.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(schema = "scheduling", name = "clinic_settings")
public class ClinicSettings {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @Column(nullable = false)
    private int slotDurationMinutes = 30;

    @Column(nullable = false)
    private int bufferTimeMinutes = 0;

    @Column(nullable = false)
    private String timezone = "Asia/Kolkata";

    @PrePersist
    void prePersist() {
        id = UUID.randomUUID();
    }

    public void update(int slotDurationMinutes, int bufferTimeMinutes) {
        this.slotDurationMinutes = slotDurationMinutes;
        this.bufferTimeMinutes = bufferTimeMinutes;
    }

    public ZoneId getZone() {
        return ZoneId.of(timezone);
    }

    public int getSlotDurationMinutes() {
        return slotDurationMinutes;
    }

    public int getBufferTimeMinutes() {
        return bufferTimeMinutes;
    }

    public String getTimezone() {
        return timezone;
    }
}
