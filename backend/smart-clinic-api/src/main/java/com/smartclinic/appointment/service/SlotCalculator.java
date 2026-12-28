package com.smartclinic.appointment.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Works out the slot times in a doctor's day. Has no database access, so it is easy to test. */
final class SlotCalculator {

    record TimeRange(LocalTime start, LocalTime end) {
    }

    private SlotCalculator() {
    }

    static List<TimeRange> calculate(LocalTime dayStart, LocalTime dayEnd, LocalTime breakStart, LocalTime breakEnd,
                                     int slotMinutes, int bufferMinutes) {
        // Minutes since midnight avoid LocalTime wrapping past 24:00 and looping forever.
        int end = minutes(dayEnd);
        int start = minutes(dayStart);
        List<TimeRange> slots = new ArrayList<>();

        while (start + slotMinutes <= end) {
            boolean overlapsBreak = breakStart != null
                    && start < minutes(breakEnd) && start + slotMinutes > minutes(breakStart);
            if (overlapsBreak) {
                start = minutes(breakEnd);
                continue;
            }
            slots.add(new TimeRange(time(start), time(start + slotMinutes)));
            start += slotMinutes + bufferMinutes;
        }
        return slots;
    }

    private static int minutes(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    private static LocalTime time(int minutes) {
        return LocalTime.of(minutes / 60, minutes % 60);
    }
}
