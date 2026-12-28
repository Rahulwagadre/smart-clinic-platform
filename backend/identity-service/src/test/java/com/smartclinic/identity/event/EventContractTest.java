package com.smartclinic.identity.event;

import com.smartclinic.common.security.Role;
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
                new StaffCreated(id("d1"), id("c1"), "Dr Rao", Role.DOCTOR),
                new StaffUpdated(id("d1"), id("c1"), "Dr Rao", Role.DOCTOR, false));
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
