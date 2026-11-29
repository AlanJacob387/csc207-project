package use_case.remove_player;

/** The signed-in user, the team, and the player to remove. */
public final class RemovePlayerInputData {
    private final String username;
    private final String teamId;
    private final String playerUsername;

    public RemovePlayerInputData(String username, String teamId, String playerUsername) {
        this.username = username;
        this.teamId = teamId;
        this.playerUsername = playerUsername;
    }

    public String getUsername() {
        return username;
    }

    public String getTeamId() {
        return teamId;
    }

    public String getPlayerUsername() {
        return playerUsername;
    }
}
