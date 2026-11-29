package use_case.add_player;

/** The team and the player who was added to it. */
public final class AddPlayerOutputData {
    private final String teamId;
    private final String playerUsername;

    public AddPlayerOutputData(String teamId, String playerUsername) {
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
