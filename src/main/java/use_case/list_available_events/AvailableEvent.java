package use_case.list_available_events;

import java.time.LocalDateTime;
import entity.Event;

/** Structured event information returned by the use case. */
public final class AvailableEvent {

    private final String eventId;
    private final LocalDateTime dateTime;
    private final Event.EventType type;
    private final String teamName;
    private final boolean cancelled;

    public AvailableEvent(String eventId, LocalDateTime dateTime,
            Event.EventType type, String teamName, boolean cancelled) {
        this.eventId = eventId;
        this.dateTime = dateTime;
        this.type = type;
        this.teamName = teamName;
        this.cancelled = cancelled;
    }

    public String getEventId() {
        return eventId;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public Event.EventType getType() {
        return type;
    }

    public String getTeamName() {
        return teamName;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}
