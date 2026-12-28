package com.smartclinic.common;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

/** One calendar month in the clinic's time zone. {@code end} is the first moment of the next month. */
public record MonthRange(Instant start, Instant end) {

    public static MonthRange of(YearMonth month, ZoneId zone) {
        return new MonthRange(month.atDay(1).atStartOfDay(zone).toInstant(),
                month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant());
    }
}
