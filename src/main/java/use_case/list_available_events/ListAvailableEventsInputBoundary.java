package use_case.list_available_events;

public interface ListAvailableEventsInputBoundary {

    default void execute() {
        execute(false);
    }

    void execute(boolean rsvpOnly);
}