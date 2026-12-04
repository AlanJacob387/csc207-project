package use_case.create_team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import entity.Role;
import entity.Team;
import entity.User;

/** Checks who may create a team and which details are accepted. */
class CreateTeamInteractorTest {
    private FakeStore store;
    private RecordingPresenter presenter;
    private CreateTeamInteractor interactor;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        store.users.put("coach1", new User("coach1", "pw", "Coach One", Role.COACH));
        presenter = new RecordingPresenter();
        interactor = new CreateTeamInteractor(store, presenter);
    }

    @Test
    void adminCreatesATeamWithTrimmedDetailsAndNoCoach() {
        interactor.execute(new CreateTeamInputData("admin1", " u12-raptors ", " Raptors ", " Basketball "));

        assertNull(presenter.error);
        final Team saved = store.teams.get("u12-raptors");
        assertEquals("Raptors", saved.getName());
        assertEquals("Basketball", saved.getSport());
        assertNull(saved.getCoachUsername());
        assertTrue(saved.getPlayerUsernames().isEmpty());
        assertEquals("u12-raptors", presenter.success.getTeamId());
        assertEquals("Raptors", presenter.success.getName());
    }

    @Test
    void nonAdminIsRejected() {
        interactor.execute(new CreateTeamInputData("coach1", "t1", "Raptors", "Basketball"));

        assertEquals("Only an admin can create teams.", presenter.error);
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void unknownUserIsRejected() {
        interactor.execute(new CreateTeamInputData("ghost", "t1", "Raptors", "Basketball"));

        assertEquals("Only an admin can create teams.", presenter.error);
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void deactivatedAdminIsRejected() {
        store.users.put("admin1", new User("admin1", "pw", "Ada Admin", Role.ADMIN, false));

        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", "Basketball"));

        assertEquals("Only an admin can create teams.", presenter.error);
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void aTeamIsCreatedNextToTeamsWithOtherIds() {
        store.teams.put("u10", new Team("u10", "Lions", "Soccer", "coach1"));

        interactor.execute(new CreateTeamInputData("admin1", "u12", "Raptors", "Basketball"));

        assertNull(presenter.error);
        assertEquals(2, store.teams.size());
        assertEquals("u12", presenter.success.getTeamId());
    }

    @Test
    void eachMissingDetailIsRejected() {
        interactor.execute(new CreateTeamInputData("admin1", null, "Raptors", "Basketball"));
        assertEquals("Enter a team ID, name and sport.", presenter.error);

        presenter.error = null;
        interactor.execute(new CreateTeamInputData("admin1", "t1", null, "Basketball"));
        assertEquals("Enter a team ID, name and sport.", presenter.error);

        presenter.error = null;
        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", " "));
        assertEquals("Enter a team ID, name and sport.", presenter.error);

        assertTrue(store.teams.isEmpty());
    }

    @Test
    void blankDetailsAreRejected() {
        interactor.execute(new CreateTeamInputData("admin1", "t1", "  ", "Basketball"));

        assertEquals("Enter a team ID, name and sport.", presenter.error);
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void duplicateTeamIdIsRejected() {
        store.teams.put("t1", new Team("t1", "Old Team", "Soccer", "coach1"));

        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", "Basketball"));

        assertEquals("A team with ID \"t1\" already exists.", presenter.error);
        assertEquals("Old Team", store.teams.get("t1").getName());
    }

    @Test
    void teamIdThatDiffersOnlyByCapitalLettersIsRejected() {
        store.teams.put("u12", new Team("u12", "Old Team", "Soccer", "coach1"));

        interactor.execute(new CreateTeamInputData("admin1", "U12", "Raptors", "Basketball"));

        assertEquals("A team with ID \"u12\" already exists.", presenter.error);
        assertEquals(1, store.teams.size());
    }

    @Test
    void teamIdWithASpaceIsRejected() {
        interactor.execute(new CreateTeamInputData("admin1", "u12 raptors", "Raptors", "Basketball"));

        assertEquals("A team ID can only use letters, numbers, - and _ (no spaces), up to 30 characters.",
                presenter.error);
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void teamIdThatIsTooLongIsRejected() {
        interactor.execute(new CreateTeamInputData("admin1", "a".repeat(31), "Raptors", "Basketball"));

        assertTrue(presenter.error.startsWith("A team ID can only use"));
        assertTrue(store.teams.isEmpty());
    }

    @Test
    void nameAndSportHaveLengthLimits() {
        interactor.execute(new CreateTeamInputData("admin1", "t1", "n".repeat(51), "Basketball"));
        assertEquals("A team name can be up to 50 characters.", presenter.error);

        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", "s".repeat(31)));
        assertEquals("A sport can be up to 30 characters.", presenter.error);

        assertTrue(store.teams.isEmpty());
    }

    @Test
    void anotherAdminCreatingTheSameIdFirstIsReportedNotOverwritten() {
        // The store refuses the insert, as it would if another admin saved this ID
        // between the duplicate check and the save.
        store.refuseInsert = true;

        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", "Basketball"));

        assertNull(presenter.success);
        assertEquals("Could not save the team: A team already exists with id t1", presenter.error);
    }

    @Test
    void storageFailureIsReportedInsteadOfSuccess() {
        store.failOnSave = true;

        interactor.execute(new CreateTeamInputData("admin1", "t1", "Raptors", "Basketball"));

        assertNull(presenter.success);
        assertEquals("Could not save the team: disk full", presenter.error);
    }

    private static final class FakeStore implements CreateTeamDataAccessInterface {
        private final Map<String, User> users = new HashMap<>();
        private final Map<String, Team> teams = new HashMap<>();
        private boolean failOnSave;
        private boolean refuseInsert;

        @Override
        public User get(String username) {
            return users.get(username);
        }

        @Override
        public List<Team> getAllTeams() {
            return new ArrayList<>(teams.values());
        }

        @Override
        public void createTeam(Team team) {
            if (failOnSave) {
                throw new UncheckedIOException("disk full", new IOException("disk full"));
            }
            if (refuseInsert || teams.containsKey(team.getTeamId())) {
                throw new IllegalStateException("A team already exists with id " + team.getTeamId());
            }
            teams.put(team.getTeamId(), team);
        }
    }

    private static final class RecordingPresenter implements CreateTeamOutputBoundary {
        private CreateTeamOutputData success;
        private String error;

        @Override
        public void prepareSuccessView(CreateTeamOutputData outputData) {
            success = outputData;
        }

        @Override
        public void prepareFailView(String errorMessage) {
            error = errorMessage;
        }
    }
}
