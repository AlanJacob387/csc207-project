package interface_adapter.rsvp;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

import entity.RsvpRecord;

/** Structured, display-ready RSVP state; no parsing of rendered response strings. */
public final class RsvpViewModel {
    public record ResponseRow(String playerUsername, RsvpRecord.Response response,
            String label) { }

    private final PropertyChangeSupport support = new PropertyChangeSupport(this);
    private String message = "";
    private List<ResponseRow> rows = List.of();
    private boolean success;

    public String getMessage() { return message; }
    public List<ResponseRow> getRows() { return rows; }
    public boolean isSuccess() { return success; }

    public void setState(String message, List<ResponseRow> rows, boolean success) {
        this.message = message;
        this.rows = List.copyOf(rows);
        this.success = success;
        support.firePropertyChange("state", null, this);
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        support.addPropertyChangeListener(listener);
    }
}
