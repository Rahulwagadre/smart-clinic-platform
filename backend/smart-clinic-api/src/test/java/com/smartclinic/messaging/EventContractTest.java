package com.smartclinic.messaging;

import com.smartclinic.patient.event.PatientSaved;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Other services rely on these messages. See backend/event-contracts. */
class EventContractTest {

    private static final LocalDate DATE = LocalDate.of(2030, 1, 7);
    private static final LocalTime NINE = LocalTime.of(9, 0);

    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<Object> events() {
        return Stream.of(
                new AppointmentBooked(id("a1"), id("c1"), id("d1"), "Asha", DATE, NINE),
                new AppointmentCancelled(id("a1"), id("c1"), id("d1"), "Asha", DATE, NINE),
                new AppointmentMoved(id("a1"), id("c1"), id("d2"), id("d1"), "Asha", DATE, LocalTime.of(10, 30)),
                new AppointmentCheckedIn(id("a1"), id("c1"), id("d1"), "Dr Rao", id("b1"), "Asha", DATE, NINE, "Fever"),
                new AppointmentCompleted(id("a1"), id("c1"), id("b1"), "Asha", "9000000002", "Dr Rao", DATE,
                        new BigDecimal("500.50")),
                new PatientSaved(id("b1"), id("c1"), "Asha", "9000000002"));
    }

    @ParameterizedTest
    @MethodSource("events")
    void messageMatchesTheContract(Object event) throws IOException {
        String contract = Files.readString(Path.of("../event-contracts", event.getClass().getSimpleName() + ".json"));

        assertThat(json.readTree(json.writeValueAsString(event))).isEqualTo(json.readTree(contract));
    }

    private static UUID id(String end) {
        return UUID.fromString("00000000-0000-0000-0000-0000000000" + end);
    }
}
