package app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import data_access.FileAppDataAccessObject;
import entity.AttendanceRecord;
import entity.Event;
import entity.RsvpRecord;

/** Isolated local demo with started events, recorded attendance and upcoming RSVPs. */
public final class PresentationDemo {
    private static final String TEAM_ID = "demo-team";
    private static final String VENUE = "55 Harbord Street, Toronto, ON";

    private PresentationDemo() {
    }

    /** Creates a new demo without overwriting an existing store. */
    static void seed(Path destination, Clock clock) throws IOException {
        final Path target = destination.toAbsolutePath();
        if (Files.exists(target)) {
            throw new IllegalStateException("Choose a new presentation file: " + target);
        }
        Files.createDirectories(target.getParent());
        final Path temporary = Files.createTempFile(target.getParent(), "presentation-", ".json");
        try {
            final FileAppDataAccessObject store = new FileAppDataAccessObject(temporary);
            if (!DemoDataSeeder.seedIfEmpty(store, clock)) {
                throw new IllegalStateException("Presentation data could not be initialized.");
            }
            final LocalDate today = LocalDate.now(clock);
            for (int day = 1; day <= 3; day++) {
                final String eventId = "presentation-past-" + day;
                store.saveEvent(new Event(eventId, TEAM_ID, Event.EventType.PRACTICE,
                        today.minusDays(day).atTime(18, 0), VENUE, null));
                final AttendanceRecord first = new AttendanceRecord(eventId, "player1",
                        day == 2 ? AttendanceRecord.Status.ABSENT : AttendanceRecord.Status.PRESENT);
                if (day != 2) {
                    first.setStatsNotes("Strong passing and teamwork.");
                }
                final AttendanceRecord second = new AttendanceRecord(eventId, "player2",
                        AttendanceRecord.Status.PRESENT);
                final AttendanceRecord third = new AttendanceRecord(eventId, "player3",
                        AttendanceRecord.Status.EXCUSED);
                store.saveAttendanceRoster(eventId, List.of(first, second, third));
            }
            store.saveRsvp(new RsvpRecord("demo-demo-team-1", "player1", RsvpRecord.Response.YES));
            store.saveRsvp(new RsvpRecord("demo-demo-team-1", "player2", RsvpRecord.Response.NO));
            // No REPLACE_EXISTING: never replace a user's destination, even if it appears while seeding.
            Files.move(temporary, target);
        }
        finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Seeds or launches the normal application against the explicitly selected local store. */
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: PresentationDemo seed|run path");
        }
        final Path path = Path.of(args[1]);
        if ("seed".equals(args[0])) {
            seed(path, Clock.systemDefaultZone());
            System.out.println("Created local presentation data: " + path.toAbsolutePath());
        }
        else if ("run".equals(args[0])) {
            if (!Files.isRegularFile(path)) {
                throw new IllegalStateException("Run seedPresentation first: " + path);
            }
            SwingUtilities.invokeLater(() -> {
                final JFrame frame = Main.configure(new AppBuilder(new FileAppDataAccessObject(path))).build();
                frame.setVisible(true);
            });
        }
        else {
            throw new IllegalArgumentException("Choose seed or run.");
        }
    }
}
