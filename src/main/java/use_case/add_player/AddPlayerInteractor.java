package use_case.add_player;

import java.io.UncheckedIOException;

import entity.Role;
import entity.Team;
import entity.User;

/** Lets an admin add a player account to a team. */
public class AddPlayerInteractor implements AddPlayerInputBoundary {
    private final AddPlayerDataAccessInterface dataAccess;
    private final AddPlayerOutputBoundary presenter;

    public AddPlayerInteractor(AddPlayerDataAccessInterface dataAccess,
                               AddPlayerOutputBoundary presenter) {
        this.dataAccess = dataAccess;
        this.presenter = presenter;
    }

    @Override
    public void execute(AddPlayerInputData inputData) {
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
        final User player = dataAccess.get(playerUsername);
        if (player == null || player.getRole() != Role.PLAYER) {
            presenter.prepareFailView("That user is not a player.");
            return;
        }
        if (!player.isActive()) {
            presenter.prepareFailView("That player account is deactivated.");
            return;
        }
        if (team.getPlayerUsernames().contains(playerUsername)) {
            presenter.prepareFailView("That player is already on the team.");
            return;
        }

        team.addPlayer(playerUsername);
        try {
            dataAccess.saveTeam(team);
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not save the team: " + ex.getMessage());
            return;
        }

        presenter.prepareSuccessView(new AddPlayerOutputData(team.getTeamId(), playerUsername));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
