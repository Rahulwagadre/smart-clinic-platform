package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.Doctor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Every query here is limited to the current clinic by the tenant filter. */
public interface DoctorRepository extends JpaRepository<Doctor, UUID> {

    List<Doctor> findAllByOrderByName();

    Optional<Doctor> findByUserId(UUID userId);

    /** Holds every doctor of the clinic, always in the same order so two requests cannot block each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d order by d.id")
    List<Doctor> findAndLockAll();

    /** Holds the doctor until the transaction ends, so two requests cannot create the same slots. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findAndLock(UUID id);
}
