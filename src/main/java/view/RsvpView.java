package view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.HierarchyEvent;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import entity.Role;
import entity.RsvpRecord;
import interface_adapter.Session;
import interface_adapter.list_available_events.EventOption;
import interface_adapter.list_available_events.ListAvailableEventsController;
import interface_adapter.list_available_events.ListAvailableEventsViewModel;
import interface_adapter.rsvp.RsvpController;
import interface_adapter.rsvp.RsvpViewModel;

/** Players answer YES or NO; coaches can only read their team's responses. */
public final class RsvpView extends JPanel {
    private final JComboBox<EventOption> events = new JComboBox<>();
    private final JTextArea responses = new JTextArea(8, 36);
    private final JLabel feedback = UiStyle.label(" ", Font.PLAIN, 13, UiStyle.MUTED);
    private boolean repopulatingEvents;

    public RsvpView(RsvpController controller, RsvpViewModel vm, Session session,
            ListAvailableEventsController listController, ListAvailableEventsViewModel eventVm) {
        setLayout(new BorderLayout());
        setBackground(UiStyle.PAGE);

        final JPanel form = L2FormStyles.page("Event RSVP",
                "Players confirm attendance; coaches see their team's responses.");
        L2FormStyles.field(form, "Team event", events);

        // MAYBE is legacy-only and cannot be submitted.
        final JComboBox<RsvpRecord.Response> response = new JComboBox<>(
                new RsvpRecord.Response[] {RsvpRecord.Response.YES, RsvpRecord.Response.NO});
        response.setSelectedIndex(-1);
        final JPanel playerControls = UiStyle.stack();
        playerControls.setAlignmentX(LEFT_ALIGNMENT);
        L2FormStyles.field(playerControls, "Will you attend?", response);
        final JButton submit = UiStyle.primaryButton("Save my RSVP");
        submit.setAlignmentX(LEFT_ALIGNMENT);
        playerControls.add(submit);
        playerControls.add(UiStyle.gap(16));
        form.add(playerControls);

        final JLabel responseHeading = UiStyle.label("Player responses",
                Font.BOLD, 14, UiStyle.INK);
        form.add(responseHeading);
        form.add(UiStyle.gap(6));
        responses.setEditable(false);
        L2FormStyles.textArea(responses);
        responses.setFont(UiStyle.font(Font.PLAIN, 14));
        responses.setBorder(UiStyle.pad(12, 14, 12, 14));
        responses.setLineWrap(true);
        responses.setWrapStyleWord(true);
        final JScrollPane responseScroll = new JScrollPane(responses);
        L2FormStyles.scrollPane(responseScroll);
        responseScroll.setPreferredSize(new Dimension(UiStyle.px(650), UiStyle.px(180)));
        responseScroll.setAlignmentX(LEFT_ALIGNMENT);
        responseScroll.setMaximumSize(new Dimension(L2FormStyles.FORM_WIDTH, UiStyle.px(180)));
        form.add(responseScroll);
        form.add(UiStyle.gap(14));
        form.add(feedback);
        add(L2FormStyles.leftAligned(form), BorderLayout.CENTER);

        final Runnable applyRole = () -> {
            final boolean coach = session.getCurrentRole() == Role.COACH;
            final boolean player = session.getCurrentRole() == Role.PLAYER;
            playerControls.setVisible(player);
            responseHeading.setVisible(coach || player);
            responseScroll.setVisible(coach || player);
            responseHeading.setText(coach ? "Player responses" : "Your saved response");
        };
        applyRole.run();

        submit.addActionListener(e -> {
            final EventOption selected = (EventOption) events.getSelectedItem();
            if (selected == null) {
                showError("Choose an event first.");
                return;
            }
            final RsvpRecord.Response answer = (RsvpRecord.Response) response.getSelectedItem();
            if (answer == null) {
                showError("Choose YES or NO first.");
                return;
            }
            controller.execute(selected.getEventId(), answer);
        });

        // Load permitted responses only after the event selection is stable.
        final Runnable loadSelected = () -> {
            responses.setText("");
            feedback.setText(" ");
            response.setSelectedIndex(-1);
            final EventOption selected = (EventOption) events.getSelectedItem();
            if (selected != null && (session.getCurrentRole() == Role.COACH
                    || session.getCurrentRole() == Role.PLAYER)) {
                controller.execute(selected.getEventId(), null);
            }
        };
        events.addActionListener(e -> {
            if (!repopulatingEvents) {
                loadSelected.run();
            }
        });
        eventVm.addPropertyChangeListener(e -> {
            final EventOption previous = (EventOption) events.getSelectedItem();
            repopulatingEvents = true;
            events.removeAllItems();
            for (EventOption item : eventVm.getEvents()) {
                events.addItem(item);
            }
            if (previous != null) {
                for (int index = 0; index < events.getItemCount(); index++) {
                    if (events.getItemAt(index).getEventId().equals(previous.getEventId())) {
                        events.setSelectedIndex(index);
                        break;
                    }
                }
            }
            repopulatingEvents = false;
            if (!eventVm.getError().isEmpty()) {
                responses.setText("");
                response.setSelectedIndex(-1);
                showError(eventVm.getError());
            }
            else {
                loadSelected.run();
            }
        });
        vm.addPropertyChangeListener(e -> {
            final String message = vm.getMessage();
            if ("Team RSVP responses".equals(message) || "Your RSVP response".equals(message)) {
                feedback.setText(" ");
            }
            else {
                feedback.setText(message);
                feedback.setForeground("RSVP saved.".equals(message)
                        ? UiStyle.SUCCESS : UiStyle.DANGER);
            }
            responses.setText(String.join("\n\n", vm.getResponses()));
            responses.setCaretPosition(0);
        });
        session.addPropertyChangeListener(e -> {
            repopulatingEvents = true;
            events.removeAllItems();
            repopulatingEvents = false;
            response.setSelectedIndex(-1);
            responses.setText("");
            feedback.setText(" ");
            applyRole.run();
            if (isShowing()) {
                listController.executeForRsvp();
            }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                listController.executeForRsvp();
            }
        });
    }

    private void showError(String message) {
        feedback.setForeground(UiStyle.DANGER);
        feedback.setText(message);
    }
}
