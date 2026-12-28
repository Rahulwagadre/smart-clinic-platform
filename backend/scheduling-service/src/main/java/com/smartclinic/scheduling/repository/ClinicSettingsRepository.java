package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.ClinicSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ClinicSettingsRepository extends JpaRepository<ClinicSettings, UUID> {

    Optional<ClinicSettings> findByClinicId(UUID clinicId);
}
