package use_case;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.Team;
import entity.User;
import use_case.current_user.CurrentUserInterface;
import use_case.record_attendance.RecordAttendanceDataAccessInterface;
import use_case.record_attendance.RecordAttendanceInputData;
import use_case.record_attendance.RecordAttendanceInteractor;
import use_case.record_attendance.RecordAttendanceOutputBoundary;
import use_case.record_attendance.RecordAttendanceOutputData;
import use_case.record_attendance.RecordAttendanceRosterData;

/** Unit tests do not require Swing, disk, or network. */
public class RecordAttendanceInteractorTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-11-11T12:00:00Z"), ZoneOffset.UTC);
    private final Team team = new Team("team", "A", "Basketball", "coach");
    private final Event event = new Event("event", "team", Event.EventType.PRACTICE,
            LocalDateTime.of(2026, 11, 10, 12, 0), "Gym", null);
    private final User coach = new User("coach", "pw", "Coach", Role.COACH);
    private final Stub current = new Stub();
    private final Output output = new Output();
    private final Fake store = new Fake();
    public RecordAttendanceInteractorTest() { team.addPlayer("player"); }
    private RecordAttendanceInteractor interactor() {
        return new RecordAttendanceInteractor(store, output, current, CLOCK);
    }
    private RecordAttendanceInteractor interactorAt(LocalDateTime time) {
        return new RecordAttendanceInteractor(store, output, current,
                Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }
    private Map<String, AttendanceRecord.Status> status() {
        return Map.of("player", AttendanceRecord.Status.PRESENT);
    }
    @Test void savesWholeRoster() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertEquals(1, store.saved.size());
        assertEquals(AttendanceRecord.Status.PRESENT, store.saved.get(0).getStatus());
        assertNull(output.failure);
    }
    @Test void savesNotesAndReloadsThemForCoach() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("event", status(),
                Map.of("player", "Two assists")));
        assertEquals("Two assists", store.saved.get(0).getStatsNotes());
        interactor().loadRoster("event");
        assertEquals("Two assists", output.roster.getNotes().get("player"));
        interactor().execute(new RecordAttendanceInputData("event", status(),
                Map.of("player", "")));
        assertEquals("", store.saved.get(0).getStatsNotes());
    }
    @Test void statusOnlyCallerPreservesExistingNotes() {
        current.username = "coach";
        final AttendanceRecord existing = new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.ABSENT);
        existing.setStatsNotes("Prior note");
        store.saved = List.of(existing);
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertEquals("Prior note", store.saved.get(0).getStatsNotes());
    }
    @Test void rejectsAnonymousRequest() {
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertTrue(output.failure.contains("Sign in"));
        assertEquals(0, store.saved.size());
    }
    @Test void rejectsOutsiderPlayer() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("event",
                Map.of("intruder", AttendanceRecord.Status.PRESENT)));
        assertNotNull(output.failure);
        assertEquals(0, store.saved.size());
    }
    @Test void rejectsWrongRole() {
        current.username = "player";
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
    }
    @Test void propagatesFailedPersistenceToPresenter() {
        current.username = "coach";
        store.failWrite = true;
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertTrue(output.failure.contains("Could not record"));
    }
    @Test void refusesCancelledEventWhenLoadingRoster() {
        current.username = "coach";
        event.cancel();
        interactor().loadRoster("event");
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("cancelled"));
        assertNull(output.roster);
    }

    @Test void refusesCancelledEventWhenSavingAttendance() {
        current.username = "coach";
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.ABSENT));
        event.cancel();
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("cancelled"));
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
        assertEquals(AttendanceRecord.Status.ABSENT, store.saved.get(0).getStatus());
    }

    @Test void initialAttendanceUsesRosterSave() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNull(output.failure);
        assertEquals(1, store.rosterWrites);
        assertEquals(0, store.singleWrites);
    }

    @Test void singleExistingCorrectionUsesSingleRecordUpdate() {
        current.username = "coach";
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.ABSENT));
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNull(output.failure);
        assertEquals(0, store.rosterWrites);
        assertEquals(1, store.singleWrites);
        assertEquals(AttendanceRecord.Status.PRESENT, store.saved.get(0).getStatus());
    }

    @Test void multipleCorrectionsUseOneRosterSave() {
        current.username = "coach";
        team.addPlayer("player2");
        store.saved = List.of(
                new AttendanceRecord("event", "player", AttendanceRecord.Status.ABSENT),
                new AttendanceRecord("event", "player2", AttendanceRecord.Status.ABSENT));
        interactor().execute(new RecordAttendanceInputData("event", Map.of(
                "player", AttendanceRecord.Status.PRESENT,
                "player2", AttendanceRecord.Status.EXCUSED)));
        assertNull(output.failure);
        assertEquals(1, store.rosterWrites);
        assertEquals(0, store.singleWrites);
        assertEquals(2, store.saved.size());
    }

    @Test void unchangedRosterDoesNotWriteAnything() {
        current.username = "coach";
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.PRESENT));
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNull(output.failure);
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
    }

    @Test void rejectsMissingRosterPlayer() {
        current.username = "coach";
        team.addPlayer("player2");
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
    }

    @Test void rejectsMissingAttendanceStatus() {
        current.username = "coach";
        final Map<String, AttendanceRecord.Status> incomplete = new LinkedHashMap<>();
        incomplete.put("player", null);
        interactor().execute(new RecordAttendanceInputData("event", incomplete));
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("missing"));
        assertEquals(0, store.rosterWrites);
    }

    @Test void rejectsNotesForAnOutsider() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("event", status(),
                Map.of("intruder", "Unauthorized note")));
        assertNotNull(output.failure);
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
    }

    @Test void rejectsUnknownEvent() {
        current.username = "coach";
        interactor().execute(new RecordAttendanceInputData("unknown", status()));
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("Event not found"));
        assertEquals(0, store.rosterWrites);
    }

    @Test void playerCannotLoadCoachRoster() {
        current.username = "player";
        interactor().loadRoster("event");
        assertNotNull(output.failure);
        assertNull(output.roster);
    }

    @Test void newRosterPlayerRequiresBulkSave() {
        current.username = "coach";
        team.addPlayer("player2");
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.PRESENT));
        interactor().execute(new RecordAttendanceInputData("event", Map.of(
                "player", AttendanceRecord.Status.PRESENT,
                "player2", AttendanceRecord.Status.ABSENT)));
        assertNull(output.failure);
        assertEquals(1, store.rosterWrites);
        assertEquals(0, store.singleWrites);
        assertEquals(2, store.saved.size());
    }

    @Test void changingOnlyNotesUsesSingleRecordUpdate() {
        current.username = "coach";
        final AttendanceRecord existing = new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.PRESENT);
        existing.setStatsNotes("Old note");
        store.saved = List.of(existing);
        interactor().execute(new RecordAttendanceInputData("event", status(),
                Map.of("player", "New note")));
        assertNull(output.failure);
        assertEquals(1, store.singleWrites);
        assertEquals(0, store.rosterWrites);
        assertEquals("New note", store.saved.get(0).getStatsNotes());
    }

    @Test void failedSingleCorrectionPreservesExistingAttendance() {
        current.username = "coach";
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.ABSENT));
        store.failWrite = true;
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertEquals(AttendanceRecord.Status.ABSENT, store.saved.get(0).getStatus());
        assertEquals(0, store.singleWrites);
    }

    @Test void refusesFutureEventWhenLoadingRoster() {
        current.username = "coach";
        interactorAt(event.getDateTime().minusSeconds(1)).loadRoster("event");
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("started"));
        assertNull(output.roster);
    }

    @Test void refusesFutureEventWhenRecordingInitialAttendance() {
        current.username = "coach";
        interactorAt(event.getDateTime().minusSeconds(1)).execute(
                new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("started"));
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
        assertTrue(store.saved.isEmpty());
    }

    @Test void refusesFutureEventWhenCorrectingExistingAttendance() {
        current.username = "coach";
        store.saved = List.of(new AttendanceRecord(
                "event", "player", AttendanceRecord.Status.ABSENT));
        interactorAt(event.getDateTime().minusSeconds(1)).execute(
                new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertTrue(output.failure.contains("started"));
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
        assertEquals(AttendanceRecord.Status.ABSENT, store.saved.get(0).getStatus());
    }

    @Test void allowsRosterAndRecordingAtExactEventStart() {
        current.username = "coach";
        final RecordAttendanceInteractor atStart = interactorAt(event.getDateTime());
        atStart.loadRoster("event");
        assertNull(output.failure);
        assertNotNull(output.roster);
        atStart.execute(new RecordAttendanceInputData("event", status()));
        assertNull(output.failure);
        assertEquals(1, store.rosterWrites);
        assertEquals(AttendanceRecord.Status.PRESENT, store.saved.get(0).getStatus());
    }

    @Test void refusesEventWithoutScheduledTime() {
        current.username = "coach";
        event.setDateTime(null);
        interactor().loadRoster("event");
        assertNotNull(output.failure);
        assertNull(output.roster);
        interactor().execute(new RecordAttendanceInputData("event", status()));
        assertNotNull(output.failure);
        assertEquals(0, store.rosterWrites);
        assertEquals(0, store.singleWrites);
    }

    private final class Fake implements RecordAttendanceDataAccessInterface {
        List<AttendanceRecord> saved = List.of();
        boolean failWrite;
        int rosterWrites;
        int singleWrites;
        @Override public User get(String name) {
            return "coach".equals(name) ? coach : new User(name, "pw", name, Role.PLAYER);
        }
        @Override public Event getEvent(String id) { return "event".equals(id) ? event : null; }
        @Override public Team getTeam(String id) { return "team".equals(id) ? team : null; }
        @Override public List<AttendanceRecord> getAttendanceFor(String id) { return saved; }
        @Override public void saveAttendanceRoster(String id, List<AttendanceRecord> records) {
            if (failWrite) { throw new IllegalStateException("test write failure"); }
            rosterWrites++;
            saved = List.copyOf(records);
        }
        @Override public void updateAttendanceRecord(AttendanceRecord record) {
            if (failWrite) { throw new IllegalStateException("test write failure"); }
            singleWrites++;
            final List<AttendanceRecord> updated = new java.util.ArrayList<>(saved);
            updated.removeIf(old -> old.getEventId().equals(record.getEventId())
                    && old.getPlayerUsername().equals(record.getPlayerUsername()));
            updated.add(record);
            saved = List.copyOf(updated);
        }
    }
    private static final class Stub implements CurrentUserInterface {
        String username = "";
        @Override public String getCurrentUsername() { return username; }
        @Override public void setCurrentUser(User user) { username = user.getUsername(); }
        @Override public void clearCurrentUser() { username = ""; }
        @Override public Role getCurrentRole() {
            if ("coach".equals(username)) { return Role.COACH; }
            if ("player".equals(username)) { return Role.PLAYER; }
            return null;
        }
    }
    private static final class Output implements RecordAttendanceOutputBoundary {
        String failure;
        RecordAttendanceRosterData roster;
        @Override public void prepareSuccessView(RecordAttendanceOutputData data) { failure = null; }
        @Override public void prepareRosterView(RecordAttendanceRosterData data) {
            failure = null;
            roster = data;
        }
        @Override public void prepareFailView(String message) { failure = message; }
    }
}
