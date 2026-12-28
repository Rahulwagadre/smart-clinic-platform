package com.smartclinic.doctor.repository;

import com.smartclinic.doctor.entity.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

/** Every query here is limited to the current clinic by the tenant filter. */
public interface DoctorRepository extends JpaRepository<Doctor, UUID> {

    List<Doctor> findAllByOrderByName();
}
