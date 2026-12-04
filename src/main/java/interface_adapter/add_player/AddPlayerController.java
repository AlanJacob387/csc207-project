package interface_adapter.add_player;

import interface_adapter.Session;
import use_case.add_player.AddPlayerInputBoundary;
import use_case.add_player.AddPlayerInputData;

/** Submits the request using the signed-in identity. */
public class AddPlayerController {
    private final AddPlayerInputBoundary interactor;
    private final Session session;

    public AddPlayerController(AddPlayerInputBoundary interactor, Session session) {
        this.interactor = interactor;
        this.session = session;
    }

    /** Attempts to add the player. */
    public void execute(String teamId, String playerUsername) {
        final String username = session.isLoggedIn() ? session.getCurrentUsername() : "";
        interactor.execute(new AddPlayerInputData(username, teamId, playerUsername));
    }
}
