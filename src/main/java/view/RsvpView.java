package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.HierarchyEvent;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import entity.Role;
import entity.RsvpRecord;
import interface_adapter.Session;
import interface_adapter.list_available_events.EventOption;
import interface_adapter.list_available_events.ListAvailableEventsController;
import interface_adapter.list_available_events.ListAvailableEventsViewModel;
import interface_adapter.rsvp.RsvpController;
import interface_adapter.rsvp.RsvpViewModel;

/** Players view and update their own RSVP; coaches read a compact team response table. */
public final class RsvpView extends JPanel {
    private final JComboBox<EventOption> events = new JComboBox<>();
    private final JLabel feedback = UiStyle.label(" ", Font.PLAIN, 13, UiStyle.MUTED);
    private final JLabel savedResponse = UiStyle.label("No event selected", Font.BOLD, 16, UiStyle.MUTED);
    private final JComboBox<RsvpRecord.Response> response = new JComboBox<>(
            new RsvpRecord.Response[] {RsvpRecord.Response.YES, RsvpRecord.Response.NO});
    private final JButton submit = UiStyle.primaryButton("Save my RSVP");
    private final DefaultTableModel coachModel = new DefaultTableModel(
            new String[] {"Player", "Response"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable coachTable = new JTable(coachModel);
    private final JScrollPane coachScroll = new JScrollPane(coachTable);
    private final JLabel coachHint = UiStyle.label("Choose an event to see responses.",
            Font.PLAIN, 13, UiStyle.MUTED);
    private boolean repopulatingEvents;

    public RsvpView(RsvpController controller, RsvpViewModel vm, Session session,
            ListAvailableEventsController listController, ListAvailableEventsViewModel eventVm) {
        setLayout(new BorderLayout());
        setBackground(UiStyle.PAGE);
        final JPanel form = L2FormStyles.page("Event RSVP",
                "Players confirm attendance; coaches see their team's responses.");
        L2FormStyles.field(form, "Team event", events);

        final JPanel playerControls = UiStyle.stack();
        final JPanel savedCard = new UiStyle.Card(null, 8);
        savedCard.setLayout(new javax.swing.BoxLayout(savedCard, javax.swing.BoxLayout.Y_AXIS));
        savedCard.setBorder(UiStyle.pad(14, 14, 14, 14));
        savedCard.add(UiStyle.label("Your saved response", Font.BOLD, 12, UiStyle.MUTED));
        savedCard.add(UiStyle.gap(6));
        savedCard.add(savedResponse);
        playerControls.add(savedCard);
        playerControls.add(UiStyle.gap(16));
        response.setSelectedIndex(-1);
        L2FormStyles.field(playerControls, "Will you attend?", response);
        L2FormStyles.comboLabels(response, value -> value == RsvpRecord.Response.YES
                ? "Yes — I will attend" : value == RsvpRecord.Response.NO
                ? "No — I cannot attend" : "Choose Yes or No");
        submit.setAlignmentX(LEFT_ALIGNMENT);
        playerControls.add(submit);
        playerControls.add(UiStyle.gap(8));
        playerControls.add(UiStyle.label("You can change your answer until the event starts.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(playerControls);

        final JPanel coachPanel = UiStyle.stack();
        coachPanel.add(UiStyle.label("Player responses", Font.BOLD, 14, UiStyle.INK));
        coachPanel.add(UiStyle.gap(8));
        L2FormStyles.table(coachTable);
        coachTable.getColumnModel().getColumn(0).setPreferredWidth(UiStyle.px(320));
        coachTable.getColumnModel().getColumn(1).setPreferredWidth(UiStyle.px(330));
        coachTable.getColumnModel().getColumn(1).setCellRenderer(new L2FormStyles.DataCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean selected, boolean focused, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, focused, row, column);
                if (value instanceof RsvpViewModel.ResponseRow reply) {
                    setText(reply.label());
                    setFont(UiStyle.font(Font.BOLD, 13));
                    if (!selected) { setForeground(responseColor(reply.response())); }
                }
                return this;
            }
        });
        coachTable.setFillsViewportHeight(true);
        L2FormStyles.scrollPane(coachScroll);
        coachScroll.setAlignmentX(LEFT_ALIGNMENT);
        coachPanel.add(coachScroll);
        coachPanel.add(coachHint);
        form.add(coachPanel);
        form.add(UiStyle.gap(14));
        form.add(feedback);
        add(L2FormStyles.leftAligned(form), BorderLayout.CENTER);

        final Runnable applyRole = () -> {
            playerControls.setVisible(session.getCurrentRole() == Role.PLAYER);
            coachPanel.setVisible(session.getCurrentRole() == Role.COACH);
            form.revalidate();
        };
        applyRole.run();
        resetResponseDisplay();
        updateControls(session);

        submit.addActionListener(e -> {
            final EventOption selected = (EventOption) events.getSelectedItem();
            if (selected == null) {
                showError("Choose an event first.");
                return;
            }
            if (session.getCurrentRole() != Role.PLAYER) { return; }
            final RsvpRecord.Response answer = (RsvpRecord.Response) response.getSelectedItem();
            if (answer == null) {
                showError("Choose Yes or No first.");
                return;
            }
            controller.execute(selected.getEventId(), answer);
        });

        final Runnable loadSelected = () -> {
            resetResponseDisplay();
            feedback.setText(" ");
            updateControls(session);
            final EventOption selected = (EventOption) events.getSelectedItem();
            if (selected != null && (session.getCurrentRole() == Role.COACH
                    || session.getCurrentRole() == Role.PLAYER)) {
                savedResponse.setText("Response not loaded");
                coachHint.setText("Responses not loaded.");
                controller.execute(selected.getEventId(), null);
            }
            else if (session.getCurrentRole() == Role.COACH || session.getCurrentRole() == Role.PLAYER) {
                feedback.setForeground(UiStyle.MUTED);
                feedback.setText("No upcoming events available for RSVP.");
            }
        };
        events.addActionListener(e -> {
            if (!repopulatingEvents) { loadSelected.run(); }
        });
        eventVm.addPropertyChangeListener(e -> {
            final EventOption previous = (EventOption) events.getSelectedItem();
            repopulatingEvents = true;
            try {
                events.removeAllItems();
                for (EventOption item : eventVm.getEvents()) { events.addItem(item); }
                if (previous != null) {
                    for (int index = 0; index < events.getItemCount(); index++) {
                        if (events.getItemAt(index).getEventId().equals(previous.getEventId())) {
                            events.setSelectedIndex(index);
                            break;
                        }
                    }
                }
            }
            finally { repopulatingEvents = false; }
            if (!eventVm.getError().isEmpty()) {
                resetResponseDisplay();
                updateControls(session);
                showError(eventVm.getError());
            }
            else { loadSelected.run(); }
        });
        vm.addPropertyChangeListener(e -> {
            if (events.getSelectedItem() == null) { return; }
            if (!vm.isSuccess()) {
                // A failed update does not falsely replace a previously loaded saved answer.
                showError(vm.getMessage());
                return;
            }
            feedback.setForeground(UiStyle.SUCCESS);
            feedback.setText(vm.getMessage().isBlank() ? " " : vm.getMessage());
            if (session.getCurrentRole() == Role.PLAYER) {
                final RsvpViewModel.ResponseRow own = vm.getRows().stream()
                        .filter(row -> row.playerUsername().equals(session.getCurrentUsername()))
                        .findFirst().orElse(null);
                if (own != null) {
                    savedResponse.setText(own.label());
                    savedResponse.setForeground(responseColor(own.response()));
                    if (own.response() == RsvpRecord.Response.YES
                            || own.response() == RsvpRecord.Response.NO) {
                        response.setSelectedItem(own.response());
                    }
                    else { response.setSelectedIndex(-1); }
                }
                else {
                    savedResponse.setText("No saved response loaded");
                    savedResponse.setForeground(UiStyle.MUTED);
                    response.setSelectedIndex(-1);
                }
            }
            else if (session.getCurrentRole() == Role.COACH) {
                coachModel.setRowCount(0);
                for (RsvpViewModel.ResponseRow row : vm.getRows()) {
                    coachModel.addRow(new Object[] {row.playerUsername(), row});
                }
                coachHint.setText("No players on this roster.");
                sizeCoachTable();
            }
            form.revalidate();
            form.repaint();
        });
        session.addPropertyChangeListener(e -> {
            repopulatingEvents = true;
            try { events.removeAllItems(); }
            finally { repopulatingEvents = false; }
            resetResponseDisplay();
            feedback.setText(" ");
            updateControls(session);
            applyRole.run();
            if (isShowing()) { listController.executeForRsvp(); }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                listController.executeForRsvp();
            }
        });
    }

    private void updateControls(Session session) {
        final boolean hasEvent = events.getSelectedItem() != null;
        final boolean player = session.getCurrentRole() == Role.PLAYER;
        events.setEnabled(events.getItemCount() > 0);
        response.setEnabled(player && hasEvent);
        submit.setEnabled(player && hasEvent);
    }

    private void resetResponseDisplay() {
        response.setSelectedIndex(-1);
        savedResponse.setText("No event selected");
        savedResponse.setForeground(UiStyle.MUTED);
        coachModel.setRowCount(0);
        coachHint.setText("Choose an event to see responses.");
        sizeCoachTable();
    }

    private void sizeCoachTable() {
        final int rows = coachModel.getRowCount();
        final int height = UiStyle.px(50) + Math.min(rows, 6) * coachTable.getRowHeight();
        coachScroll.setPreferredSize(new Dimension(UiStyle.px(660), height));
        coachScroll.setMaximumSize(new Dimension(L2FormStyles.FORM_WIDTH, height));
        coachScroll.setVisible(rows > 0);
        coachHint.setVisible(rows == 0);
        coachScroll.revalidate();
    }

    private static Color responseColor(RsvpRecord.Response answer) {
        if (answer == null) { return UiStyle.MUTED; }
        return switch (answer) {
            case YES -> UiStyle.SUCCESS;
            case NO -> UiStyle.DANGER;
            case MAYBE -> UiStyle.AMBER;
        };
    }

    private void showError(String message) {
        feedback.setForeground(UiStyle.DANGER);
        feedback.setText(message);
    }
}
