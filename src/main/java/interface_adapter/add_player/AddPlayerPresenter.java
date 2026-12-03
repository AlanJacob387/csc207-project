package interface_adapter.add_player;

import use_case.add_player.AddPlayerOutputBoundary;
import use_case.add_player.AddPlayerOutputData;

/** Turns the result into a message for the Roster page. */
public class AddPlayerPresenter implements AddPlayerOutputBoundary {
    private final AddPlayerViewModel viewModel;

    public AddPlayerPresenter(AddPlayerViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(AddPlayerOutputData outputData) {
        viewModel.showSuccess(outputData.getPlayerUsername() + " added to "
                + outputData.getTeamId() + ".");
    }

    @Override
    public void prepareFailView(String errorMessage) {
        viewModel.showError(errorMessage);
    }
}
