package view;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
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

    private final JTextField teamIdField = UiStyle.field(new JTextField(25));
    private final JComboBox<String> typeBox = new JComboBox<>(new String[] {"PRACTICE", "GAME"});
    private final JTextField dateTimeField = UiStyle.field(new JTextField(defaultDateTime(), 25));
    private final JTextField locationField = UiStyle.field(new JTextField(25));
    private final JTextField opponentField = UiStyle.field(new JTextField(25));
    private final MessageBanner statusBanner = new MessageBanner();
    private final JButton createButton = UiStyle.primaryButton("Create Event");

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
        // The heading and the card sit together in the middle of the page, like
        // the Account page, so a tall window does not leave the form pinned to the top.
        setLayout(new GridBagLayout());
        setBackground(UiStyle.PAGE);
        setBorder(UiStyle.pad(28, 32, 28, 32));

        final JPanel block = UiStyle.stack();
        block.add(buildHeader());
        block.add(UiStyle.gap(20));
        block.add(buildFormCard());
        add(block);

        opponentField.setEnabled(false);
        typeBox.addActionListener(e -> {
            final boolean game = "GAME".equals(typeBox.getSelectedItem());
            opponentField.setEnabled(game);
            if (!game) {
                opponentField.setText("");
            }
        });
        createButton.addActionListener(e -> onCreate());

        UiStyle.relayoutWhenShown(this);
    }

    private JComponent buildHeader() {
        final JPanel header = UiStyle.stack();
        header.add(UiStyle.label("New Event", Font.BOLD, 24, UiStyle.INK));
        header.add(UiStyle.gap(4));
        header.add(UiStyle.label("Schedule a practice or game for your team.",
                Font.PLAIN, 14, UiStyle.MUTED));
        return header;
    }

    private JComponent buildFormCard() {
        final JPanel card = new UiStyle.FixedWidthCard(new BorderLayout(), 12, 560);
        card.setBorder(UiStyle.pad(24, 24, 24, 24));

        typeBox.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(typeBox, 200, 40);

        final JPanel form = UiStyle.stack();
        form.add(UiStyle.fieldBlock("Team ID", teamIdField));
        form.add(UiStyle.gap(14));
        form.add(UiStyle.fieldBlock("Event type", typeBox));
        form.add(UiStyle.gap(14));
        form.add(UiStyle.fieldBlock("Date and time", dateTimeField));
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("Written as yyyy-MM-dd HH:mm, for example 2026-11-01 18:00.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(14));
        form.add(UiStyle.fieldBlock("Venue street address", locationField));
        locationField.setToolTipText("Enter the street number, street name, and city for weather forecasts.");
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("Street number, street name and city, so the forecast can find it.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(14));
        form.add(UiStyle.fieldBlock("Opponent", opponentField));
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("Games only.", Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(18));
        form.add(statusBanner);
        form.add(UiStyle.gap(14));
        createButton.setAlignmentX(LEFT_ALIGNMENT);
        form.add(createButton);

        card.add(form, BorderLayout.NORTH);
        return card;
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
        statusBanner.clear();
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
        }
        catch (DateTimeParseException ex) {
            statusBanner.showError("Invalid date/time format.");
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
        return statusBanner.message();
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
            statusBanner.showError(error);
            return;
        }
        final String success = viewModel.getSuccessMessage();
        if (!success.isEmpty()) {
            statusBanner.showSuccess(success);
            dateTimeField.setText(defaultDateTime());
            locationField.setText("");
            opponentField.setText("");
            return;
        }
        statusBanner.clear();
    }
}
