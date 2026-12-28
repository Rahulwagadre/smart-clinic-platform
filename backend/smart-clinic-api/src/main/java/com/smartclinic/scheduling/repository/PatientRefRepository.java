package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.PatientRef;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientRefRepository extends JpaRepository<PatientRef, UUID> {
}
