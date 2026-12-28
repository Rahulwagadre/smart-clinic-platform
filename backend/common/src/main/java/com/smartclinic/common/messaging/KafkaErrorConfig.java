package com.smartclinic.common.messaging;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.util.backoff.FixedBackOff;

/** An event that cannot be handled must not stop the ones behind it, and must not be lost. */
@Configuration
public class KafkaErrorConfig {

    /** After three more tries the event moves to a topic that ends in "-dlt", where a person can look at it. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> kafka, MeterRegistry metrics) {
        // Created here and not at the first failure, because an alert can only see a number that changes.
        Counter deadLetters = Counter.builder("events.dead.letters")
                .description("Events that could not be handled and were set aside").register(metrics);
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafka);
        DefaultErrorHandler handler = new DefaultErrorHandler((message, error) -> {
            recoverer.accept(message, error);
            deadLetters.increment();
        }, new FixedBackOff(1_000, 3));
        // When the database is down nothing is wrong with the event, so wait for the database.
        handler.setBackOffFunction((message, error) -> isDatabaseDown(error)
                ? new FixedBackOff(5_000, FixedBackOff.UNLIMITED_ATTEMPTS) : null);
        return handler;
    }

    private static boolean isDatabaseDown(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof CannotCreateTransactionException || cause instanceof DataAccessResourceFailureException) {
                return true;
            }
        }
        return false;
    }
}
