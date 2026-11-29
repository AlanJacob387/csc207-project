package use_case.remove_player;

/** Receives the result after trying to remove a player from a team. */
public interface RemovePlayerOutputBoundary {
    void prepareSuccessView(RemovePlayerOutputData outputData);

    void prepareFailView(String errorMessage);
}
