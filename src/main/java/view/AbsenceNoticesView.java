package view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.HierarchyEvent;
import java.time.format.DateTimeFormatter;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import entity.Role;
import interface_adapter.Session;
import interface_adapter.submit_absence_notice.SubmitAbsenceNoticeController;
import interface_adapter.submit_absence_notice.SubmitAbsenceNoticeViewModel;
import interface_adapter.view_absence_notices.ViewAbsenceNoticesController;
import interface_adapter.view_absence_notices.ViewAbsenceNoticesViewModel;
import use_case.view_absence_notices.ViewAbsenceNoticesOutputData;

/** A linked-child absence form for parents and an authorized notice feed for coaches. */
public class AbsenceNoticesView extends JPanel {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a");
    private final SubmitAbsenceNoticeController submitController;
    private final SubmitAbsenceNoticeViewModel submitViewModel;
    private final ViewAbsenceNoticesController viewController;
    private final ViewAbsenceNoticesViewModel viewModel;
    private final Session session;
    private final JComboBox<ChildOption> children = new JComboBox<>();
    private final JComboBox<EventOption> events = new JComboBox<>();
    private final JTextArea reason = new JTextArea(3, 40);
    private final JTextArea feed = new JTextArea();
    private final JLabel loadFeedback = CommunicationPageStyle.feedback();
    private final JLabel submitFeedback = CommunicationPageStyle.feedback();
    private final JPanel childControls = UiStyle.fieldBlock("Child", children);
    private final JPanel composer = CommunicationPageStyle.card();
    private final JButton submit = UiStyle.primaryButton("Save absence notice");
    private boolean updating;

    public AbsenceNoticesView(SubmitAbsenceNoticeController submitController,
                              SubmitAbsenceNoticeViewModel submitViewModel,
                              ViewAbsenceNoticesController viewController,
                              ViewAbsenceNoticesViewModel viewModel, Session session) {
        this.submitController = submitController;
        this.submitViewModel = submitViewModel;
        this.viewController = viewController;
        this.viewModel = viewModel;
        this.session = session;
        final JPanel content = ScrollablePage.addTo(this, 16);
        content.add(buildHeader(), BorderLayout.NORTH);
        content.add(CommunicationPageStyle.feed(feed, "absenceFeed", "Absence notice history"), BorderLayout.CENTER);
        content.add(buildComposer(), BorderLayout.SOUTH);
        viewModel.addPropertyChangeListener(event -> render());
        submitViewModel.addPropertyChangeListener(event -> renderSubmission());
        session.addPropertyChangeListener(event -> resetForSession());
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                refresh();
            }
        });
        resetForSession();
    }

    private JPanel buildHeader() {
        children.setName("absenceChild");
        UiStyle.dropDown(children, 260, 36);
        children.setFont(UiStyle.font(Font.PLAIN, 14));
        children.addActionListener(event -> {
            if (!updating) {
                reason.setText("");
                submitViewModel.clear();
                refresh();
            }
        });
        final JButton refresh = UiStyle.secondaryButton("Refresh");
        refresh.addActionListener(event -> refresh());
        return CommunicationPageStyle.header("Absence notices", refresh, childControls, loadFeedback);
    }

    private JPanel buildComposer() {
        events.setName("absenceEvent");
        UiStyle.dropDown(events, 420, 36);
        events.setMaximumSize(new Dimension(Integer.MAX_VALUE, UiStyle.px(36)));
        events.setFont(UiStyle.font(Font.PLAIN, 14));
        composer.add(UiStyle.fieldBlock("Upcoming event", events), BorderLayout.NORTH);
        reason.setName("absenceReason");
        final JPanel reasonPanel = UiStyle.clear(new BorderLayout(0, UiStyle.px(6)));
        final JLabel reasonLabel = UiStyle.label("Reason for absence", Font.BOLD, 13, UiStyle.INK);
        reasonLabel.setLabelFor(reason);
        reasonPanel.add(reasonLabel, BorderLayout.NORTH);
        reasonPanel.add(CommunicationPageStyle.textScroll(reason), BorderLayout.CENTER);
        composer.add(reasonPanel, BorderLayout.CENTER);
        final JPanel actions = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        actions.add(submitFeedback, BorderLayout.CENTER);
        submit.setName("absenceSubmit");
        submit.addActionListener(event -> {
            final EventOption choice = (EventOption) events.getSelectedItem();
            submitController.execute(selectedChild(), choice == null ? null : choice.row().eventId(), reason.getText());
        });
        actions.add(submit, BorderLayout.EAST);
        composer.add(actions, BorderLayout.SOUTH);
        return composer;
    }

    private void refresh() {
        if (session.isLoggedIn() && (session.getCurrentRole() == Role.PARENT
                || session.getCurrentRole() == Role.COACH)) {
            viewController.execute(selectedChild());
        }
    }

    private String selectedChild() {
        final ChildOption option = (ChildOption) children.getSelectedItem();
        return option == null ? null : option.row().username();
    }

    private void resetForSession() {
        reason.setText("");
        submitViewModel.clear();
        viewModel.clear();
        childControls.setVisible(session.getCurrentRole() == Role.PARENT);
        composer.setVisible(session.getCurrentRole() == Role.PARENT);
        refresh();
    }

    private void render() {
        final ViewAbsenceNoticesOutputData data = viewModel.getData();
        final EventOption previousEvent = (EventOption) events.getSelectedItem();
        updating = true;
        children.removeAllItems();
        events.removeAllItems();
        if (data != null) {
            for (var child : data.children()) {
                final ChildOption option = new ChildOption(child);
                children.addItem(option);
                if (child.username().equals(data.selectedPlayerUsername())) {
                    children.setSelectedItem(option);
                }
            }
            for (var event : data.events()) {
                final EventOption option = new EventOption(event);
                events.addItem(option);
                if (previousEvent != null && previousEvent.row().eventId().equals(event.eventId())) {
                    events.setSelectedItem(option);
                }
            }
        }
        updating = false;
        submit.setEnabled(data != null && data.canSubmit() && events.getItemCount() > 0);
        if (data == null) {
            feed.setText("");
            CommunicationPageStyle.showFeedback(loadFeedback, viewModel.getErrorMessage(), UiStyle.DANGER);
            return;
        }
        final String feedback = data.canSubmit() && data.children().isEmpty()
                ? "No linked players. Ask an administrator to link your child."
                : data.canSubmit() && data.events().isEmpty() ? "No upcoming active events for this child." : "";
        CommunicationPageStyle.showFeedback(loadFeedback, feedback, UiStyle.MUTED);
        final StringBuilder text = new StringBuilder();
        for (var notice : data.notices()) {
            text.append(notice.playerName()).append(" (").append(notice.playerUsername()).append(") — ")
                    .append(notice.teamName()).append(" ").append(notice.eventType()).append('\n')
                    .append(notice.dateTime() == null ? "Date unavailable" : TIME.format(notice.dateTime()))
                    .append(" · ").append(notice.location()).append('\n')
                    .append("From ").append(notice.parentName()).append(" (").append(notice.parentUsername())
                    .append(") · ").append(TIME.format(notice.submittedAt())).append('\n')
                    .append(notice.reason()).append("\n\n");
        }
        feed.setText(text.length() == 0 ? "No absence notices yet." : text.toString());
        feed.setForeground(text.length() == 0 ? UiStyle.MUTED : UiStyle.INK);
        feed.setCaretPosition(0);
    }

    private void renderSubmission() {
        final var result = submitViewModel.getData();
        if (result != null) {
            CommunicationPageStyle.showFeedback(submitFeedback, result.message(), UiStyle.SUCCESS);
            reason.setText("");
            refresh();
        }
        else {
            CommunicationPageStyle.showFeedback(submitFeedback, submitViewModel.getErrorMessage(), UiStyle.DANGER);
        }
    }

    private record ChildOption(ViewAbsenceNoticesOutputData.ChildRow row) {
        @Override
        public String toString() {
            return row.displayName() + " (" + row.username() + ")";
        }
    }

    private record EventOption(ViewAbsenceNoticesOutputData.EventRow row) {
        @Override
        public String toString() {
            return row.teamName() + " · " + row.eventType() + " · " + TIME.format(row.dateTime())
                    + " · " + row.location();
        }
    }
}
