package use_case.remove_player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import entity.Role;
import entity.Team;
import entity.User;

/** Checks removing a player from a team, and who may do it. */
class RemovePlayerInteractorTest {
    private FakeStore store;
    private RecordingPresenter presenter;
    private RemovePlayerInteractor interactor;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        store.users.put("coach1", new User("coach1", "pw", "Coach One", Role.COACH));
        final Team team = new Team("t1", "Raptors", "Basketball", "coach1");
        team.addPlayer("player1");
        store.teams.put("t1", team);
        presenter = new RecordingPresenter();
        interactor = new RemovePlayerInteractor(store, presenter);
    }

    @Test
    void adminRemovesAPlayer() {
        interactor.execute(new RemovePlayerInputData("admin1", " t1 ", " player1 "));

        assertNull(presenter.error);
        assertTrue(store.teams.get("t1").getPlayerUsernames().isEmpty());
        assertEquals(1, store.saveCount);
        assertEquals("t1", presenter.success.getTeamId());
        assertEquals("player1", presenter.success.getPlayerUsername());
    }

    @Test
    void nonAdminIsRejected() {
        interactor.execute(new RemovePlayerInputData("coach1", "t1", "player1"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(List.of("player1"), store.teams.get("t1").getPlayerUsernames());
    }

    @Test
    void unknownTeamIsRejected() {
        interactor.execute(new RemovePlayerInputData("admin1", "missing", "player1"));

        assertEquals("That team does not exist.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void playerNotOnTheTeamIsRejected() {
        interactor.execute(new RemovePlayerInputData("admin1", "t1", "player2"));

        assertEquals("That player is not on the team.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void deactivatedAdminIsRejected() {
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN, false));

        interactor.execute(new RemovePlayerInputData("admin1", "t1", "player1"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void unknownActingUserIsRejected() {
        interactor.execute(new RemovePlayerInputData("ghost", "t1", "player1"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void missingTeamOrPlayerIsRejected() {
        interactor.execute(new RemovePlayerInputData("admin1", null, "player1"));
        assertEquals("Choose a team and a player.", presenter.error);

        presenter.error = null;
        interactor.execute(new RemovePlayerInputData("admin1", "", "player1"));
        assertEquals("Choose a team and a player.", presenter.error);

        presenter.error = null;
        interactor.execute(new RemovePlayerInputData("admin1", "t1", null));
        assertEquals("Choose a team and a player.", presenter.error);

        assertEquals(0, store.saveCount);
    }

    @Test
    void blankInputIsRejected() {
        interactor.execute(new RemovePlayerInputData("admin1", "t1", " "));

        assertEquals("Choose a team and a player.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void storageFailureIsReportedInsteadOfSuccess() {
        store.failOnSave = true;

        interactor.execute(new RemovePlayerInputData("admin1", "t1", "player1"));

        assertNull(presenter.success);
        assertEquals("Could not save the team: disk full", presenter.error);
    }

    private static final class FakeStore implements RemovePlayerDataAccessInterface {
        private final Map<String, User> users = new HashMap<>();
        private final Map<String, Team> teams = new HashMap<>();
        private int saveCount;
        private boolean failOnSave;

        @Override
        public User get(String username) {
            return users.get(username);
        }

        @Override
        public Team getTeam(String teamId) {
            return teams.get(teamId);
        }

        @Override
        public void saveTeam(Team team) {
            if (failOnSave) {
                throw new UncheckedIOException("disk full", new IOException("disk full"));
            }
            teams.put(team.getTeamId(), team);
            saveCount++;
        }
    }

    private static final class RecordingPresenter implements RemovePlayerOutputBoundary {
        private RemovePlayerOutputData success;
        private String error;

        @Override
        public void prepareSuccessView(RemovePlayerOutputData outputData) {
            success = outputData;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            error = errorMessage;
        }
    }
}
