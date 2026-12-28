package com.smartclinic.identity.service;

import com.smartclinic.common.exception.ApiException;
import org.springframework.stereotype.Component;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stops password guessing: after 10 wrong passwords an email is blocked for 15 minutes. It counts by email,
 * because a client can fake its IP address. Counts live in memory, so they start again after a restart.
 */
@Component
public class LoginLimiter {

    static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_EMAILS = 10_000;

    private record Failures(int count, Instant until) {
    }

    private final Map<String, Failures> failuresByEmail = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginLimiter(Clock clock) {
        this.clock = clock;
    }

    void check(String email) {
        Failures failures = failuresByEmail.get(email);
        if (failures != null && failures.count() >= MAX_FAILURES && failures.until().isAfter(clock.instant())) {
            throw ApiException.tooManyRequests("TOO_MANY_ATTEMPTS", "Too many wrong passwords. Try again in 15 minutes.");
        }
    }

    void failed(String email) {
        Instant now = clock.instant();
        if (failuresByEmail.size() >= MAX_EMAILS) {
            failuresByEmail.values().removeIf(failures -> !failures.until().isAfter(now));
            if (failuresByEmail.size() >= MAX_EMAILS) {
                failuresByEmail.clear();
            }
        }
        failuresByEmail.merge(email, new Failures(1, now.plus(WINDOW)), (old, first) ->
                old.until().isAfter(now) ? new Failures(old.count() + 1, first.until()) : first);
    }

    void succeeded(String email) {
        failuresByEmail.remove(email);
    }
}
