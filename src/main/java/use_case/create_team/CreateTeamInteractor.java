package use_case.create_team;

import java.io.UncheckedIOException;

import entity.Role;
import entity.Team;
import entity.User;

/** Lets an admin create a team with a unique ID. The coach is assigned separately. */
public class CreateTeamInteractor implements CreateTeamInputBoundary {
    /** Letters, numbers, "-" and "_" only, so coaches can type the ID on the New Event page. */
    private static final String TEAM_ID_PATTERN = "[A-Za-z0-9_-]+";
    private static final int MAX_TEAM_ID_LENGTH = 30;
    private static final int MAX_NAME_LENGTH = 50;
    private static final int MAX_SPORT_LENGTH = 30;

    private final CreateTeamDataAccessInterface dataAccess;
    private final CreateTeamOutputBoundary presenter;

    public CreateTeamInteractor(CreateTeamDataAccessInterface dataAccess,
                                CreateTeamOutputBoundary presenter) {
        this.dataAccess = dataAccess;
        this.presenter = presenter;
    }

    @Override
    public void execute(CreateTeamInputData inputData) {
        if (isBlank(inputData.getTeamId()) || isBlank(inputData.getName())
                || isBlank(inputData.getSport())) {
            presenter.prepareFailView("Enter a team ID, name and sport.");
            return;
        }

        final User user = dataAccess.get(inputData.getUsername());
        if (user == null || !user.isActive() || user.getRole() != Role.ADMIN) {
            presenter.prepareFailView("Only an admin can create teams.");
            return;
        }

        final String teamId = inputData.getTeamId().trim();
        final String name = inputData.getName().trim();
        final String sport = inputData.getSport().trim();
        if (!teamId.matches(TEAM_ID_PATTERN) || teamId.length() > MAX_TEAM_ID_LENGTH) {
            presenter.prepareFailView("A team ID can only use letters, numbers, - and _ (no spaces), "
                    + "up to " + MAX_TEAM_ID_LENGTH + " characters.");
            return;
        }
        if (name.length() > MAX_NAME_LENGTH) {
            presenter.prepareFailView("A team name can be up to " + MAX_NAME_LENGTH + " characters.");
            return;
        }
        if (sport.length() > MAX_SPORT_LENGTH) {
            presenter.prepareFailView("A sport can be up to " + MAX_SPORT_LENGTH + " characters.");
            return;
        }

        // IDs that differ only by capital letters would be confusing, so count them as the same.
        for (Team existing : dataAccess.getAllTeams()) {
            if (existing.getTeamId().equalsIgnoreCase(teamId)) {
                presenter.prepareFailView("A team with ID \"" + existing.getTeamId()
                        + "\" already exists.");
                return;
            }
        }

        // No coach yet: null, which the hosted store keeps as an empty coach column.
        final Team team = new Team(teamId, name, sport, null);
        try {
            // A strict insert, so another admin creating the same ID at the same moment
            // is refused here instead of being overwritten.
            dataAccess.createTeam(team);
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not save the team: " + ex.getMessage());
            return;
        }

        presenter.prepareSuccessView(new CreateTeamOutputData(team.getTeamId(), team.getName()));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
