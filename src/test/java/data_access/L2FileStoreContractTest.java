
package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import entity.AttendanceRecord;
import entity.RsvpRecord;

/** Runs the shared L2 contract against the real JSON file store. */
class L2FileStoreContractTest extends L2StoreContractTest {

    @TempDir
    Path folder;

    private Path file;

    @Override
    protected AppDataStore newStore() {
        file = folder.resolve("app-data.json");
        return new FileAppDataAccessObject(file);
    }

    @Override
    protected void failNextWrite() {
        try {
            Files.deleteIfExists(file);
            Files.createDirectory(file);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Test
    void attendanceAndRsvpSurviveReload() {
        final AppDataStore store = newStore();

        final AttendanceRecord record = new AttendanceRecord(
                "e1", "p1", AttendanceRecord.Status.PRESENT);
        record.setStatsNotes("Two assists");

        store.saveAttendanceRoster("e1", List.of(record));
        store.saveRsvp(new RsvpRecord(
                "e1", "p1", RsvpRecord.Response.YES));

        final AppDataStore reloaded =
                new FileAppDataAccessObject(file);

        assertEquals("Two assists",
                reloaded.getAttendanceRecord("e1", "p1").getStatsNotes());

        assertEquals(AttendanceRecord.Status.PRESENT,
                reloaded.getAttendanceRecord("e1", "p1").getStatus());

        assertEquals(RsvpRecord.Response.YES,
                reloaded.getRsvpsForEvent("e1").get(0).getResponse());
    }

    @Test
    void malformedRsvpDataIsQuarantined() throws IOException {
        file = folder.resolve("app-data.json");

        Files.writeString(file,
                "{\"rsvps\":[{\"eventId\":\"e1\","
                        + "\"playerUsername\":\"p1\","
                        + "\"response\":\"INVALID\"}]}");

        final AppDataStore store =
                new FileAppDataAccessObject(file);

        assertTrue(store.getRsvpsForEvent("e1").isEmpty());
        assertFalse(Files.exists(file));

        try (var files = Files.list(folder)) {
            assertTrue(files.anyMatch(path ->
                    path.getFileName().toString()
                            .startsWith("app-data.json.corrupt-")));
        }
    }
}
