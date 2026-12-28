package com.smartclinic.scheduling;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Lets a test decide what "now" is in the clinic. Starts at 08:00 on a Monday in India. */
class TestClock extends Clock {

    static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Kolkata");
    static final LocalDate MONDAY = LocalDate.of(2030, 1, 7);

    private Instant now;

    TestClock() {
        reset();
    }

    void reset() {
        set(MONDAY, "08:00");
    }

    void set(LocalDate date, String time) {
        now = date.atTime(LocalTime.parse(time)).atZone(CLINIC_ZONE).toInstant();
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(now, zone);
    }
}
