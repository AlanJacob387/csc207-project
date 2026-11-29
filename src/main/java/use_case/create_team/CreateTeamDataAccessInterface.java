package use_case.create_team;

import java.util.List;

import entity.Team;
import entity.User;

/** Reads the acting user and the existing teams, and creates a new team. */
public interface CreateTeamDataAccessInterface {
    User get(String username);

    List<Team> getAllTeams();

    /**
     * Saves a new team, refusing an id that is already stored.
     *
     * @throws IllegalStateException if a team with that id already exists
     */
    void createTeam(Team team);
}
