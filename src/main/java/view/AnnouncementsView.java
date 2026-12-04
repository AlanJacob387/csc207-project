package view;

import java.awt.BorderLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import entity.Role;
import interface_adapter.Session;
import interface_adapter.post_announcement.PostAnnouncementController;
import interface_adapter.post_announcement.PostAnnouncementViewModel;
import interface_adapter.view_announcements.ViewAnnouncementsController;
import interface_adapter.view_announcements.ViewAnnouncementsViewModel;
import use_case.view_announcements.ViewAnnouncementsOutputData.AnnouncementData;
import use_case.view_announcements.ViewAnnouncementsOutputData.TeamData;

/** Shows team posts and a composer for the selected team's authorized coach. */
public class AnnouncementsView extends JPanel {
    private static final DateTimeFormatter POST_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a");

    private final PostAnnouncementController postController;
    private final PostAnnouncementViewModel postViewModel;
    private final ViewAnnouncementsController viewController;
    private final ViewAnnouncementsViewModel viewModel;
    private final Session session;
    private final JComboBox<TeamOption> teams = new JComboBox<>();
    private final JButton refreshButton = UiStyle.secondaryButton("Refresh");
    private final JTextArea posts = new JTextArea();
    private final JPanel composer = CommunicationPageStyle.card();
    private final JTextArea message = new JTextArea(4, 40);
    private final JButton postButton = UiStyle.primaryButton("Post announcement");
    private final JLabel readFeedback = CommunicationPageStyle.feedback();
    private final JLabel postFeedback = CommunicationPageStyle.feedback();
    private boolean updatingTeams;

    /** Connects the page to the posting and reading slices and session changes. */
    public AnnouncementsView(PostAnnouncementController postController,
                             PostAnnouncementViewModel postViewModel,
                             ViewAnnouncementsController viewController,
                             ViewAnnouncementsViewModel viewModel,
                             Session session) {
        this.postController = postController;
        this.postViewModel = postViewModel;
        this.viewController = viewController;
        this.viewModel = viewModel;
        this.session = session;
        final JPanel content = ScrollablePage.addTo(this, 16);
        content.add(buildHeader(), BorderLayout.NORTH);
        content.add(CommunicationPageStyle.feed(posts, "announcementFeed", "Team announcements"), BorderLayout.CENTER);
        content.add(buildComposer(), BorderLayout.SOUTH);

        viewModel.addPropertyChangeListener(event -> renderAnnouncements());
        postViewModel.addPropertyChangeListener(event -> renderPostResult());
        session.addPropertyChangeListener(event -> resetForSession());
        resetForSession();
    }

    private JPanel buildHeader() {
        teams.setName("announcementTeam");
        teams.getAccessibleContext().setAccessibleName("Announcement team");
        UiStyle.dropDown(teams, 260, 36);
        teams.setFont(UiStyle.font(Font.PLAIN, 14));
        teams.addActionListener(event -> selectTeam());
        refreshButton.addActionListener(event -> viewController.execute(selectedTeamId()));
        return CommunicationPageStyle.header("Announcements", refreshButton,
                UiStyle.fieldBlock("Team", teams), readFeedback);
    }

    private JPanel buildComposer() {
        message.setName("announcementMessage");
        final JLabel label = UiStyle.label("Post an announcement", Font.BOLD, 16, UiStyle.INK);
        label.setLabelFor(message);
        composer.add(label, BorderLayout.NORTH);
        composer.add(CommunicationPageStyle.textScroll(message), BorderLayout.CENTER);
        final JPanel actions = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        postButton.addActionListener(event -> postController.execute(selectedTeamId(), message.getText()));
        actions.add(postFeedback, BorderLayout.CENTER);
        actions.add(postButton, BorderLayout.EAST);
        composer.add(actions, BorderLayout.SOUTH);
        return composer;
    }

    private void selectTeam() {
        if (!updatingTeams && teams.getSelectedItem() != null) {
            message.setText("");
            postViewModel.clear();
            viewController.execute(selectedTeamId());
        }
    }

    private String selectedTeamId() {
        final TeamOption selected = (TeamOption) teams.getSelectedItem();
        return selected == null ? null : selected.teamId;
    }

    private void resetForSession() {
        message.setText("");
        postViewModel.clear();
        viewModel.clear();
        if (session.isLoggedIn()) {
            viewController.execute(null);
        }
    }

    private void renderAnnouncements() {
        updatingTeams = true;
        try {
            teams.removeAllItems();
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
        refreshButton.setEnabled(session.isLoggedIn());
        final boolean canPost = session.isLoggedIn() && viewModel.canPost();
        composer.setVisible(canPost);
        postButton.setEnabled(canPost);
        CommunicationPageStyle.showFeedback(readFeedback, viewModel.getErrorMessage(), UiStyle.DANGER);

        final StringBuilder feed = new StringBuilder();
        if (viewModel.getErrorMessage().isEmpty() && viewModel.getAnnouncements().isEmpty()) {
            feed.append(emptyMessage());
            posts.setForeground(UiStyle.MUTED);
        }
        else {
            posts.setForeground(UiStyle.INK);
            for (AnnouncementData announcement : viewModel.getAnnouncements()) {
                feed.append(announcement.getAuthorUsername()).append("  ·  ")
                        .append(announcement.getCreatedAt().format(POST_TIME)).append('\n')
                        .append(announcement.getMessage()).append("\n\n");
            }
        }
        posts.setText(feed.toString());
        posts.setCaretPosition(0);
        revalidate();
        repaint();
    }

    private String emptyMessage() {
        if (!session.isLoggedIn()) {
            return "Sign in to view announcements.";
        }
        if (viewModel.getTeams().isEmpty()) {
            return session.getCurrentRole() == Role.PARENT
                    ? "No linked teams are available for your account."
                    : "No teams are available for your account.";
        }
        return "No announcements for this team yet.";
    }

    private void renderPostResult() {
        if (!postViewModel.getSuccessMessage().isEmpty()) {
            message.setText("");
            viewController.execute(postViewModel.getPostedTeamId());
            CommunicationPageStyle.showFeedback(postFeedback, postViewModel.getSuccessMessage(), UiStyle.SUCCESS);
        }
        else {
            CommunicationPageStyle.showFeedback(postFeedback, postViewModel.getErrorMessage(), UiStyle.DANGER);
        }
    }

    /** Keeps the stored team identifier separate from its display name. */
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
