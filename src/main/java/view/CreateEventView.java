package view;

import java.awt.GridLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import interface_adapter.Session;
import interface_adapter.create_event.CreateEventController;
import interface_adapter.create_event.CreateEventViewModel;

/**
 * Swing view for the Create Event use case (coach schedules a practice/game).
 *
 * The page is created once and reused across sessions, so it watches the
 * session and empties itself whenever the signed-in user changes. Otherwise a
 * draft typed by one coach would be waiting for the next one to submit.
 *
 * A successful create clears the event details, so pressing Create again does
 * not schedule the same event twice. The team and type are kept, since a coach
 * often schedules several events for one team in a row.
 */
public class CreateEventView extends JPanel implements PropertyChangeListener {
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int DEFAULT_HOUR = 18;

    private final CreateEventController controller;
    private final CreateEventViewModel viewModel;

    private final JTextField teamIdField = new JTextField(20);
    private final JComboBox<String> typeBox = new JComboBox<>(new String[]{"PRACTICE", "GAME"});
    private final JTextField dateTimeField = new JTextField(defaultDateTime(), 20);
    private final JTextField locationField = new JTextField(20);
    private final JTextField opponentField = new JTextField(20);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton createButton = new JButton("Create Event");

    /**
     * Creates the page.
     *
     * @param controller sends the form to the Create Event use case
     * @param viewModel  observed for the result
     * @param session    who is signed in, so the form can be cleared on a change
     */
    public CreateEventView(CreateEventController controller, CreateEventViewModel viewModel,
                           Session session) {
        this.controller = controller;
        this.viewModel = viewModel;
        this.viewModel.addPropertyChangeListener(this);
        session.addPropertyChangeListener(this::onSessionChanged);

        setLayout(new GridLayout(0, 2, 8, 8));
        add(new JLabel("Team ID:"));
        add(teamIdField);
        add(new JLabel("Type:"));
        add(typeBox);
        add(new JLabel("Date/time (yyyy-MM-dd HH:mm):"));
        add(dateTimeField);
        final JLabel locationLabel = new JLabel("Venue street address");
        locationLabel.setLabelFor(locationField);
        add(locationLabel);
        locationField.setToolTipText("Enter the street number, street name, and city for weather forecasts.");
        add(locationField);
        add(new JLabel("Opponent (games only):"));
        add(opponentField);

        createButton.addActionListener(e -> onCreate());
        add(createButton);
        add(statusLabel);
    }

    /** Tomorrow at 18:00, so the suggested date is always in the future. */
    private static String defaultDateTime() {
        return LocalDate.now().plusDays(1).atTime(DEFAULT_HOUR, 0).format(FORMAT);
    }

    /**
     * Reacts to the session changing: signs in, signs out, or a different user.
     *
     * @param evt the property change from the session
     */
    private void onSessionChanged(PropertyChangeEvent evt) {
        if ("session".equals(evt.getPropertyName())) {
            reset();
        }
    }

    /**
     * Puts every field back to its starting value and removes any message left
     * over from the previous user.
     *
     * The view model alone cannot do this, because a cleared view model only
     * blanks the message and the typed text would stay put.
     */
    public void reset() {
        teamIdField.setText("");
        typeBox.setSelectedIndex(0);
        dateTimeField.setText(defaultDateTime());
        locationField.setText("");
        opponentField.setText("");
        statusLabel.setText(" ");
        createButton.setEnabled(true);
        viewModel.clear();
    }

    /** Presses Create: hands the form to the use case. */
    void onCreate() {
        // The button is disabled while a create is running, so a click that
        // arrives during the save cannot submit the same form a second time.
        if (!createButton.isEnabled()) {
            return;
        }
        createButton.setEnabled(false);
        final LocalDateTime dateTime;
        try {
            dateTime = LocalDateTime.parse(dateTimeField.getText().trim(), FORMAT);
        } catch (DateTimeParseException ex) {
            statusLabel.setText("Invalid date/time format.");
            createButton.setEnabled(true);
            return;
        }
        try {
            controller.execute(
                    teamIdField.getText().trim(),
                    (String) typeBox.getSelectedItem(),
                    dateTime,
                    locationField.getText().trim(),
                    opponentField.getText().trim()
            );
        }
        finally {
            // The result normally re-enables the button; this covers an
            // unexpected exception, which would otherwise leave it disabled.
            createButton.setEnabled(true);
        }
    }

    // ------------------------------------------------------------------
    // Test seams: package-private so tests can drive the page without a mouse.
    // ------------------------------------------------------------------

    /**
     * Fills in the form the way a user would.
     *
     * @param teamId   text for the team ID field
     * @param type     the event type to choose, PRACTICE or GAME
     * @param dateTime text for the date/time field
     * @param location text for the venue field
     * @param opponent text for the opponent field
     */
    void typeDraft(String teamId, String type, String dateTime, String location, String opponent) {
        teamIdField.setText(teamId);
        typeBox.setSelectedItem(type);
        dateTimeField.setText(dateTime);
        locationField.setText(location);
        opponentField.setText(opponent);
    }

    /**
     * Reads back the form.
     *
     * @return team ID, type, date/time, location and opponent, in that order
     */
    String[] typedDraft() {
        return new String[] {
            teamIdField.getText(),
            (String) typeBox.getSelectedItem(),
            dateTimeField.getText(),
            locationField.getText(),
            opponentField.getText(),
        };
    }

    /**
     * Reads back the message line, for tests.
     *
     * @return the message shown, or a single space
     */
    String status() {
        return statusLabel.getText();
    }

    /**
     * Says whether the Create button can be pressed, for tests.
     *
     * @return true while no create is running
     */
    boolean canCreate() {
        return createButton.isEnabled();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        createButton.setEnabled(true);
        final String error = viewModel.getErrorMessage();
        if (!error.isEmpty()) {
            // Keep what was typed so the coach can correct it.
            statusLabel.setText(error);
            return;
        }
        final String success = viewModel.getSuccessMessage();
        if (!success.isEmpty()) {
            statusLabel.setText(success);
            dateTimeField.setText(defaultDateTime());
            locationField.setText("");
            opponentField.setText("");
            return;
        }
        statusLabel.setText(" ");
    }
}
