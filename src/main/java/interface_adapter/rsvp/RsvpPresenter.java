package interface_adapter.rsvp;

import java.util.List;

import use_case.rsvp.RsvpOutputBoundary;
import use_case.rsvp.RsvpOutputData;

public final class RsvpPresenter implements RsvpOutputBoundary {

    private final RsvpViewModel vm;

    public RsvpPresenter(RsvpViewModel vm) {
        this.vm = vm;
    }

    @Override
    public void prepareSuccessView(RsvpOutputData data) {
        final List<String> rows = data.getResponses().stream()
                .map(row -> row.playerUsername() + ": "
                        + (row.response() == null
                                ? "Not responded"
                                : row.response().name()))
                .toList();

        vm.setState(data.getMessage(), rows);
    }

    @Override
    public void prepareFailView(String message) {
        vm.setState(message, List.of());
    }
}
