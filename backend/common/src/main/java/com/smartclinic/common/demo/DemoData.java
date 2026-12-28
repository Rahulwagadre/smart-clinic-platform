package com.smartclinic.common.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Fills two sample clinics with made-up data, and starts them afresh at every start and every night. Other clinics
 * are not touched. Each service that has a file demo/reset.sql fills its own part, with the same IDs everywhere.
 */
@Configuration
@ConditionalOnProperty("app.demo.enabled")
public class DemoData {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public DemoData(JdbcTemplate jdbc, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    /** Runs just after midnight, because the sample appointments are for "today". */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void reset() throws IOException {
        String script = new ClassPathResource("demo/reset.sql").getContentAsString(StandardCharsets.UTF_8);
        transaction.executeWithoutResult(status -> jdbc.execute(script));
        log.info("Demo clinics are reset");
    }
}
