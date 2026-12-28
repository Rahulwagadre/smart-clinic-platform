package com.smartclinic.patient.event;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Other services rely on these messages. See backend/event-contracts. */
class EventContractTest {

    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<Object> events() {
        return Stream.of(
                new PatientSaved(id("b1"), id("c1"), "Asha", "9000000002"),
                new VisitCompleted(id("e1"), id("c1"), id("a1")));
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
