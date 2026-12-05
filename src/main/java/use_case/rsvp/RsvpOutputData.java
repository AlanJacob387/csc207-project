package use_case.rsvp;

import java.util.List;

import entity.RsvpRecord;

/** Structured RSVP results, independent of presentation formatting. */
public final class RsvpOutputData {

    /**
     * A null response means that the player has not responded.
     */
    public record ResponseRow(
            String playerUsername,
            RsvpRecord.Response response) {
    }

    private final String message;
    private final List<ResponseRow> responses;

    public RsvpOutputData(String message,
            List<ResponseRow> responses) {
        this.message = message;
        this.responses = List.copyOf(responses);
    }

    public String getMessage() {
        return message;
    }

    public List<ResponseRow> getResponses() {
        return responses;
    }
}
