package use_case.remove_player;

/** Accepts a request to remove a player from a team. */
public interface RemovePlayerInputBoundary {
    void execute(RemovePlayerInputData inputData);
}
