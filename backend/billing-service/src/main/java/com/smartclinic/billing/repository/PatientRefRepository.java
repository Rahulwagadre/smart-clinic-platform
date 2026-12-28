package com.smartclinic.billing.repository;

import com.smartclinic.billing.entity.PatientRef;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PatientRefRepository extends JpaRepository<PatientRef, UUID> {
}
