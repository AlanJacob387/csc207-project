package interface_adapter.list_available_events;

/** A formatted event option for the interface. */
public final class EventOption {

    private final String eventId;
    private final String label;

    public EventOption(String eventId, String label) {
        this.eventId = eventId;
        this.label = label;
    }

    public String getEventId() {
        return eventId;
    }

    @Override
    public String toString() {
        return label;
    }
}
