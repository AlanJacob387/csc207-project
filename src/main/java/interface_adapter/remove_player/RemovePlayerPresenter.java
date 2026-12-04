package interface_adapter.remove_player;

import use_case.remove_player.RemovePlayerOutputBoundary;
import use_case.remove_player.RemovePlayerOutputData;

/** Turns the result into a message for the Roster page. */
public class RemovePlayerPresenter implements RemovePlayerOutputBoundary {
    private final RemovePlayerViewModel viewModel;

    public RemovePlayerPresenter(RemovePlayerViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(RemovePlayerOutputData outputData) {
        viewModel.showSuccess(outputData.getPlayerUsername() + " removed from "
                + outputData.getTeamId() + ".");
    }

    @Override
    public void prepareFailView(String errorMessage) {
        viewModel.showError(errorMessage);
    }
}
