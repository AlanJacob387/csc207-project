package interface_adapter.rsvp;

import java.util.List;

import entity.RsvpRecord;
import use_case.rsvp.RsvpOutputBoundary;
import use_case.rsvp.RsvpOutputData;

public final class RsvpPresenter implements RsvpOutputBoundary {
    private final RsvpViewModel vm;

    public RsvpPresenter(RsvpViewModel vm) {
        this.vm = vm;
    }

    @Override
    public void prepareSuccessView(RsvpOutputData data) {
        final List<RsvpViewModel.ResponseRow> rows = data.getResponses().stream()
                .map(row -> new RsvpViewModel.ResponseRow(row.playerUsername(),
                        row.response(), responseLabel(row.response())))
                .toList();
        final String message = data.getMessage();
        final String feedback = "Team RSVP responses".equals(message)
                || "Your RSVP response".equals(message) ? "" : message;
        vm.setState(feedback, rows, true);
    }

    @Override
    public void prepareFailView(String message) {
        vm.setState(message, List.of(), false);
    }

    private static String responseLabel(RsvpRecord.Response response) {
        if (response == null) {
            return "Not responded";
        }
        return switch (response) {
            case YES -> "Attending (Yes)";
            case NO -> "Not attending (No)";
            case MAYBE -> "Maybe (legacy)";
        };
    }
}
