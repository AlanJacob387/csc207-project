package use_case.remove_player;

import java.io.UncheckedIOException;

import entity.Role;
import entity.Team;
import entity.User;

/** Lets an admin remove a player from a team. */
public class RemovePlayerInteractor implements RemovePlayerInputBoundary {
    private final RemovePlayerDataAccessInterface dataAccess;
    private final RemovePlayerOutputBoundary presenter;

    public RemovePlayerInteractor(RemovePlayerDataAccessInterface dataAccess,
                                  RemovePlayerOutputBoundary presenter) {
        this.dataAccess = dataAccess;
        this.presenter = presenter;
    }

    @Override
    public void execute(RemovePlayerInputData inputData) {
        if (isBlank(inputData.getTeamId()) || isBlank(inputData.getPlayerUsername())) {
            presenter.prepareFailView("Choose a team and a player.");
            return;
        }

        final User user = dataAccess.get(inputData.getUsername());
        if (user == null || !user.isActive() || user.getRole() != Role.ADMIN) {
            presenter.prepareFailView("Only an admin can change a roster.");
            return;
        }

        final Team team = dataAccess.getTeam(inputData.getTeamId().trim());
        if (team == null) {
            presenter.prepareFailView("That team does not exist.");
            return;
        }

        final String playerUsername = inputData.getPlayerUsername().trim();
        if (!team.getPlayerUsernames().contains(playerUsername)) {
            presenter.prepareFailView("That player is not on the team.");
            return;
        }

        team.removePlayer(playerUsername);
        try {
            dataAccess.saveTeam(team);
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not save the team: " + ex.getMessage());
            return;
        }

        presenter.prepareSuccessView(new RemovePlayerOutputData(team.getTeamId(), playerUsername));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
