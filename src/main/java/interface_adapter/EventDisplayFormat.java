package interface_adapter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Shared presentation formatting for L2 event labels and history cells. */
public final class EventDisplayFormat {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern(
            "MMM d, uuuu 'at' h:mm a", Locale.ENGLISH);

    private EventDisplayFormat() { }

    public static String dateTime(LocalDateTime time) {
        return time == null ? "Time not set" : DATE_TIME.format(time);
    }

    public static String eventType(String type) {
        if (type == null) {
            return "Event";
        }
        return switch (type) {
            case "PRACTICE" -> "Practice";
            case "GAME" -> "Game";
            default -> type;
        };
    }
}
