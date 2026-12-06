package view;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.HierarchyEvent;
import java.time.format.DateTimeFormatter;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import interface_adapter.view_notifications.ViewNotificationsController;
import interface_adapter.view_notifications.ViewNotificationsViewModel;
import use_case.view_notifications.ViewNotificationsOutputData.NotificationData;
import use_case.view_notifications.ViewNotificationsOutputData.TeamData;

/** Displays the durable event change history for the reader's permitted teams. */
public class NotificationsView extends JPanel {
    private static final DateTimeFormatter NOTICE_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a");

    private final ViewNotificationsController controller;
    private final ViewNotificationsViewModel viewModel;
    private final JComboBox<TeamOption> teams = new JComboBox<>();
    private final JTextArea feed = new JTextArea();
    private final JLabel feedback = CommunicationPageStyle.feedback();
    private boolean updatingTeams;

    /** Connects the page to the reading slice; call reset when the session changes. */
    public NotificationsView(ViewNotificationsController controller, ViewNotificationsViewModel viewModel) {
        this.controller = controller;
        this.viewModel = viewModel;
        feedback.setName("notificationFeedback");
        final JPanel content = ScrollablePage.addTo(this, 16);
        content.add(buildHeader(), BorderLayout.NORTH);
        content.add(CommunicationPageStyle.feed(feed, "notificationFeed", "Team event notifications"),
                BorderLayout.CENTER);
        viewModel.addPropertyChangeListener(event -> render());
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                refresh();
            }
        });
        render();
    }

    private JPanel buildHeader() {
        teams.setName("notificationTeam");
        teams.getAccessibleContext().setAccessibleName("Notification team filter");
        UiStyle.dropDown(teams, 260, 36);
        teams.setFont(UiStyle.font(Font.PLAIN, 14));
        teams.addActionListener(event -> {
            if (!updatingTeams) {
                refresh();
            }
        });
        final JButton refresh = UiStyle.secondaryButton("Refresh");
        refresh.setName("refreshNotifications");
        refresh.addActionListener(event -> refresh());
        return CommunicationPageStyle.header("Notifications", refresh,
                UiStyle.fieldBlock("Team", teams), feedback);
    }

    /** Reloads stored event changes without reconstructing or delivering messages. */
    public void refresh() {
        final TeamOption selected = (TeamOption) teams.getSelectedItem();
        controller.execute(selected == null ? null : selected.teamId);
    }

    /** Removes the previous account's feed and filter immediately. */
    public void reset() {
        viewModel.clear();
    }

    private void render() {
        updatingTeams = true;
        try {
            teams.removeAllItems();
            teams.addItem(new TeamOption("", "All my teams"));
            for (TeamData team : viewModel.getTeams()) {
                final TeamOption option = new TeamOption(team.getTeamId(), team.getName());
                teams.addItem(option);
                if (team.getTeamId().equals(viewModel.getSelectedTeamId())) {
                    teams.setSelectedItem(option);
                }
            }
        }
        finally {
            updatingTeams = false;
        }
        teams.setEnabled(!viewModel.getTeams().isEmpty());
        CommunicationPageStyle.showFeedback(feedback, viewModel.getErrorMessage(), UiStyle.DANGER);
        final StringBuilder text = new StringBuilder();
        for (NotificationData notification : viewModel.getNotifications()) {
            text.append(notification.getTeamName()).append("  ·  ")
                    .append(changeLabel(notification.getChangeType())).append("  ·  ")
                    .append(notification.getCreatedAt().format(NOTICE_TIME)).append('\n')
                    .append(notification.getMessage()).append("\n\n");
        }
        if (viewModel.getNotifications().isEmpty() && viewModel.getErrorMessage().isEmpty()) {
            text.append(emptyMessage());
        }
        feed.setText(text.toString());
        feed.setForeground(viewModel.getNotifications().isEmpty() ? UiStyle.MUTED : UiStyle.INK);
        feed.setCaretPosition(0);
        revalidate();
        repaint();
    }

    private String emptyMessage() {
        if (!viewModel.isLoaded()) {
            return "Refresh to see event changes for your teams.";
        }
        return viewModel.getTeams().isEmpty() ? "No teams are available for your account."
                : "No event changes for these teams yet.";
    }

    private static String changeLabel(String changeType) {
        return switch (changeType) {
            case "CREATED" -> "Event added";
            case "CHANGED" -> "Event changed";
            case "CANCELLED" -> "Event cancelled";
            default -> "Event update";
        };
    }

    /** Separates stored team identifiers from the labels in the filter. */
    private static final class TeamOption {
        private final String teamId;
        private final String name;

        private TeamOption(String teamId, String name) {
            this.teamId = teamId;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
