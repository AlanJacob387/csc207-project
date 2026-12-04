package interface_adapter.remove_player;

import interface_adapter.Session;
import use_case.remove_player.RemovePlayerInputBoundary;
import use_case.remove_player.RemovePlayerInputData;

/** Submits the request using the signed-in identity. */
public class RemovePlayerController {
    private final RemovePlayerInputBoundary interactor;
    private final Session session;

    public RemovePlayerController(RemovePlayerInputBoundary interactor, Session session) {
        this.interactor = interactor;
        this.session = session;
    }

    /** Attempts to remove the player. */
    public void execute(String teamId, String playerUsername) {
        final String username = session.isLoggedIn() ? session.getCurrentUsername() : "";
        interactor.execute(new RemovePlayerInputData(username, teamId, playerUsername));
    }
}
