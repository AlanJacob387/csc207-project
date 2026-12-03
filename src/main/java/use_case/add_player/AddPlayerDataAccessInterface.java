package use_case.add_player;

import entity.Team;
import entity.User;

/** Reads users and teams, and saves a team after its roster changes. */
public interface AddPlayerDataAccessInterface {
    User get(String username);

    Team getTeam(String teamId);

    void saveTeam(Team team);
}
