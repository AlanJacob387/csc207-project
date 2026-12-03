package use_case.add_player;

/** Accepts a request to add a player to a team. */
public interface AddPlayerInputBoundary {
    void execute(AddPlayerInputData inputData);
}
