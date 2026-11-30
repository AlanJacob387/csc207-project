package use_case.add_player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

/** Checks adding a player to a team, and who may do it. */
class AddPlayerInteractorTest {
    private FakeStore store;
    private RecordingPresenter presenter;
    private AddPlayerInteractor interactor;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        store.users.put("coach1", new User("coach1", "pw", "Coach One", Role.COACH));
        store.users.put("player1", new User("player1", "pw", "Pat Player", Role.PLAYER));
        store.users.put("player2", new User("player2", "pw", "Max Player", Role.PLAYER));
        final Team team = new Team("t1", "Raptors", "Basketball", "coach1");
        team.addPlayer("player1");
        store.teams.put("t1", team);
        presenter = new RecordingPresenter();
        interactor = new AddPlayerInteractor(store, presenter);
    }

    @Test
    void adminAddsAPlayer() {
        interactor.execute(new AddPlayerInputData("admin1", " t1 ", " player2 "));

        assertNull(presenter.error);
        assertEquals(List.of("player1", "player2"), store.teams.get("t1").getPlayerUsernames());
        assertEquals(1, store.saveCount);
        assertEquals("t1", presenter.success.getTeamId());
        assertEquals("player2", presenter.success.getPlayerUsername());
    }

    @Test
    void nonAdminIsRejected() {
        interactor.execute(new AddPlayerInputData("coach1", "t1", "player2"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void unknownTeamIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", "missing", "player2"));

        assertEquals("That team does not exist.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void userWhoIsNotAPlayerIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", "t1", "coach1"));

        assertEquals("That user is not a player.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void playerAlreadyOnTheTeamIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", "t1", "player1"));

        assertEquals("That player is already on the team.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void deactivatedPlayerIsRejected() {
        store.users.put("player2", new User("player2", "pw", "Max Player", Role.PLAYER, false));

        interactor.execute(new AddPlayerInputData("admin1", "t1", "player2"));

        assertEquals("That player account is deactivated.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void deactivatedAdminIsRejected() {
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN, false));

        interactor.execute(new AddPlayerInputData("admin1", "t1", "player2"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void unknownActingUserIsRejected() {
        interactor.execute(new AddPlayerInputData("ghost", "t1", "player2"));

        assertEquals("Only an admin can change a roster.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void unknownPlayerIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", "t1", "ghost"));

        assertEquals("That user is not a player.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void missingTeamOrPlayerIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", null, "player2"));
        assertEquals("Choose a team and a player.", presenter.error);

        presenter.error = null;
        interactor.execute(new AddPlayerInputData("admin1", "t1", null));
        assertEquals("Choose a team and a player.", presenter.error);

        assertEquals(0, store.saveCount);
    }

    @Test
    void blankInputIsRejected() {
        interactor.execute(new AddPlayerInputData("admin1", "", "player2"));

        assertEquals("Choose a team and a player.", presenter.error);
        assertEquals(0, store.saveCount);
    }

    @Test
    void storageFailureIsReportedInsteadOfSuccess() {
        store.failOnSave = true;

        interactor.execute(new AddPlayerInputData("admin1", "t1", "player2"));

        assertNull(presenter.success);
        assertEquals("Could not save the team: disk full", presenter.error);
    }

    private static final class FakeStore implements AddPlayerDataAccessInterface {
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

    private static final class RecordingPresenter implements AddPlayerOutputBoundary {
        private AddPlayerOutputData success;
        private String error;

        @Override
        public void prepareSuccessView(AddPlayerOutputData outputData) {
            success = outputData;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            error = errorMessage;
        }
    }
}
