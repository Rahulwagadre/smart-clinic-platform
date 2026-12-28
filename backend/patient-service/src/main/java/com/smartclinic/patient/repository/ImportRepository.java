package com.smartclinic.patient.repository;

import com.smartclinic.patient.dto.PrescriptionItemDto;
import com.smartclinic.patient.event.PatientImported;
import com.smartclinic.patient.event.VisitImported;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/** Writes complete records with their original IDs and times, and empties a demo clinic. */
@Repository
public class ImportRepository {

    /** Tables that point to others come first. */
    private static final List<String> TABLES = List.of("prescription_items", "visits", "patients");

    private final JdbcClient jdbc;

    public ImportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void add(UUID clinicId, PatientImported patient) {
        jdbc.sql("""
                        INSERT INTO patients (id, clinic_id, name, phone, date_of_birth, gender, allergies, created_by,
                                              created_at, updated_at)
                        VALUES (:id, :clinicId, :name, :phone, :dateOfBirth, :gender, :allergies, :createdBy,
                                :createdAt, :createdAt)
                        ON CONFLICT (id) DO NOTHING""")
                .param("id", patient.id())
                .param("clinicId", clinicId)
                .param("name", patient.name())
                .param("phone", patient.phone())
                .param("dateOfBirth", patient.dateOfBirth())
                .param("gender", patient.gender() == null ? null : patient.gender().name())
                .param("allergies", patient.allergies())
                .param("createdBy", patient.createdBy())
                .param("createdAt", patient.createdAt().atOffset(ZoneOffset.UTC))
                .update();
    }

    public void add(UUID clinicId, VisitImported visit) {
        // The check-in event can have opened an empty visit already. The imported one has the notes.
        jdbc.sql("DELETE FROM visits WHERE appointment_id = :appointmentId AND status = 'OPEN' AND diagnosis IS NULL")
                .param("appointmentId", visit.appointmentId()).update();
        int added = jdbc.sql("""
                        INSERT INTO visits (id, clinic_id, appointment_id, patient_id, doctor_user_id, doctor_name, visit_date,
                                            start_time, reason, temperature_f, blood_pressure, pulse, weight_kg, notes,
                                            diagnosis, status, version, created_at, updated_at)
                        VALUES (:id, :clinicId, :appointmentId, :patientId, :doctorUserId, :doctorName, :date,
                                :startTime, :reason, :temperatureF, :bloodPressure, :pulse, :weightKg, :notes,
                                :diagnosis, :status, 0, :createdAt, :createdAt)
                        ON CONFLICT DO NOTHING""")
                .param("id", visit.id())
                .param("clinicId", clinicId)
                .param("appointmentId", visit.appointmentId())
                .param("patientId", visit.patientId())
                .param("doctorUserId", visit.doctorUserId())
                .param("doctorName", visit.doctorName())
                .param("date", visit.date())
                .param("startTime", visit.startTime())
                .param("reason", visit.reason())
                .param("temperatureF", visit.temperatureF())
                .param("bloodPressure", visit.bloodPressure())
                .param("pulse", visit.pulse())
                .param("weightKg", visit.weightKg())
                .param("notes", visit.notes())
                .param("diagnosis", visit.diagnosis())
                .param("status", visit.status().name())
                .param("createdAt", visit.createdAt().atOffset(ZoneOffset.UTC))
                .update();
        if (added == 0) {
            return;
        }
        int position = 0;
        for (PrescriptionItemDto item : visit.prescription()) {
            jdbc.sql("""
                            INSERT INTO prescription_items (id, clinic_id, visit_id, position, medicine, dose, frequency,
                                                            days, instructions)
                            VALUES (gen_random_uuid(), :clinicId, :visitId, :position, :medicine, :dose, :frequency,
                                    :days, :instructions)""")
                    .param("clinicId", clinicId)
                    .param("visitId", visit.id())
                    .param("position", position++)
                    .param("medicine", item.medicine())
                    .param("dose", item.dose())
                    .param("frequency", item.frequency())
                    .param("days", item.days())
                    .param("instructions", item.instructions())
                    .update();
        }
    }

    public void deleteAllOfClinic(UUID clinicId) {
        for (String table : TABLES) {
            jdbc.sql("DELETE FROM " + table + " WHERE clinic_id = :clinicId").param("clinicId", clinicId).update();
        }
    }
}
