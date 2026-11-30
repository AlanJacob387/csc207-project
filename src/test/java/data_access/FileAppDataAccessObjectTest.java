package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.Team;
import entity.User;
import use_case.accounts.DuplicateUsernameException;

/**
 * Tests the local JSON store: writing, reading, persistence across instances,
 * and the missing-data paths.
 */
class FileAppDataAccessObjectTest {

    @TempDir
    Path tempDir;

    @Test
    void nothingIsWrittenUntilSomethingIsSaved() {
        final Path file = tempDir.resolve("app-data.json");
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);

        assertFalse(Files.exists(file));
        assertNull(dao.get("nobody"));
        assertFalse(dao.existsByName("nobody"));
    }

    @Test
    void savedUserIsReadableAndCreatesMissingFolders() {
        final Path file = tempDir.resolve("nested").resolve("app-data.json");
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);

        dao.save(new User("p1", "pw", "Pat", Role.PLAYER));

        assertTrue(Files.exists(file));
        assertEquals("Pat", dao.get("p1").getDisplayName());
        assertEquals(Role.PLAYER, dao.get("p1").getRole());
        assertTrue(dao.existsByName("p1"));
    }

    @Test
    void dataSurvivesANewInstance() {
        final Path file = tempDir.resolve("app-data.json");
        final FileAppDataAccessObject first = new FileAppDataAccessObject(file);
        first.save(new User("c1", "pw", "Coach One", Role.COACH));
        final Team team = new Team("t1", "Raptors", "Basketball", "c1");
        team.addPlayer("p1");
        first.saveTeam(team);
        first.saveEvent(new Event("e1", "t1", Event.EventType.GAME,
                LocalDateTime.of(2026, 11, 1, 18, 0), "Gym A", "Bears"));
        final AttendanceRecord record = new AttendanceRecord("e1", "p1",
                AttendanceRecord.Status.PRESENT);
        record.setStatsNotes("2 goals");
        first.saveAttendance(record);

        final FileAppDataAccessObject second = new FileAppDataAccessObject(file);

        assertEquals("Coach One", second.get("c1").getDisplayName());
        assertEquals(Role.COACH, second.get("c1").getRole());
        assertEquals("Raptors", second.getTeam("t1").getName());
        assertEquals(1, second.getTeam("t1").getPlayerUsernames().size());
        assertEquals("Bears", second.getEvent("e1").getOpponent());
        assertEquals(Event.EventType.GAME, second.getEvent("e1").getType());
        assertEquals(1, second.getAttendanceFor("e1").size());
        assertEquals("2 goals", second.getAttendanceFor("e1").get(0).getStatsNotes());
    }

    @Test
    void teamExistsOnlyForSavedTeams() {
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(
                tempDir.resolve("app-data.json"));

        assertFalse(dao.teamExists("t1"));
        dao.saveTeam(new Team("t1", "Raptors", "Basketball", "c1"));
        assertTrue(dao.teamExists("t1"));
    }

    @Test
    void savingAttendanceTwiceReplacesTheEarlierRecord() {
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(
                tempDir.resolve("app-data.json"));

        dao.saveAttendance(new AttendanceRecord("e1", "p1", AttendanceRecord.Status.ABSENT));
        dao.saveAttendance(new AttendanceRecord("e1", "p1", AttendanceRecord.Status.PRESENT));

        assertEquals(1, dao.getAttendanceFor("e1").size());
        assertEquals(AttendanceRecord.Status.PRESENT,
                dao.getAttendanceFor("e1").get(0).getStatus());

    }

    @Test
    void anEmptyFileIsTreatedAsAnEmptyStore() throws Exception {
        final Path file = tempDir.resolve("app-data.json");
        Files.writeString(file, "   ");

        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);

        assertNull(dao.get("anyone"));
    }

    @Test
    void allEventsAndTeamsAreListed() {
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(
                tempDir.resolve("app-data.json"));
        dao.saveTeam(new Team("t1", "Raptors", "Basketball", "c1"));
        dao.saveTeam(new Team("t2", "Bears", "Soccer", "c2"));
        dao.saveEvent(new Event("e1", "t1", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 11, 2, 7, 0), "Gym A", null));

        assertEquals(2, dao.getAllTeams().size());
        assertEquals(1, dao.getAllEvents().size());
    }

    @Test
    void everyAccountIsListedWithItsRoleAndStatus() {
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(
                tempDir.resolve("app-data.json"));
        dao.save(new User("c1", "pw", "Coach One", Role.COACH));
        dao.save(new User("p1", "pw", "Pat", Role.PLAYER, false));

        assertEquals(2, dao.getAllUsers().size());
        assertFalse(dao.get("p1").isActive());
        assertTrue(dao.get("c1").isActive());
    }

    @Test
    void creatingAnAccountRefusesAUsernameThatIsAlreadyStored() {
        final Path file = tempDir.resolve("app-data.json");
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);
        dao.save(new User("p1", "pbkdf2$1000$c2FsdA==$aGFzaA==", "Pat", Role.PLAYER));

        final DuplicateUsernameException thrown = assertThrows(DuplicateUsernameException.class,
                () -> dao.createUser(new User("p1", "pbkdf2$1000$c2FsdA==$b3RoZXI=",
                        "Impostor", Role.COACH)));

        assertEquals("p1", thrown.getUsername());
        assertEquals("Pat", dao.get("p1").getDisplayName(),
                "a second create must not replace the first account");
        assertEquals(Role.PLAYER, dao.get("p1").getRole());
    }

    @Test
    void aNewAccountIsCreatedAndSurvivesAReopen() {
        final Path file = tempDir.resolve("app-data.json");
        new FileAppDataAccessObject(file)
                .createUser(new User("p9", "pbkdf2$1000$c2FsdA==$aGFzaA==", "Pat Nine",
                        Role.PLAYER));

        assertEquals("Pat Nine", new FileAppDataAccessObject(file).get("p9").getDisplayName());
    }

    @Test
    void aCorruptFileIsKeptAsideAndTheStoreStartsEmpty() throws IOException {
        final Path file = tempDir.resolve("app-data.json");
        Files.writeString(file, "{\"users\":[{\"username\":\"p1\"");

        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);

        assertNull(dao.get("p1"), "a damaged file must not be guessed at");
        assertFalse(Files.exists(file), "the damaged file is moved beside the store");
        assertNotNull(dao.quarantinedFile());
        assertEquals("{\"users\":[{\"username\":\"p1\"", Files.readString(dao.quarantinedFile()),
                "the original bytes are kept for inspection");
        assertTrue(dao.describe().contains(".corrupt-"), dao.describe());
    }

    @Test
    void aSecondCorruptStartKeepsBothFiles() throws IOException {
        final Path file = tempDir.resolve("app-data.json");
        Files.writeString(file, "not json at all");
        final FileAppDataAccessObject first = new FileAppDataAccessObject(file);
        Files.writeString(file, "still not json");

        final FileAppDataAccessObject second = new FileAppDataAccessObject(file);

        assertNotNull(first.quarantinedFile());
        assertNotNull(second.quarantinedFile());
        assertNotEquals(first.quarantinedFile(), second.quarantinedFile(),
                "a second rescue must not overwrite the first");
        assertEquals("not json at all", Files.readString(first.quarantinedFile()));
        assertEquals("still not json", Files.readString(second.quarantinedFile()));
        assertNull(second.get("anyone"));
    }

    @Test
    void createTeamRefusesAnExistingIdInsteadOfReplacingTheTeam() {
        final Path file = tempDir.resolve("app-data.json");
        final FileAppDataAccessObject dao = new FileAppDataAccessObject(file);
        dao.createTeam(new Team("u12", "Raptors", "Soccer", null));

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> dao.createTeam(new Team("u12", "Lions", "Hockey", null)));

        assertTrue(thrown.getMessage().contains("already exists with id u12"));
        assertEquals("Raptors", new FileAppDataAccessObject(file).getTeam("u12").getName());
    }

    @Test
    void createTeamRefusesAnIdThatDiffersOnlyInCapitalLetters() {
        final FileAppDataAccessObject dao =
                new FileAppDataAccessObject(tempDir.resolve("app-data.json"));
        dao.createTeam(new Team("u12", "Raptors", "Soccer", null));

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> dao.createTeam(new Team("U12", "Lions", "Hockey", null)));

        assertTrue(thrown.getMessage().contains("already exists with id u12"));
        assertNull(dao.getTeam("U12"));
    }

    @Test
    void aTeamWhoseCreationCouldNotBeWrittenIsNotKept() throws IOException {
        final Path blocker = tempDir.resolve("blocker");
        Files.writeString(blocker, "a file, not a folder");
        final FileAppDataAccessObject dao =
                new FileAppDataAccessObject(blocker.resolve("app-data.json"));

        assertThrows(UncheckedIOException.class,
                () -> dao.createTeam(new Team("u12", "Raptors", "Soccer", null)));

        assertNull(dao.getTeam("u12"));
    }

    /**
     * A write that fails has to change nothing. The caller reports the failure,
     * and the change must not reappear on the next write that succeeds - and
     * does succeed - for some unrelated record.
     */
    @Test
    void aFailedWriteLeavesEverySectionAsItWas() throws IOException {
        final Path blocker = tempDir.resolve("blocker");
        Files.writeString(blocker, "a file, not a folder");
        final FileAppDataAccessObject dao =
                new FileAppDataAccessObject(blocker.resolve("app-data.json"));

        assertThrows(UncheckedIOException.class,
                () -> dao.save(new User("p1", "pw", "Pat", Role.PLAYER)));
        assertThrows(UncheckedIOException.class,
                () -> dao.createUser(new User("p2", "pw", "Pat Two", Role.PLAYER)));
        assertThrows(UncheckedIOException.class,
                () -> dao.saveTeam(new Team("t1", "Raptors", "Basketball", "p1")));
        assertThrows(UncheckedIOException.class,
                () -> dao.saveEvent(new Event("e1", "t1", Event.EventType.GAME,
                        LocalDateTime.of(2026, 11, 1, 18, 0), "Gym A", "Bears")));
        assertThrows(UncheckedIOException.class,
                () -> dao.saveAttendance(new AttendanceRecord("e1", "p1",
                        AttendanceRecord.Status.PRESENT)));

        assertNull(dao.get("p1"), "an account that could not be written must not be readable");
        assertFalse(dao.existsByName("p2"), "neither may an account that could not be added");
        assertTrue(dao.getAllUsers().isEmpty());
        assertNull(dao.getTeam("t1"));
        assertTrue(dao.getAllTeams().isEmpty());
        assertNull(dao.getEvent("e1"));
        assertTrue(dao.getAllEvents().isEmpty());
        assertTrue(dao.getAttendanceFor("e1").isEmpty());
    }
}
