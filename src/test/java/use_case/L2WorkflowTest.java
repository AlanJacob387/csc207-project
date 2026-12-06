package use_case;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.RsvpRecord;
import entity.Team;
import entity.User;
import use_case.current_user.CurrentUserInterface;
import use_case.edit_attendance.EditAttendanceDataAccessInterface;
import use_case.edit_attendance.EditAttendanceInputData;
import use_case.edit_attendance.EditAttendanceInteractor;
import use_case.edit_attendance.EditAttendanceOutputBoundary;
import use_case.edit_attendance.EditAttendanceOutputData;
import use_case.rsvp.RsvpDataAccessInterface;
import use_case.rsvp.RsvpInputData;
import use_case.rsvp.RsvpInteractor;
import use_case.rsvp.RsvpOutputBoundary;
import use_case.rsvp.RsvpOutputData;
import use_case.view_attendance_history.AttendanceHistoryRow;
import use_case.view_attendance_history.ViewAttendanceHistoryDataAccessInterface;
import use_case.view_attendance_history.ViewAttendanceHistoryInputData;
import use_case.view_attendance_history.ViewAttendanceHistoryInteractor;
import use_case.view_attendance_history.ViewAttendanceHistoryOutputBoundary;
import use_case.view_attendance_history.ViewAttendanceHistoryOutputData;
import use_case.view_stats.ViewStatsDataAccessInterface;
import use_case.view_stats.ViewStatsInputData;
import use_case.view_stats.ViewStatsInteractor;
import use_case.view_stats.ViewStatsOutputBoundary;
import use_case.view_stats.ViewStatsOutputData;

/** Fast tests using a fake storage port; no Swing or networking. */
public final class L2WorkflowTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-01T12:00:00Z"), ZoneOffset.UTC);
    private static final Clock ATTENDANCE_CLOCK = Clock.fixed(
            Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC);
    private final Team team = new Team("t", "Team", "Basketball", "coach");
    private final Event event = new Event("e", "t", Event.EventType.PRACTICE,
            LocalDateTime.of(2026, 12, 1, 10, 0), "Gym", null);
    private final Current current = new Current();
    private final Fake fake = new Fake();
    private final EditOutput editOutput = new EditOutput();
    private final RsvpOutput rsvpOutput = new RsvpOutput();
    private final HistoryOutput historyOutput = new HistoryOutput();
    private final StatsOutput statsOutput = new StatsOutput();

    public L2WorkflowTest() { team.addPlayer("p"); }

    @Test void editsExistingAttendanceButPreservesNotes() {
        fake.attendance.add(withNotes("two baskets"));
        current.username = "coach";
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK).execute(
                new EditAttendanceInputData("e", "p", AttendanceRecord.Status.ABSENT));
        assertNull(editOutput.error);
        assertEquals(AttendanceRecord.Status.ABSENT, fake.attendance.get(0).getStatus());
        assertEquals("two baskets", fake.attendance.get(0).getStatsNotes());
    }

    @Test void clearingNotesInARecordedAttendanceCorrection() {
        fake.attendance.add(withNotes("Old note"));
        current.username = "coach";
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK).execute(
                new EditAttendanceInputData("e", "p", AttendanceRecord.Status.PRESENT, ""));
        assertNull(editOutput.error);
        assertEquals("", fake.attendance.get(0).getStatsNotes());
    }

    @Test void rejectsNonCoachEdit() {
        fake.attendance.add(withNotes(""));
        current.username = "p";
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK).execute(
                new EditAttendanceInputData("e", "p", AttendanceRecord.Status.ABSENT));
        assertNotNull(editOutput.error);
        assertEquals(AttendanceRecord.Status.PRESENT, fake.attendance.get(0).getStatus());
    }

    @Test void rejectsCancelledEventCorrection() {
        fake.attendance.add(withNotes("Original note"));
        current.username = "coach";
        event.cancel();
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK)
                .execute(new EditAttendanceInputData(
                        "e", "p", AttendanceRecord.Status.ABSENT, "Changed note"));
        assertNotNull(editOutput.error);
        assertTrue(editOutput.error.contains("cancelled"));
        assertEquals(AttendanceRecord.Status.PRESENT, fake.attendance.get(0).getStatus());
        assertEquals("Original note", fake.attendance.get(0).getStatsNotes());
    }

    @Test void playerCanRsvpAndChangeResponse() {
        current.username = "p";
        RsvpInteractor interactor = new RsvpInteractor(fake, rsvpOutput, current, CLOCK);
        interactor.execute(new RsvpInputData("e", RsvpRecord.Response.YES));
        interactor.execute(new RsvpInputData("e", RsvpRecord.Response.NO));
        assertNull(rsvpOutput.error);
        assertEquals(1, fake.responses.size());
        assertEquals(RsvpRecord.Response.NO, fake.responses.get(0).getResponse());
    }

    @Test void playerCannotSubmitLegacyMaybeResponse() {
        current.username = "p";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK).execute(
                new RsvpInputData("e", RsvpRecord.Response.MAYBE));
        assertNotNull(rsvpOutput.error);
        assertTrue(fake.responses.isEmpty());
    }

    @Test void coachCanSeeResponsesForEntireRoster() {
        team.addPlayer("p2");
        fake.responses.add(new RsvpRecord("e", "p", RsvpRecord.Response.MAYBE));
        current.username = "coach";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", null));
        assertNull(rsvpOutput.error);
        assertEquals(List.of(
                new RsvpOutputData.ResponseRow("p", RsvpRecord.Response.MAYBE),
                new RsvpOutputData.ResponseRow("p2", null)), rsvpOutput.data.getResponses());
    }

    @Test void playerCanSeeOnlyTheirOwnSavedResponse() {
        team.addPlayer("p2");
        fake.responses.add(new RsvpRecord("e", "p", RsvpRecord.Response.YES));
        fake.responses.add(new RsvpRecord("e", "p2", RsvpRecord.Response.NO));
        current.username = "p";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", null));
        assertNull(rsvpOutput.error);
        assertEquals(List.of(new RsvpOutputData.ResponseRow("p", RsvpRecord.Response.YES)),
                rsvpOutput.data.getResponses());
    }

    @Test void playerCanSeeThatTheyHaveNotResponded() {
        current.username = "p";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", null));
        assertNull(rsvpOutput.error);
        assertEquals(List.of(new RsvpOutputData.ResponseRow("p", null)),
                rsvpOutput.data.getResponses());
    }

    @Test void playerOutsideTeamCannotReadResponses() {
        fake.responses.add(new RsvpRecord("e", "p", RsvpRecord.Response.YES));
        current.username = "outsider";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", null));
        assertNotNull(rsvpOutput.error);
        assertNull(rsvpOutput.data);
    }

    @Test void coachCannotSubmitPlayerRsvp() {
        current.username = "coach";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", RsvpRecord.Response.YES));
        assertNotNull(rsvpOutput.error);
        assertTrue(fake.responses.isEmpty());
    }

    @Test void savedResponseIsReturnedImmediatelyAfterSubmission() {
        current.username = "p";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", RsvpRecord.Response.NO));
        assertNull(rsvpOutput.error);
        assertEquals(List.of(new RsvpOutputData.ResponseRow("p", RsvpRecord.Response.NO)),
                rsvpOutput.data.getResponses());
    }

    @Test void playerCannotRsvpToPastEvent() {
        current.username = "p";
        final Event earlier = new Event("past", "t", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 10, 1, 10, 0), "Gym", null);
        fake.oldEvent = earlier;
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK).execute(
                new RsvpInputData("past", RsvpRecord.Response.YES));
        assertNotNull(rsvpOutput.error);
        assertTrue(fake.responses.isEmpty());
    }

    @Test void historyDoesNotLeakAnotherPlayerData() {
        fake.attendance.add(withNotes("notes"));
        fake.attendance.add(new AttendanceRecord("e", "other", AttendanceRecord.Status.ABSENT));
        current.username = "p";
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK).execute(
                new ViewAttendanceHistoryInputData());
        assertNull(historyOutput.error);
        assertEquals(1, historyOutput.data.getRows().size());
        assertEquals("notes", historyOutput.data.getRows().get(0).getNotes());
    }

    @Test void historyFetchesEachEventOnlyOncePerExecution() {
        fake.attendance.add(withNotes("First record"));
        fake.attendance.add(withNotes("Second record"));
        current.username = "p";
        final ViewAttendanceHistoryInteractor interactor =
                new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK);
        interactor.execute(new ViewAttendanceHistoryInputData());
        assertNull(historyOutput.error);
        assertEquals(1, fake.eventLookups);
        interactor.execute(new ViewAttendanceHistoryInputData());
        assertEquals(2, fake.eventLookups);
    }

    @Test void statsExcludeExcusedFromDenominator() {
        fake.attendance.add(withNotes(""));
        fake.attendance.add(new AttendanceRecord("e2", "p", AttendanceRecord.Status.EXCUSED));
        current.username = "p";
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertEquals(1.0, statsOutput.data.getAttendanceRate(), 0.0001);
        assertEquals(1, statsOutput.data.getExcused());
    }

    @Test void statsWithOnlyExcusedRecordsHaveZeroRate() {
        fake.attendance.add(new AttendanceRecord("e", "p", AttendanceRecord.Status.EXCUSED));
        current.username = "p";
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertNotNull(statsOutput.data);
        assertEquals(0.0, statsOutput.data.getAttendanceRate(), 0.0001);
        assertEquals(0, statsOutput.data.getPresent());
        assertEquals(0, statsOutput.data.getAbsent());
        assertEquals(1, statsOutput.data.getExcused());
    }

    @Test void cannotCorrectAttendanceThatDoesNotExist() {
        current.username = "coach";
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK).execute(
                new EditAttendanceInputData("e", "p", AttendanceRecord.Status.PRESENT));
        assertNotNull(editOutput.error);
        assertTrue(fake.attendance.isEmpty());
    }

    @Test void cannotCorrectAttendanceForAnOutsider() {
        current.username = "coach";
        fake.attendance.add(new AttendanceRecord("e", "outsider", AttendanceRecord.Status.ABSENT));
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK).execute(
                new EditAttendanceInputData("e", "outsider", AttendanceRecord.Status.PRESENT));
        assertNotNull(editOutput.error);
        assertEquals(AttendanceRecord.Status.ABSENT, fake.attendance.get(0).getStatus());
    }

    @Test void playerCannotRsvpToCancelledEvent() {
        current.username = "p";
        event.cancel();
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", RsvpRecord.Response.YES));
        assertNotNull(rsvpOutput.error);
        assertTrue(fake.responses.isEmpty());
    }

    @Test void outsiderCannotSubmitRsvp() {
        current.username = "outsider";
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK)
                .execute(new RsvpInputData("e", RsvpRecord.Response.YES));
        assertNotNull(rsvpOutput.error);
        assertTrue(fake.responses.isEmpty());
    }

    @Test void coachCannotViewCancelledEventResponses() {
        current.username = "coach";
        event.cancel();
        new RsvpInteractor(fake, rsvpOutput, current, CLOCK).execute(new RsvpInputData("e", null));
        assertNotNull(rsvpOutput.error);
        assertNull(rsvpOutput.data);
    }

    @Test void coachCannotViewPlayerAttendanceHistory() {
        current.username = "coach";
        fake.attendance.add(withNotes("Private player note"));
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK)
                .execute(new ViewAttendanceHistoryInputData());
        assertNotNull(historyOutput.error);
        assertNull(historyOutput.data);
    }

    @Test void attendanceHistorySkipsMissingEvents() {
        current.username = "p";
        fake.attendance.add(withNotes("Existing event"));
        fake.attendance.add(new AttendanceRecord("missing", "p", AttendanceRecord.Status.ABSENT));
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK)
                .execute(new ViewAttendanceHistoryInputData());
        assertNull(historyOutput.error);
        assertEquals(1, historyOutput.data.getRows().size());
    }

    @Test void emptyAttendanceHistoryReturnsEmptyList() {
        current.username = "p";
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK)
                .execute(new ViewAttendanceHistoryInputData());
        assertNull(historyOutput.error);
        assertTrue(historyOutput.data.getRows().isEmpty());
    }

    @Test void statsExcludeOtherPlayersRecords() {
        current.username = "p";
        fake.attendance.add(withNotes(""));
        fake.attendance.add(new AttendanceRecord("e2", "outsider", AttendanceRecord.Status.ABSENT));
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertNotNull(statsOutput.data);
        assertEquals(1, statsOutput.data.getPresent());
        assertEquals(0, statsOutput.data.getAbsent());
        assertEquals(1.0, statsOutput.data.getAttendanceRate(), 0.0001);
    }

    @Test void statsWithMixedStatusesCalculateCorrectRate() {
        current.username = "p";
        fake.attendance.add(withNotes(""));
        fake.attendance.add(new AttendanceRecord("e2", "p", AttendanceRecord.Status.ABSENT));
        fake.attendance.add(new AttendanceRecord("e3", "p", AttendanceRecord.Status.EXCUSED));
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertNotNull(statsOutput.data);
        assertEquals(1, statsOutput.data.getPresent());
        assertEquals(1, statsOutput.data.getAbsent());
        assertEquals(1, statsOutput.data.getExcused());
        assertEquals(0.5, statsOutput.data.getAttendanceRate(), 0.0001);
    }

    @Test void playerWithNoAttendanceHasZeroStats() {
        current.username = "p";
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertNotNull(statsOutput.data);
        assertEquals(0, statsOutput.data.getPresent());
        assertEquals(0, statsOutput.data.getAbsent());
        assertEquals(0, statsOutput.data.getExcused());
        assertEquals(0.0, statsOutput.data.getAttendanceRate(), 0.0001);
    }

    @Test void coachCannotRequestPlayerStats() {
        current.username = "coach";
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK).execute(new ViewStatsInputData());
        assertNull(statsOutput.data);
    }

    @Test void rejectsFutureEventCorrectionWithoutChangingRecord() {
        fake.attendance.add(withNotes("Original note"));
        current.username = "coach";
        new EditAttendanceInteractor(fake, editOutput, current, CLOCK)
                .execute(new EditAttendanceInputData("e", "p", AttendanceRecord.Status.ABSENT, "Changed"));
        assertNotNull(editOutput.error);
        assertTrue(editOutput.error.contains("started"));
        assertEquals(AttendanceRecord.Status.PRESENT, fake.attendance.get(0).getStatus());
        assertEquals("Original note", fake.attendance.get(0).getStatsNotes());
    }

    @Test void permitsCorrectionAtExactEventStart() {
        fake.attendance.add(withNotes("Original note"));
        current.username = "coach";
        final Clock atStart = Clock.fixed(event.getDateTime().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        new EditAttendanceInteractor(fake, editOutput, current, atStart)
                .execute(new EditAttendanceInputData("e", "p", AttendanceRecord.Status.ABSENT));
        assertNull(editOutput.error);
        assertEquals(AttendanceRecord.Status.ABSENT, fake.attendance.get(0).getStatus());
        assertEquals("Original note", fake.attendance.get(0).getStatsNotes());
    }

    @Test void rejectsCorrectionForEventWithoutScheduledTime() {
        fake.attendance.add(withNotes("Original note"));
        current.username = "coach";
        event.setDateTime(null);
        new EditAttendanceInteractor(fake, editOutput, current, ATTENDANCE_CLOCK)
                .execute(new EditAttendanceInputData("e", "p", AttendanceRecord.Status.ABSENT));
        assertNotNull(editOutput.error);
        assertEquals(AttendanceRecord.Status.PRESENT, fake.attendance.get(0).getStatus());
    }

    @Test void historyAndStatsUseTheSameEligibleRecords() {
        current.username = "p";
        fake.attendance.add(withNotes("Present"));
        fake.attendance.add(new AttendanceRecord("e2", "p", AttendanceRecord.Status.ABSENT));
        fake.attendance.add(new AttendanceRecord("e3", "p", AttendanceRecord.Status.EXCUSED));
        final Event cancelled = new Event("cancelled", "t", Event.EventType.GAME,
                LocalDateTime.of(2026, 11, 30, 10, 0), "Gym", "Other team");
        cancelled.cancel();
        fake.extraEvents.put("cancelled", cancelled);
        fake.extraEvents.put("future", new Event("future", "t", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 12, 10, 10, 0), "Gym", null));
        fake.extraEvents.put("undated", new Event("undated", "t", Event.EventType.PRACTICE,
                null, "Gym", null));
        for (String id : List.of("cancelled", "future", "missing", "undated")) {
            fake.attendance.add(new AttendanceRecord(id, "p", AttendanceRecord.Status.ABSENT));
        }
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK)
                .execute(new ViewAttendanceHistoryInputData());
        new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK)
                .execute(new ViewStatsInputData());
        assertNull(historyOutput.error);
        assertNotNull(statsOutput.data);
        assertEquals(List.of("e3", "e2", "e"), historyOutput.data.getRows().stream()
                .map(AttendanceHistoryRow::getEventId).toList());
        assertEquals(1, statsOutput.data.getPresent());
        assertEquals(1, statsOutput.data.getAbsent());
        assertEquals(1, statsOutput.data.getExcused());
        assertEquals(0.5, statsOutput.data.getAttendanceRate(), 0.0001);
        assertEquals(historyOutput.data.getRows().size(), statsOutput.data.getPresent()
                + statsOutput.data.getAbsent() + statsOutput.data.getExcused());
        assertEquals(7, fake.attendance.size(), "Excluded records must remain in storage");
    }

    @Test void cancellingPreviouslyRecordedEventRemovesItFromBothResults() {
        current.username = "p";
        fake.attendance.add(new AttendanceRecord("e", "p", AttendanceRecord.Status.ABSENT));
        final ViewAttendanceHistoryInteractor history =
                new ViewAttendanceHistoryInteractor(fake, historyOutput, current, ATTENDANCE_CLOCK);
        final ViewStatsInteractor stats = new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK);
        history.execute(new ViewAttendanceHistoryInputData());
        stats.execute(new ViewStatsInputData());
        assertNull(historyOutput.error);
        assertEquals(1, historyOutput.data.getRows().size());
        assertEquals(1, statsOutput.data.getAbsent());
        event.cancel();
        history.execute(new ViewAttendanceHistoryInputData());
        stats.execute(new ViewStatsInputData());
        assertNull(historyOutput.error);
        assertTrue(historyOutput.data.getRows().isEmpty());
        assertEquals(0, statsOutput.data.getPresent());
        assertEquals(0, statsOutput.data.getAbsent());
        assertEquals(0, statsOutput.data.getExcused());
        assertEquals(0.0, statsOutput.data.getAttendanceRate(), 0.0001);
        assertEquals(1, fake.attendance.size());
    }

    @Test void futureAttendanceIsExcludedUntilEventStarts() {
        current.username = "p";
        fake.attendance.add(withNotes("Legacy future attendance"));
        final ViewAttendanceHistoryInteractor history =
                new ViewAttendanceHistoryInteractor(fake, historyOutput, current, CLOCK);
        final ViewStatsInteractor stats = new ViewStatsInteractor(fake, statsOutput, current, CLOCK);
        history.execute(new ViewAttendanceHistoryInputData());
        stats.execute(new ViewStatsInputData());
        assertNull(historyOutput.error);
        assertTrue(historyOutput.data.getRows().isEmpty());
        assertEquals(0, statsOutput.data.getPresent());
        final Clock atStart = Clock.fixed(event.getDateTime().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        new ViewAttendanceHistoryInteractor(fake, historyOutput, current, atStart)
                .execute(new ViewAttendanceHistoryInputData());
        new ViewStatsInteractor(fake, statsOutput, current, atStart)
                .execute(new ViewStatsInputData());
        assertNull(historyOutput.error);
        assertEquals(1, historyOutput.data.getRows().size());
        assertEquals(1, statsOutput.data.getPresent());
        assertEquals(1.0, statsOutput.data.getAttendanceRate(), 0.0001);
    }

    @Test void statsFetchesEachEventOnlyOnceIncludingMissingEvents() {
        current.username = "p";
        fake.attendance.add(withNotes("First"));
        fake.attendance.add(withNotes("Second"));
        fake.attendance.add(new AttendanceRecord("missing", "p", AttendanceRecord.Status.ABSENT));
        fake.attendance.add(new AttendanceRecord("missing", "p", AttendanceRecord.Status.ABSENT));
        final ViewStatsInteractor stats = new ViewStatsInteractor(fake, statsOutput, current, ATTENDANCE_CLOCK);
        stats.execute(new ViewStatsInputData());
        assertNotNull(statsOutput.data);
        assertEquals(2, fake.eventLookups);
        assertEquals(2, statsOutput.data.getPresent());
        assertEquals(0, statsOutput.data.getAbsent());
        stats.execute(new ViewStatsInputData());
        assertEquals(4, fake.eventLookups);
    }

    private AttendanceRecord withNotes(String notes) {
        AttendanceRecord record = new AttendanceRecord("e", "p", AttendanceRecord.Status.PRESENT);
        record.setStatsNotes(notes);
        return record;
    }

    private final class Fake implements EditAttendanceDataAccessInterface, RsvpDataAccessInterface,
            ViewAttendanceHistoryDataAccessInterface, ViewStatsDataAccessInterface {
        List<AttendanceRecord> attendance = new ArrayList<>();
        List<RsvpRecord> responses = new ArrayList<>();
        Event oldEvent;
        int eventLookups;
        final java.util.Map<String, Event> extraEvents = new java.util.HashMap<>();
        final Event secondEvent = new Event("e2", "t", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 12, 1, 12, 0), "Gym", null);
        final Event thirdEvent = new Event("e3", "t", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 12, 1, 14, 0), "Gym", null);
        @Override public User get(String username) {
            if ("coach".equals(username)) { return new User("coach", "pw", "Coach", Role.COACH); }
            if ("p".equals(username)) { return new User("p", "pw", "Player", Role.PLAYER); }
            if ("outsider".equals(username)) { return new User("outsider", "pw", "Outsider", Role.PLAYER); }
            return null;
        }
        @Override public Event getEvent(String id) {
            eventLookups++;
            if ("e".equals(id)) { return event; }
            if ("past".equals(id)) { return oldEvent; }
            if ("e2".equals(id)) { return secondEvent; }
            if ("e3".equals(id)) { return thirdEvent; }
            return extraEvents.get(id);
        }
        @Override public Team getTeam(String id) { return "t".equals(id) ? team : null; }
        @Override public AttendanceRecord getAttendanceRecord(String eid, String player) {
            return attendance.stream().filter(r -> r.getEventId().equals(eid)
                    && r.getPlayerUsername().equals(player)).findFirst().orElse(null);
        }
        @Override public void updateAttendanceRecord(AttendanceRecord record) {
            attendance.removeIf(r -> r.getEventId().equals(record.getEventId())
                    && r.getPlayerUsername().equals(record.getPlayerUsername()));
            attendance.add(record);
        }
        @Override public List<AttendanceRecord> getAttendanceForPlayer(String username) {
            return attendance.stream().filter(r -> r.getPlayerUsername().equals(username)).toList();
        }
        @Override public void saveRsvp(RsvpRecord record) {
            responses.removeIf(r -> r.getEventId().equals(record.getEventId())
                    && r.getPlayerUsername().equals(record.getPlayerUsername()));
            responses.add(record);
        }
        @Override public List<RsvpRecord> getRsvpsForEvent(String id) {
            return responses.stream().filter(r -> r.getEventId().equals(id)).toList();
        }
    }

    private static final class Current implements CurrentUserInterface {
        String username = "";
        @Override public String getCurrentUsername() { return username; }
        @Override public void setCurrentUser(User user) { username = user.getUsername(); }
        @Override public void clearCurrentUser() { username = ""; }
        @Override public Role getCurrentRole() {
            if ("coach".equals(username)) { return Role.COACH; }
            if ("p".equals(username) || "outsider".equals(username)) { return Role.PLAYER; }
            return null;
        }
    }
    private static final class EditOutput implements EditAttendanceOutputBoundary {
        String error;
        @Override public void prepareSuccessView(EditAttendanceOutputData data) { error = null; }
        @Override public void prepareFailView(String error) { this.error = error; }
    }
    private static final class RsvpOutput implements RsvpOutputBoundary {
        String error;
        RsvpOutputData data;
        @Override
        public void prepareSuccessView(RsvpOutputData output) {
            error = null;
            data = output;
        }
        @Override public void prepareFailView(String error) { this.error = error; }
    }
    private static final class HistoryOutput implements ViewAttendanceHistoryOutputBoundary {
        String error;
        ViewAttendanceHistoryOutputData data;
        @Override public void prepareSuccessView(ViewAttendanceHistoryOutputData output) {
            error = null;
            data = output;
        }
        @Override public void prepareFailView(String error) { this.error = error; }
    }
    private static final class StatsOutput implements ViewStatsOutputBoundary {
        ViewStatsOutputData data;
        @Override public void prepareSuccessView(ViewStatsOutputData output) { data = output; }
        @Override public void prepareFailView(String error) { data = null; }
    }
}
