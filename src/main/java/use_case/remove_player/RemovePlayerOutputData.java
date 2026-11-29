package use_case.remove_player;

/** The team and the player who was removed from it. */
public final class RemovePlayerOutputData {
    private final String teamId;
    private final String playerUsername;

    public RemovePlayerOutputData(String teamId, String playerUsername) {
        this.teamId = teamId;
        this.playerUsername = playerUsername;
    }

    public String getTeamId() {
        return teamId;
    }

    public String getPlayerUsername() {
        return playerUsername;
    }
}
