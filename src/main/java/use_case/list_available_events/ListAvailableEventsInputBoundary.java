package use_case.list_available_events;

/** Selects the purpose of an accessible-event listing. */
public interface ListAvailableEventsInputBoundary {
    enum Mode { ALL, RSVP, ATTENDANCE }

    default void execute() {
        execute(Mode.ALL);
    }

    /** Retains the existing general/RSVP calling convention. */
    default void execute(boolean rsvpOnly) {
        execute(rsvpOnly ? Mode.RSVP : Mode.ALL);
    }

    void execute(Mode mode);
}
