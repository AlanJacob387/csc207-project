package use_case.attendance;

import java.time.LocalDateTime;

import entity.Event;

/** Shared eligibility rule for attendance recording, history and statistics. */
public final class AttendanceEventPolicy {
    private AttendanceEventPolicy() { }

    /** An event is started at or after its scheduled start time. */
    public static boolean hasStarted(Event event, LocalDateTime now) {
        return event != null && event.getDateTime() != null
                && !event.getDateTime().isAfter(now);
    }

    /** Only existing, started, non-cancelled events count towards attendance. */
    public static boolean isEligible(Event event, LocalDateTime now) {
        return hasStarted(event, now) && !event.isCancelled();
    }
}
