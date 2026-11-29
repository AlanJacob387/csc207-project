package app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.FileAppDataAccessObject;
import entity.Role;
import entity.Team;
import entity.User;
import interface_adapter.Session;
import interface_adapter.assign_coach.AssignCoachController;
import interface_adapter.assign_coach.AssignCoachPresenter;
import interface_adapter.assign_coach.AssignCoachViewModel;
import interface_adapter.create_team.CreateTeamController;
import interface_adapter.create_team.CreateTeamPresenter;
import interface_adapter.create_team.CreateTeamViewModel;
import interface_adapter.add_player.AddPlayerController;
import interface_adapter.add_player.AddPlayerPresenter;
import interface_adapter.add_player.AddPlayerViewModel;
import interface_adapter.remove_player.RemovePlayerController;
import interface_adapter.remove_player.RemovePlayerPresenter;
import interface_adapter.remove_player.RemovePlayerViewModel;
import interface_adapter.view_roster.ViewRosterController;
import interface_adapter.view_roster.ViewRosterPresenter;
import interface_adapter.view_roster.ViewRosterViewModel;
import use_case.assign_coach.AssignCoachInteractor;
import use_case.create_team.CreateTeamInteractor;
import use_case.add_player.AddPlayerInteractor;
import use_case.remove_player.RemovePlayerInteractor;
import use_case.view_roster.ViewRosterInteractor;
import use_case.view_roster.ViewRosterOutputData.TeamRoster;

/** Runs the roster slices against the real JSON store in a temporary folder. */
class RosterFlowTest {

    @TempDir
    Path tempDir;

    @Test
    void adminBuildsATeamAndTheCoachSeesItAfterAReload() {
        final Path file = tempDir.resolve("app-data.json");
        final FileAppDataAccessObject store = new FileAppDataAccessObject(file);
        store.save(new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        store.save(new User("coach1", "pw", "Coach One", Role.COACH));
        store.save(new User("player1", "pw", "Pat Player", Role.PLAYER));

        final Session session = new Session();
        session.setCurrentUser(new User("admin1", "pw", "Ada Admin", Role.ADMIN));

        final CreateTeamViewModel createViewModel = new CreateTeamViewModel();
        new CreateTeamController(new CreateTeamInteractor(store,
                new CreateTeamPresenter(createViewModel)), session)
                .execute("u12", "Raptors", "Basketball");
        final AssignCoachViewModel coachViewModel = new AssignCoachViewModel();
        new AssignCoachController(new AssignCoachInteractor(store,
                new AssignCoachPresenter(coachViewModel)), session)
                .execute("u12", "coach1");
        final AddPlayerViewModel rosterViewModel = new AddPlayerViewModel();
        new AddPlayerController(new AddPlayerInteractor(store,
                new AddPlayerPresenter(rosterViewModel)), session)
                .execute("u12", "player1");

        assertEquals("Created Raptors (u12).", createViewModel.getSuccessMessage());
        assertEquals("coach1 now coaches u12.", coachViewModel.getSuccessMessage());
        assertEquals("player1 added to u12.", rosterViewModel.getSuccessMessage());

        // A fresh store reads the file again, as the app does after a restart.
        final FileAppDataAccessObject reloaded = new FileAppDataAccessObject(file);
        session.setCurrentUser(new User("coach1", "pw", "Coach One", Role.COACH));
        final ViewRosterViewModel viewModel = new ViewRosterViewModel();
        new ViewRosterController(new ViewRosterInteractor(reloaded,
                new ViewRosterPresenter(viewModel)), session).execute();

        assertEquals("", viewModel.getErrorMessage());
        assertEquals(1, viewModel.getTeams().size());
        final TeamRoster team = viewModel.getTeams().get(0);
        assertEquals("u12", team.getTeamId());
        assertEquals("Raptors", team.getName());
        assertEquals("Coach One", team.getCoach().getDisplayName());
        assertEquals("Pat Player", team.getPlayers().get(0).getDisplayName());
    }

    /**
     * A change the store could not write must not show up anywhere: each action
     * reports the failure, and reloading the page still shows the team as it was.
     */
    @Test
    void aFailedWriteLeavesTheRosterAsItWas() throws IOException {
        final Path folder = tempDir.resolve("store");
        final FileAppDataAccessObject store = new FileAppDataAccessObject(folder.resolve("app-data.json"));
        store.save(new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        store.save(new User("coach1", "pw", "Coach One", Role.COACH));
        store.save(new User("coach2", "pw", "Cam Coach", Role.COACH));
        store.save(new User("player1", "pw", "Pat Player", Role.PLAYER));
        store.save(new User("player2", "pw", "Max Player", Role.PLAYER));
        final Team team = new Team("u12", "Raptors", "Soccer", "coach1");
        team.addPlayer("player1");
        store.saveTeam(team);

        // Replace the store's folder with a plain file, so every later write fails.
        Files.delete(folder.resolve("app-data.json"));
        Files.delete(folder);
        Files.writeString(folder, "a file, not a folder");

        final Session session = new Session();
        session.setCurrentUser(new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        final AssignCoachViewModel coachViewModel = new AssignCoachViewModel();
        new AssignCoachController(new AssignCoachInteractor(store,
                new AssignCoachPresenter(coachViewModel)), session).execute("u12", "coach2");
        final AddPlayerViewModel addViewModel = new AddPlayerViewModel();
        new AddPlayerController(new AddPlayerInteractor(store,
                new AddPlayerPresenter(addViewModel)), session).execute("u12", "player2");
        final RemovePlayerViewModel removeViewModel = new RemovePlayerViewModel();
        new RemovePlayerController(new RemovePlayerInteractor(store,
                new RemovePlayerPresenter(removeViewModel)), session).execute("u12", "player1");

        assertTrue(coachViewModel.getErrorMessage().startsWith("Could not save the team"));
        assertTrue(addViewModel.getErrorMessage().startsWith("Could not save the team"));
        assertTrue(removeViewModel.getErrorMessage().startsWith("Could not save the team"));
        assertEquals("", coachViewModel.getSuccessMessage());

        final ViewRosterViewModel viewModel = new ViewRosterViewModel();
        new ViewRosterController(new ViewRosterInteractor(store,
                new ViewRosterPresenter(viewModel)), session).execute();
        final TeamRoster shown = viewModel.getTeams().get(0);
        assertEquals("coach1", shown.getCoach().getUsername());
        assertEquals(1, shown.getPlayers().size());
        assertEquals("player1", shown.getPlayers().get(0).getUsername());
    }
}
