package com.smartclinic.common.messaging;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Shows how many events wait in the {@link Outbox} and for how long. Normally that is under a second, so a growing
 * number is the first sign that Kafka is down. Measured in the background, so that a slow database cannot delay the
 * answer to Prometheus.
 */
@Component
@ConditionalOnProperty("app.outbox.enabled")
public class OutboxMetrics {

    private record Waiting(long events, double oldestSeconds) {
    }

    private final JdbcClient jdbc;
    private volatile Waiting waiting = new Waiting(0, 0);

    public OutboxMetrics(JdbcClient jdbc, MeterRegistry metrics) {
        this.jdbc = jdbc;
        Gauge.builder("outbox.waiting.events", () -> waiting.events())
                .description("Events that were not sent to Kafka yet").register(metrics);
        Gauge.builder("outbox.oldest.event.age", () -> waiting.oldestSeconds()).baseUnit("seconds")
                .description("How long the oldest of them has been waiting").register(metrics);
    }

    @Scheduled(fixedDelayString = "${app.outbox.metrics-interval:10s}")
    void measure() {
        waiting = jdbc.sql("""
                        SELECT count(*) AS events,
                               coalesce(extract(epoch FROM now() - min(created_at)), 0) AS oldest_seconds
                        FROM outbox_events""")
                .query(Waiting.class).single();
    }
}
