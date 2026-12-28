package com.smartclinic.common.messaging;

import java.time.Instant;
import java.util.UUID;

/** An event from another service. {@code time} is when it happened, not when it arrived. */
public record IncomingEvent(UUID id, String type, UUID clinicId, String payload, Instant time) {
}
