
package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import entity.AttendanceRecord;
import entity.RsvpRecord;

/** Shared persistence requirements for the L2 use cases. */
abstract class L2StoreContractTest {

    protected abstract AppDataStore newStore();

    protected abstract void failNextWrite();

    private static AttendanceRecord record(
            String event, String player,
            AttendanceRecord.Status status) {
        return new AttendanceRecord(event, player, status);
    }

    @Test
    void savesEntireRoster() {
        final AppDataStore store = newStore();

        store.saveAttendanceRoster("e1", List.of(
                record("e1", "p1", AttendanceRecord.Status.PRESENT),
                record("e1", "p2", AttendanceRecord.Status.ABSENT)));

        assertEquals(2, store.getAttendanceFor("e1").size());
        assertEquals(AttendanceRecord.Status.PRESENT,
                store.getAttendanceRecord("e1", "p1").getStatus());
        assertEquals(AttendanceRecord.Status.ABSENT,
                store.getAttendanceRecord("e1", "p2").getStatus());
    }

    @Test
    void rosterSavePreservesHistoricalAttendance() {
        final AppDataStore store = newStore();

        store.saveAttendanceRoster("e1", List.of(
                record("e1", "p1", AttendanceRecord.Status.PRESENT),
                record("e1", "p2", AttendanceRecord.Status.ABSENT)));

        store.saveAttendanceRoster("e1", List.of(
                record("e1", "p1", AttendanceRecord.Status.EXCUSED)));

        assertEquals(2, store.getAttendanceFor("e1").size());
        assertEquals(AttendanceRecord.Status.EXCUSED,
                store.getAttendanceRecord("e1", "p1").getStatus());
        assertEquals(AttendanceRecord.Status.ABSENT,
                store.getAttendanceRecord("e1", "p2").getStatus());
    }

    @Test
    void correctsAttendanceAndNotes() {
        final AppDataStore store = newStore();

        store.saveAttendance(record(
                "e1", "p1", AttendanceRecord.Status.PRESENT));

        final AttendanceRecord updated = record(
                "e1", "p1", AttendanceRecord.Status.EXCUSED);
        updated.setStatsNotes("Injury");

        store.updateAttendanceRecord(updated);

        final AttendanceRecord stored =
                store.getAttendanceRecord("e1", "p1");

        assertEquals(AttendanceRecord.Status.EXCUSED,
                stored.getStatus());
        assertEquals("Injury", stored.getStatsNotes());
        assertEquals(1, store.getAttendanceFor("e1").size());

        updated.setStatsNotes("");
        store.updateAttendanceRecord(updated);

        assertEquals("", store.getAttendanceRecord(
                "e1", "p1").getStatsNotes());
    }

    @Test
    void refusesCorrectionOfMissingAttendance() {
        final AppDataStore store = newStore();

        assertThrows(IllegalStateException.class,
                () -> store.updateAttendanceRecord(record(
                        "e1", "p1", AttendanceRecord.Status.PRESENT)));

        assertNull(store.getAttendanceRecord("e1", "p1"));
    }

    @Test
    void playerHistoryExcludesOtherPlayers() {
        final AppDataStore store = newStore();

        store.saveAttendance(record(
                "e1", "p1", AttendanceRecord.Status.PRESENT));
        store.saveAttendance(record(
                "e2", "p1", AttendanceRecord.Status.ABSENT));
        store.saveAttendance(record(
                "e1", "p2", AttendanceRecord.Status.EXCUSED));

        final List<AttendanceRecord> history =
                store.getAttendanceForPlayer("p1");

        assertEquals(2, history.size());
        assertTrue(history.stream().allMatch(
                row -> "p1".equals(row.getPlayerUsername())));
    }

    @Test
    void rsvpCanBeSavedAndChanged() {
        final AppDataStore store = newStore();

        store.saveRsvp(new RsvpRecord(
                "e1", "p1", RsvpRecord.Response.YES));
        store.saveRsvp(new RsvpRecord(
                "e1", "p1", RsvpRecord.Response.NO));
        store.saveRsvp(new RsvpRecord(
                "e1", "p2", RsvpRecord.Response.MAYBE));
        store.saveRsvp(new RsvpRecord(
                "e2", "p1", RsvpRecord.Response.YES));

        final List<RsvpRecord> responses =
                store.getRsvpsForEvent("e1");

        assertEquals(2, responses.size());

        assertTrue(responses.stream().anyMatch(row ->
                "p1".equals(row.getPlayerUsername())
                        && row.getResponse() == RsvpRecord.Response.NO));

        assertTrue(responses.stream().anyMatch(row ->
                "p2".equals(row.getPlayerUsername())
                        && row.getResponse() == RsvpRecord.Response.MAYBE));

        assertTrue(responses.stream().allMatch(
                row -> "e1".equals(row.getEventId())));
    }

    @Test
    void failedRosterSaveChangesNothing() {
        final AppDataStore store = newStore();

        store.saveAttendance(record(
                "e1", "p1", AttendanceRecord.Status.PRESENT));

        failNextWrite();

        assertThrows(RuntimeException.class,
                () -> store.saveAttendanceRoster("e1", List.of(
                        record("e1", "p1",
                                AttendanceRecord.Status.ABSENT),
                        record("e1", "p2",
                                AttendanceRecord.Status.EXCUSED))));

        assertEquals(1, store.getAttendanceFor("e1").size());
        assertEquals(AttendanceRecord.Status.PRESENT,
                store.getAttendanceRecord("e1", "p1").getStatus());
        assertNull(store.getAttendanceRecord("e1", "p2"));
    }

    @Test
    void attendanceRecordsAreIndependentCopies() {
        final AppDataStore store = newStore();

        final AttendanceRecord original = record(
                "e1", "p1", AttendanceRecord.Status.PRESENT);

        store.saveAttendance(original);

        original.setStatus(AttendanceRecord.Status.ABSENT);

        final AttendanceRecord retrieved =
                store.getAttendanceRecord("e1", "p1");

        assertEquals(AttendanceRecord.Status.PRESENT,
                retrieved.getStatus());

        retrieved.setStatus(AttendanceRecord.Status.EXCUSED);

        assertEquals(AttendanceRecord.Status.PRESENT,
                store.getAttendanceRecord("e1", "p1").getStatus());
    }

    @Test
    void rejectsRosterWithWrongEventId() {
        final AppDataStore store = newStore();

        assertThrows(IllegalArgumentException.class,
                () -> store.saveAttendanceRoster("e1", List.of(
                        record("e1", "p1",
                                AttendanceRecord.Status.PRESENT),
                        record("e2", "p2",
                                AttendanceRecord.Status.ABSENT))));

        assertTrue(store.getAttendanceFor("e1").isEmpty());
        assertTrue(store.getAttendanceFor("e2").isEmpty());
    }

    @Test
    void rejectsDuplicatePlayerInRoster() {
        final AppDataStore store = newStore();

        assertThrows(IllegalArgumentException.class,
                () -> store.saveAttendanceRoster("e1", List.of(
                        record("e1", "p1",
                                AttendanceRecord.Status.PRESENT),
                        record("e1", "p1",
                                AttendanceRecord.Status.ABSENT))));

        assertTrue(store.getAttendanceFor("e1").isEmpty());
    }
}
