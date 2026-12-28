package com.smartclinic.appointment.service;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SlotCalculatorTest {

    @Test
    void addsTheBufferBetweenSlots() {
        assertThat(starts("09:00", "10:30", null, null, 30, 10)).containsExactly("09:00", "09:40");
    }

    @Test
    void noSlotStartsAtOrRunsIntoTheBreak() {
        assertThat(starts("09:00", "12:00", "10:00", "10:30", 30, 0))
                .containsExactly("09:00", "09:30", "10:30", "11:00", "11:30");
        assertThat(starts("09:00", "12:00", "10:00", "10:30", 45, 0))
                .containsExactly("09:00", "10:30", "11:15");
    }

    @Test
    void stopsAtTheEndOfTheDayWithoutWrappingPastMidnight() {
        assertThat(starts("23:00", "23:59", null, null, 30, 0)).containsExactly("23:00");
    }

    private static List<String> starts(String start, String end, String breakStart, String breakEnd,
                                       int slotMinutes, int bufferMinutes) {
        return SlotCalculator.calculate(LocalTime.parse(start), LocalTime.parse(end),
                        breakStart == null ? null : LocalTime.parse(breakStart),
                        breakEnd == null ? null : LocalTime.parse(breakEnd), slotMinutes, bufferMinutes)
                .stream().map(range -> range.start().toString()).toList();
    }
}
