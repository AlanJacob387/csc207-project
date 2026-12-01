package view;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import entity.Role;
import entity.Team;
import entity.User;
import interface_adapter.Session;
import interface_adapter.add_player.AddPlayerController;
import interface_adapter.add_player.AddPlayerViewModel;
import interface_adapter.assign_coach.AssignCoachController;
import interface_adapter.assign_coach.AssignCoachViewModel;
import interface_adapter.create_team.CreateTeamController;
import interface_adapter.create_team.CreateTeamViewModel;
import use_case.create_team.CreateTeamInputBoundary;
import interface_adapter.remove_player.RemovePlayerController;
import interface_adapter.remove_player.RemovePlayerViewModel;
import interface_adapter.view_roster.ViewRosterController;
import interface_adapter.view_roster.ViewRosterPresenter;
import interface_adapter.view_roster.ViewRosterViewModel;
import use_case.view_roster.ViewRosterDataAccessInterface;
import use_case.view_roster.ViewRosterInputBoundary;
import use_case.view_roster.ViewRosterInteractor;
import use_case.view_roster.ViewRosterOutputData.Person;
import use_case.view_roster.ViewRosterOutputData.TeamRoster;

/**
 * Tests the Roster page on its own: when it reloads, what the coach dropdown
 * shows, and where messages appear. The admin actions are fakes that do nothing.
 */
class RosterViewTest {

    private static final User ADMIN = new User("admin1", "pw", "Ada Admin", Role.ADMIN);

    private int loads;
    private Session session;
    private ViewRosterViewModel viewModel;
    private AssignCoachViewModel assignCoachViewModel;
    private CreateTeamViewModel createTeamViewModel;
    private RosterView view;

    @BeforeEach
    void setUp() {
        session = new Session();
        viewModel = new ViewRosterViewModel();
        assignCoachViewModel = new AssignCoachViewModel();
        createTeamViewModel = new CreateTeamViewModel();
        view = buildView(inputData -> loads++);
    }

    private RosterView buildView(ViewRosterInputBoundary viewRoster) {
        return buildView(viewRoster, inputData -> { });
    }

    private RosterView buildView(ViewRosterInputBoundary viewRoster, CreateTeamInputBoundary createTeam) {
        return new RosterView(
                new CreateTeamController(createTeam, session), createTeamViewModel,
                new AssignCoachController(inputData -> { }, session), assignCoachViewModel,
                new AddPlayerController(inputData -> { }, session), new AddPlayerViewModel(),
                new RemovePlayerController(inputData -> { }, session), new RemovePlayerViewModel(),
                new ViewRosterController(viewRoster, session), viewModel, session);
    }

    /** A page on its own session and view models, so the one from setUp does not react too. */
    private RosterView freshView(CreateTeamInputBoundary createTeam) {
        session = new Session();
        viewModel = new ViewRosterViewModel();
        assignCoachViewModel = new AssignCoachViewModel();
        createTeamViewModel = new CreateTeamViewModel();
        return buildView(inputData -> loads++, createTeam);
    }

    private static Person person(String username, String name) {
        return new Person(username, name);
    }

    @Test
    void signingInAndPressingRefreshBothReloadTheRoster() {
        session.setCurrentUser(ADMIN);
        view.clickRefresh();

        assertEquals(2, loads);
    }

    @Test
    void theCoachDropdownShowsTheTeamsCoach() {
        session.setCurrentUser(ADMIN);
        viewModel.showRoster(
                List.of(new TeamRoster("t1", "Raptors", "Soccer", person("coach2", "Cam Coach"), List.of())),
                List.of(person("coach1", "Coach One"), person("coach2", "Cam Coach")), List.of());

        assertEquals("coach2", view.selectedCoach());
        assertEquals("", view.coachNote());
    }

    @Test
    void aCoachWhoIsNoLongerActiveIsNotReplacedByTheFirstCoachInTheList() {
        session.setCurrentUser(ADMIN);
        viewModel.showRoster(
                List.of(new TeamRoster("t1", "Raptors", "Soccer", person("coach9", "Old Coach"), List.of())),
                List.of(person("coach1", "Coach One")), List.of());

        assertNull(view.selectedCoach());
        assertEquals("Old Coach (coach9) - no longer an active coach", view.coachNote());
    }

    @Test
    void aTeamWithNoCoachSelectsNobody() {
        session.setCurrentUser(ADMIN);
        viewModel.showRoster(
                List.of(new TeamRoster("t1", "Raptors", "Soccer", null, List.of())),
                List.of(person("coach1", "Coach One")), List.of());

        assertNull(view.selectedCoach());
    }

    @Test
    void switchingTeamsClearsTheLastMessage() {
        session.setCurrentUser(ADMIN);
        viewModel.showRoster(List.of(
                        new TeamRoster("t1", "Raptors", "Soccer", null, List.of()),
                        new TeamRoster("t2", "Lions", "Hockey", null, List.of())),
                List.of(), List.of());
        assignCoachViewModel.showError("That coach account is deactivated.");
        assertEquals("That coach account is deactivated.", view.statusText());

        view.selectTeam(1);

        assertEquals(" ", view.statusText());
    }

    @Test
    void aStoreThatFailsDuringSignInShowsAMessageInsteadOfStoppingTheSignIn() {
        final ViewRosterDataAccessInterface failing = new ViewRosterDataAccessInterface() {
            @Override
            public User get(String username) {
                return ADMIN;
            }

            @Override
            public List<Team> getAllTeams() {
                return new ArrayList<>();
            }

            @Override
            public List<User> getAllUsers() {
                throw new IllegalStateException("connection lost");
            }
        };
        view = buildView(new ViewRosterInteractor(failing, new ViewRosterPresenter(viewModel)));

        assertDoesNotThrow(() -> session.setCurrentUser(ADMIN));

        assertEquals("Could not load the roster: connection lost", view.statusText());
    }

    @Test
    void aRefusedNewTeamKeepsTheFormOpenWithTheReasonAndTheTypedValues() {
        view = freshView(
                inputData -> createTeamViewModel.showError("A team with ID \"u12\" already exists."));
        session.setCurrentUser(ADMIN);
        view.clickNewTeam();
        view.typeNewTeam("U12", "Raptors", "Soccer");

        view.clickCreateTeam();

        assertTrue(view.isNewTeamFormOpen());
        assertEquals("A team with ID \"u12\" already exists.", view.newTeamStatus());
        assertEquals("U12", view.typedTeamId());
        assertEquals(" ", view.statusText(), "the refusal is shown in the form, not behind it");
    }

    @Test
    void aSavedNewTeamClosesTheFormAndReloadsTheRoster() {
        view = freshView(
                inputData -> createTeamViewModel.showSuccess("Team Raptors created."));
        session.setCurrentUser(ADMIN);
        view.clickNewTeam();
        view.typeNewTeam("u12", "Raptors", "Soccer");

        view.clickCreateTeam();

        assertFalse(view.isNewTeamFormOpen());
        assertEquals("", view.typedTeamId());
        assertEquals("Team Raptors created.", view.statusText());
        assertEquals(2, loads, "one load at sign-in and one after the save");
    }

    @Test
    void signingOutClosesAnOpenNewTeamForm() {
        session.setCurrentUser(ADMIN);
        view.clickNewTeam();
        view.typeNewTeam("u12", "Raptors", "Soccer");

        session.clearCurrentUser();

        assertFalse(view.isNewTeamFormOpen());
        assertEquals("", view.typedTeamId());
    }
}
