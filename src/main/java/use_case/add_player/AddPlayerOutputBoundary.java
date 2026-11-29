package use_case.add_player;

/** Receives the result after trying to add a player to a team. */
public interface AddPlayerOutputBoundary {
    void prepareSuccessView(AddPlayerOutputData outputData);

    void prepareFailView(String errorMessage);
}
