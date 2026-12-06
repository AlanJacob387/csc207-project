package app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.FileAppDataAccessObject;
import entity.RsvpRecord;
import use_case.attendance.AttendanceEventPolicy;

class PresentationDemoTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path folder;

    @Test
    void savesStartedEventsAndUpcomingResponsesWithoutChangingTheOrdinarySeeder() throws Exception {
        final Path file = folder.resolve("presentation.json");
        PresentationDemo.seed(file, CLOCK);
        final FileAppDataAccessObject reopened = new FileAppDataAccessObject(file);
        final LocalDateTime now = LocalDateTime.now(CLOCK);
        assertEquals(45, reopened.getAllEvents().size());
        assertEquals(3, reopened.getAllEvents().stream()
                .filter(event -> AttendanceEventPolicy.isEligible(event, now)).count());
        assertEquals(3, reopened.getAttendanceForPlayer("player1").size());
        assertEquals(2, reopened.getRsvpsForEvent("demo-demo-team-1").size());
        assertTrue(reopened.getRsvpsForEvent("demo-demo-team-1").stream()
                .anyMatch(record -> record.getResponse() == RsvpRecord.Response.NO));
        assertTrue(reopened.getEvent("demo-demo-team-1").getDateTime().isAfter(now));
        assertFalse(reopened.getParentPlayerLinks().isEmpty());
    }

    @Test
    void refusesExistingDestinationWithoutChangingItsContents() throws Exception {
        final Path file = folder.resolve("existing.json");
        Files.writeString(file, "keep existing data");
        assertThrows(IllegalStateException.class, () -> PresentationDemo.seed(file, CLOCK));
        assertEquals("keep existing data", Files.readString(file));
    }
}
