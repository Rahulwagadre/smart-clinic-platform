package com.smartclinic.billing.repository;

import com.smartclinic.billing.entity.PatientRef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;

/** Named apart from the scheduling bean of the same class name. */
@Repository("billingPatientRefRepository")
public interface PatientRefRepository extends JpaRepository<PatientRef, UUID> {
}
