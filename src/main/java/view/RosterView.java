package view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;

import entity.Role;
import interface_adapter.Session;
import interface_adapter.add_player.AddPlayerController;
import interface_adapter.add_player.AddPlayerViewModel;
import interface_adapter.assign_coach.AssignCoachController;
import interface_adapter.assign_coach.AssignCoachViewModel;
import interface_adapter.create_team.CreateTeamController;
import interface_adapter.create_team.CreateTeamViewModel;
import interface_adapter.remove_player.RemovePlayerController;
import interface_adapter.remove_player.RemovePlayerViewModel;
import interface_adapter.view_roster.ViewRosterController;
import interface_adapter.view_roster.ViewRosterViewModel;
import use_case.view_roster.ViewRosterOutputData.Person;
import use_case.view_roster.ViewRosterOutputData.TeamRoster;

/**
 * The Roster page. Pick a team on the left to see its coach and players on the
 * right. Admins change the coach and roster with dropdowns and buttons, and
 * create teams with the New team form that opens over the page. Coaches see
 * their teams read-only.
 *
 * Colours, fonts and controls come from {@link UiStyle}, so the page matches the
 * account pages.
 */
public class RosterView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String EMPTY_CARD = "empty";
    private static final String DETAIL_CARD = "detail";

    private final CreateTeamController createTeamController;
    private final AssignCoachController assignCoachController;
    private final AddPlayerController addPlayerController;
    private final RemovePlayerController removePlayerController;
    private final ViewRosterController viewController;
    private final ViewRosterViewModel viewModel;
    private final CreateTeamViewModel createTeamViewModel;
    private final Session session;

    private final JButton newTeamButton = UiStyle.primaryButton("New team");
    private final JButton refreshButton = UiStyle.secondaryButton("");
    private final MessageBanner banner = new MessageBanner();

    private final DefaultListModel<Choice> teamListModel = new DefaultListModel<>();
    private final JList<Choice> teamList = new JList<>(teamListModel);
    private final JLabel teamCount = UiStyle.label("0", Font.BOLD, 12, UiStyle.MUTED);
    private final CardLayout cards = new CardLayout();
    private final JPanel detailArea = new JPanel(cards);
    private final JLabel emptyMessage = new JLabel("", JLabel.CENTER);

    private final JLabel teamTitle = UiStyle.label(" ", Font.BOLD, 22, UiStyle.INK);
    private final JLabel teamSubtitle = UiStyle.label(" ", Font.PLAIN, 14, UiStyle.MUTED);
    private final JLabel coachName = UiStyle.label(" ", Font.PLAIN, 14, UiStyle.INK);
    private final JComboBox<Choice> coachChoices = new JComboBox<>();
    private final JButton saveCoachButton = UiStyle.primaryButton("Save coach");
    private final JPanel coachEditor = UiStyle.clear(null);
    private final JLabel playersCaption = caption("PLAYERS");
    private final DefaultListModel<Choice> playerListModel = new DefaultListModel<>();
    private final JList<Choice> playerList = new JList<>(playerListModel);
    private final JButton removePlayerButton =
            UiStyle.outlinedButton("Remove from team", UiStyle.DANGER_BORDER, UiStyle.DANGER);
    private final JPanel addPlayerSection = UiStyle.stack();
    private final JComboBox<Choice> addPlayerChoices = new JComboBox<>();
    private final JButton addPlayerButton = UiStyle.secondaryButton("Add to team");

    private final JPanel newTeamOverlay;
    private final MessageBanner newTeamBanner = new MessageBanner();
    private final JTextField newTeamId = UiStyle.field(new JTextField(16));
    private final JTextField newTeamName = UiStyle.field(new JTextField(16));
    private final JTextField newTeamSport = UiStyle.field(new JTextField(16));

    /** The team shown on the right, kept across reloads. Null when none is chosen. */
    private String selectedTeamId;
    /** True while the team list is being refilled, so selection events are ignored. */
    private boolean rebuilding;

    /** Connects the page to the five roster use cases and to session changes. */
    public RosterView(CreateTeamController createTeamController, CreateTeamViewModel createTeamViewModel,
                      AssignCoachController assignCoachController, AssignCoachViewModel assignCoachViewModel,
                      AddPlayerController addPlayerController, AddPlayerViewModel addPlayerViewModel,
                      RemovePlayerController removePlayerController,
                      RemovePlayerViewModel removePlayerViewModel,
                      ViewRosterController viewController, ViewRosterViewModel viewModel,
                      Session session) {
        this.createTeamController = createTeamController;
        this.createTeamViewModel = createTeamViewModel;
        this.assignCoachController = assignCoachController;
        this.addPlayerController = addPlayerController;
        this.removePlayerController = removePlayerController;
        this.viewController = viewController;
        this.viewModel = viewModel;
        this.session = session;

        // The New team form lies over the page, so it is added first to be drawn on top.
        setLayout(new FillLayout());
        newTeamOverlay = buildNewTeamOverlay();
        add(newTeamOverlay);
        add(buildPage());

        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeNewTeam");
        getActionMap().put("closeNewTeam", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                closeNewTeamForm();
            }
        });

        viewModel.addPropertyChangeListener(event -> showTeams());
        createTeamViewModel.addPropertyChangeListener(event -> afterCreateTeam(
                createTeamViewModel.getSuccessMessage(), createTeamViewModel.getErrorMessage()));
        assignCoachViewModel.addPropertyChangeListener(event -> afterChange(
                assignCoachViewModel.getSuccessMessage(), assignCoachViewModel.getErrorMessage()));
        addPlayerViewModel.addPropertyChangeListener(event -> afterChange(
                addPlayerViewModel.getSuccessMessage(), addPlayerViewModel.getErrorMessage()));
        removePlayerViewModel.addPropertyChangeListener(event -> afterChange(
                removePlayerViewModel.getSuccessMessage(), removePlayerViewModel.getErrorMessage()));
        session.addPropertyChangeListener(event -> resetForSession());

        UiStyle.relayoutWhenShown(this);
        resetForSession();
    }

    /** Lets the New team form paint over the page rather than beside it. */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private JComponent buildPage() {
        final JPanel top = UiStyle.stack();
        top.add(buildHeader());
        top.add(UiStyle.gap(16));
        top.add(banner);
        top.add(UiStyle.gap(16));

        final JPanel page = new JPanel(new BorderLayout());
        page.setBackground(UiStyle.PAGE);
        page.setBorder(UiStyle.pad(28, 32, 28, 32));
        page.add(top, BorderLayout.NORTH);
        page.add(buildBody(), BorderLayout.CENTER);
        return page;
    }

    private JComponent buildHeader() {
        final JPanel titles = UiStyle.stack();
        titles.add(UiStyle.label("Roster", Font.BOLD, 24, UiStyle.INK));
        titles.add(UiStyle.gap(4));
        titles.add(UiStyle.label("Pick a team to see its coach and players.",
                Font.PLAIN, 14, UiStyle.MUTED));

        refreshButton.setIcon(new LineIcon(LineIcon.Kind.REFRESH, UiStyle.px(16), UiStyle.INK));
        refreshButton.setToolTipText("Reload the roster");
        refreshButton.getAccessibleContext().setAccessibleName("Reload the roster");
        refreshButton.setBorder(UiStyle.pad(0, 12, 0, 12));
        // Accounts and teams can change on other pages or other computers, so the page
        // can be reloaded without signing out.
        refreshButton.addActionListener(event -> {
            banner.clear();
            viewController.execute();
        });

        newTeamButton.setIcon(new LineIcon(LineIcon.Kind.PLUS, UiStyle.px(16), Color.WHITE));
        newTeamButton.setIconTextGap(UiStyle.px(8));
        newTeamButton.addActionListener(event -> openNewTeamForm());

        final JPanel buttons = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, UiStyle.px(10), 0));
        buttons.add(refreshButton);
        buttons.add(newTeamButton);

        final JPanel header = UiStyle.clear(new BorderLayout(UiStyle.px(16), 0));
        header.add(titles, BorderLayout.CENTER);
        header.add(buttons, BorderLayout.EAST);
        return header;
    }

    private JComponent buildBody() {
        final JPanel body = new JPanel(new BorderLayout(UiStyle.px(20), 0));
        body.setOpaque(false);
        body.add(buildTeamsCard(), BorderLayout.WEST);
        body.add(buildDetailCard(), BorderLayout.CENTER);
        return body;
    }

    private JComponent buildTeamsCard() {
        teamList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        teamList.setCellRenderer(new TeamRenderer());
        teamList.getAccessibleContext().setAccessibleName("Teams");
        teamList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !rebuilding) {
                final Choice choice = teamList.getSelectedValue();
                selectedTeamId = choice == null ? null : choice.id;
                banner.clear();
                showSelectedTeam();
            }
        });

        final JPanel head = UiStyle.clear(new BorderLayout());
        head.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.BORDER),
                UiStyle.pad(14, 16, 12, 16)));
        head.add(caption("TEAMS"), BorderLayout.CENTER);
        head.add(teamCount, BorderLayout.EAST);

        final JScrollPane scroll = new JScrollPane(teamList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);

        final JPanel card = new UiStyle.FixedWidthCard(new BorderLayout(), 12, 280);
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, UiStyle.px(10), 1));
        card.add(head, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildDetailCard() {
        emptyMessage.setForeground(UiStyle.MUTED);
        emptyMessage.setFont(UiStyle.font(Font.PLAIN, 15));
        detailArea.setOpaque(false);
        detailArea.add(emptyMessage, EMPTY_CARD);
        detailArea.add(buildTeamDetails(), DETAIL_CARD);

        final JPanel card = new UiStyle.Card(new BorderLayout(), 12);
        card.setBorder(UiStyle.pad(24, 28, 24, 28));
        card.add(detailArea, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildTeamDetails() {
        coachName.setIcon(new LineIcon(LineIcon.Kind.PERSON, UiStyle.px(16), UiStyle.MUTED));
        coachName.setIconTextGap(UiStyle.px(8));

        coachChoices.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(coachChoices, 300, 40);
        coachChoices.getAccessibleContext().setAccessibleName("Coach");
        saveCoachButton.addActionListener(event -> saveCoach());
        coachEditor.setLayout(new BoxLayout(coachEditor, BoxLayout.X_AXIS));
        coachEditor.add(coachChoices);
        coachEditor.add(UiStyle.hgap(10));
        coachEditor.add(saveCoachButton);

        playerList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        playerList.setCellRenderer(new PlayerRenderer());
        playerList.getAccessibleContext().setAccessibleName("Players on this team");
        final JScrollPane playerScroll = new JScrollPane(playerList);
        playerScroll.setBorder(BorderFactory.createLineBorder(UiStyle.BORDER));
        playerScroll.getViewport().setBackground(Color.WHITE);
        playerScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        playerScroll.setPreferredSize(new Dimension(UiStyle.px(420), UiStyle.px(220)));
        playerScroll.setMaximumSize(new Dimension(UiStyle.px(520), UiStyle.px(280)));

        UiStyle.height(removePlayerButton, 34);
        removePlayerButton.setFont(UiStyle.font(Font.BOLD, 13));
        removePlayerButton.addActionListener(event -> removeSelectedPlayer());

        addPlayerChoices.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(addPlayerChoices, 300, 40);
        addPlayerChoices.getAccessibleContext().setAccessibleName("Player to add");
        addPlayerButton.addActionListener(event -> addChosenPlayer());
        final JPanel addRow = UiStyle.clear(null);
        addRow.setLayout(new BoxLayout(addRow, BoxLayout.X_AXIS));
        addRow.add(addPlayerChoices);
        addRow.add(UiStyle.hgap(10));
        addRow.add(addPlayerButton);
        addPlayerSection.add(caption("ADD A PLAYER"));
        addPlayerSection.add(UiStyle.gap(8));
        addPlayerSection.add(addRow);

        final JPanel details = UiStyle.stack();
        details.add(teamTitle);
        details.add(UiStyle.gap(4));
        details.add(teamSubtitle);
        details.add(UiStyle.gap(24));
        details.add(caption("COACH"));
        details.add(UiStyle.gap(8));
        details.add(coachName);
        details.add(coachEditor);
        details.add(UiStyle.gap(24));
        details.add(playersCaption);
        details.add(UiStyle.gap(8));
        details.add(playerScroll);
        details.add(UiStyle.gap(10));
        details.add(removePlayerButton);
        details.add(UiStyle.gap(24));
        details.add(addPlayerSection);

        final JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(details, BorderLayout.NORTH);
        return holder;
    }

    private JPanel buildNewTeamOverlay() {
        final JPanel scrim = new JPanel(new GridBagLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(27, 36, 48, 82));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        scrim.setOpaque(false);
        // Clicks on the dimmed page must not reach the buttons under it.
        scrim.addMouseListener(new MouseAdapter() { });
        scrim.setVisible(false);

        final JPanel form = new UiStyle.Column(384);
        final JPanel titleRow = UiStyle.clear(new BorderLayout());
        titleRow.add(UiStyle.label("New team", Font.BOLD, 18, UiStyle.INK), BorderLayout.WEST);
        final JButton close = UiStyle.linkButton("Close");
        close.setFont(UiStyle.font(Font.PLAIN, 13));
        close.setForeground(UiStyle.MUTED);
        close.addActionListener(event -> closeNewTeamForm());
        titleRow.add(close, BorderLayout.EAST);
        form.add(titleRow);
        form.add(UiStyle.gap(16));

        final JPanel nameAndSport = UiStyle.clear(new GridLayout(1, 2, UiStyle.px(12), 0));
        nameAndSport.add(UiStyle.fieldBlock("Team name", newTeamName));
        nameAndSport.add(UiStyle.fieldBlock("Sport", newTeamSport));
        form.add(nameAndSport);
        form.add(UiStyle.gap(12));
        form.add(UiStyle.fieldBlock("Team ID", newTeamId));
        form.add(UiStyle.gap(8));
        form.add(UiStyle.label("Letters, numbers, - or _, no spaces. For example: u12-raptors.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.label("Coaches type the team ID on the New Event page.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(12));
        form.add(newTeamBanner);
        form.add(UiStyle.gap(6));

        final JButton cancel = UiStyle.secondaryButton("Cancel");
        cancel.addActionListener(event -> closeNewTeamForm());
        final JButton create = UiStyle.primaryButton("Create team");
        create.addActionListener(event -> createTeam());
        final JPanel buttons = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, UiStyle.px(10), 0));
        buttons.add(cancel);
        buttons.add(create);
        form.add(buttons);

        final JPanel card = new UiStyle.Card(new BorderLayout(), 14);
        card.setBorder(UiStyle.pad(28, 28, 28, 28));
        card.add(form, BorderLayout.CENTER);
        scrim.add(card);
        return scrim;
    }

    // ------------------------------------------------------------------
    // Showing data
    // ------------------------------------------------------------------

    /** Shows admin-only controls to admins and reloads the page for the new user. */
    private void resetForSession() {
        final boolean isAdmin = session.getCurrentRole() == Role.ADMIN;
        newTeamButton.setVisible(isAdmin);
        coachEditor.setVisible(isAdmin);
        removePlayerButton.setVisible(isAdmin);
        addPlayerSection.setVisible(isAdmin);
        clearNewTeamFields();
        closeNewTeamForm();
        selectedTeamId = null;
        banner.clear();
        if (session.isLoggedIn()) {
            viewController.execute();
        }
    }

    /** Refills the team list after a reload, keeping the same team selected when it still exists. */
    private void showTeams() {
        rebuilding = true;
        teamListModel.clear();
        int selectedIndex = -1;
        for (TeamRoster team : viewModel.getTeams()) {
            if (team.getTeamId().equals(selectedTeamId)) {
                selectedIndex = teamListModel.size();
            }
            teamListModel.addElement(new Choice(team.getTeamId(), team.getName(), team.getSport()));
        }
        if (selectedIndex == -1 && !teamListModel.isEmpty()) {
            selectedIndex = 0;
        }
        teamList.setSelectedIndex(selectedIndex);
        rebuilding = false;
        teamCount.setText(Integer.toString(teamListModel.size()));

        final Choice selected = teamList.getSelectedValue();
        selectedTeamId = selected == null ? null : selected.id;
        if (!viewModel.getErrorMessage().isEmpty()) {
            banner.showError(viewModel.getErrorMessage());
        }
        showSelectedTeam();
    }

    /** Fills the right-hand side with the chosen team, or explains why it is empty. */
    private void showSelectedTeam() {
        final TeamRoster team = findTeam(selectedTeamId);
        if (team == null) {
            if (!viewModel.getTeams().isEmpty()) {
                emptyMessage.setText("Select a team on the left.");
            }
            else if (session.getCurrentRole() == Role.ADMIN) {
                emptyMessage.setText("No teams yet. Click \"New team\" to create one.");
            }
            else {
                emptyMessage.setText("You are not the coach of any team yet.");
            }
            cards.show(detailArea, EMPTY_CARD);
            return;
        }

        teamTitle.setText(team.getName());
        teamSubtitle.setText(team.getSport() + "  ·  Team ID: " + team.getTeamId());
        final boolean isAdmin = session.getCurrentRole() == Role.ADMIN;
        final DefaultComboBoxModel<Choice> coachModel = new DefaultComboBoxModel<>();
        Choice currentCoach = null;
        for (Person coach : viewModel.getCoaches()) {
            final Choice choice = new Choice(coach.getUsername(), label(coach), null);
            coachModel.addElement(choice);
            if (team.getCoach() != null && coach.getUsername().equals(team.getCoach().getUsername())) {
                currentCoach = choice;
            }
        }
        // The model selects the first coach it is given, so set the selection every time:
        // nothing is selected when the team has no coach, or when its coach is no longer
        // an active coach and so is not in the list.
        coachModel.setSelectedItem(currentCoach);
        coachChoices.setModel(coachModel);

        if (team.getCoach() == null) {
            coachName.setText("No coach yet");
            coachName.setVisible(!isAdmin);
        }
        else if (isAdmin && currentCoach == null) {
            coachName.setText(label(team.getCoach()) + " - no longer an active coach");
            coachName.setVisible(true);
        }
        else {
            coachName.setText(label(team.getCoach()));
            coachName.setVisible(!isAdmin);
        }

        playerListModel.clear();
        final List<String> onTeam = new ArrayList<>();
        for (Person player : team.getPlayers()) {
            playerListModel.addElement(new Choice(player.getUsername(), player.getDisplayName(),
                    player.getUsername()));
            onTeam.add(player.getUsername());
        }
        playersCaption.setText("PLAYERS (" + team.getPlayers().size() + ")");

        final DefaultComboBoxModel<Choice> addModel = new DefaultComboBoxModel<>();
        for (Person player : viewModel.getPlayers()) {
            if (!onTeam.contains(player.getUsername())) {
                addModel.addElement(new Choice(player.getUsername(), label(player), null));
            }
        }
        addPlayerChoices.setModel(addModel);
        addPlayerChoices.setEnabled(addModel.getSize() > 0);
        addPlayerButton.setEnabled(addModel.getSize() > 0);

        cards.show(detailArea, DETAIL_CARD);
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------------
    // Admin actions
    // ------------------------------------------------------------------

    private void openNewTeamForm() {
        newTeamBanner.clear();
        newTeamOverlay.setVisible(true);
        newTeamName.requestFocusInWindow();
        revalidate();
        repaint();
    }

    private void closeNewTeamForm() {
        newTeamOverlay.setVisible(false);
        newTeamBanner.clear();
        repaint();
    }

    private void createTeam() {
        createTeamController.execute(newTeamId.getText(), newTeamName.getText(),
                newTeamSport.getText());
    }

    private void saveCoach() {
        final Choice coach = (Choice) coachChoices.getSelectedItem();
        if (coach == null) {
            banner.showError("Choose a coach first.");
            return;
        }
        assignCoachController.execute(selectedTeamId, coach.id);
    }

    private void removeSelectedPlayer() {
        final Choice player = playerList.getSelectedValue();
        if (player == null) {
            banner.showError("Click a player in the list first.");
            return;
        }
        removePlayerController.execute(selectedTeamId, player.id);
    }

    private void addChosenPlayer() {
        final Choice player = (Choice) addPlayerChoices.getSelectedItem();
        if (player == null) {
            banner.showError("Choose a player to add first.");
            return;
        }
        addPlayerController.execute(selectedTeamId, player.id);
    }

    /**
     * After a refusal the form stays open with the typed values and the reason, so a
     * typo can be fixed without starting again. After a save it closes and the new
     * team is selected.
     */
    private void afterCreateTeam(String successMessage, String errorMessage) {
        if (!errorMessage.isEmpty() && newTeamOverlay.isVisible()) {
            newTeamBanner.showError(errorMessage);
            return;
        }
        if (errorMessage.isEmpty()) {
            selectedTeamId = newTeamId.getText().trim();
            clearNewTeamFields();
            closeNewTeamForm();
        }
        afterChange(successMessage, errorMessage);
    }

    /** Shows the outcome of an admin action, and reloads the page after a saved change. */
    private void afterChange(String successMessage, String errorMessage) {
        if (errorMessage.isEmpty()) {
            banner.showSuccess(successMessage);
            viewController.execute();
        }
        else {
            banner.showError(errorMessage);
        }
    }

    private void clearNewTeamFields() {
        newTeamId.setText("");
        newTeamName.setText("");
        newTeamSport.setText("");
    }

    // ------------------------------------------------------------------
    // For tests in this package
    // ------------------------------------------------------------------

    /** Presses Refresh. */
    void clickRefresh() {
        refreshButton.doClick();
    }

    /** Selects the team at a position in the list, as a click would. */
    void selectTeam(int index) {
        teamList.setSelectedIndex(index);
    }

    /** The username chosen in the coach dropdown, or null when nothing is chosen. */
    String selectedCoach() {
        final Choice choice = (Choice) coachChoices.getSelectedItem();
        return choice == null ? null : choice.id;
    }

    /** The coach text above the dropdown, or an empty string when it is hidden. */
    String coachNote() {
        return coachName.isVisible() ? coachName.getText() : "";
    }

    /** The message banner under the header, or a single space when it is hidden. */
    String statusText() {
        return banner.message();
    }

    /** Presses New team. */
    void clickNewTeam() {
        newTeamButton.doClick();
    }

    /** Types into the New team form. */
    void typeNewTeam(String teamId, String name, String sport) {
        newTeamId.setText(teamId);
        newTeamName.setText(name);
        newTeamSport.setText(sport);
    }

    /** Presses Create team in the New team form. */
    void clickCreateTeam() {
        createTeam();
    }

    /** Whether the New team form is open. */
    boolean isNewTeamFormOpen() {
        return newTeamOverlay.isVisible();
    }

    /** The message inside the New team form, or a single space when there is none. */
    String newTeamStatus() {
        return newTeamBanner.message();
    }

    /** The team ID typed in the New team form. */
    String typedTeamId() {
        return newTeamId.getText();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private TeamRoster findTeam(String teamId) {
        for (TeamRoster team : viewModel.getTeams()) {
            if (team.getTeamId().equals(teamId)) {
                return team;
            }
        }
        return null;
    }

    private static String label(Person person) {
        return person.getDisplayName() + " (" + person.getUsername() + ")";
    }

    private static JLabel caption(String text) {
        return UiStyle.label(text, Font.BOLD, 12, UiStyle.MUTED);
    }

    /**
     * A list or dropdown entry: the ID used by the use case, the text shown to the
     * user, and an optional second line for the lists.
     */
    private static final class Choice {
        private final String id;
        private final String text;
        private final String detail;

        private Choice(String id, String text, String detail) {
            this.id = id;
            this.text = text;
            this.detail = detail;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /** Draws a team as its name over its sport, tinted when selected. */
    private static final class TeamRenderer implements ListCellRenderer<Choice> {
        private final JPanel cell = UiStyle.stack();
        private final JLabel name = UiStyle.label(" ", Font.BOLD, 14, UiStyle.INK);
        private final JLabel sport = UiStyle.label(" ", Font.PLAIN, 12, UiStyle.MUTED);

        TeamRenderer() {
            cell.setOpaque(true);
            cell.add(name);
            cell.add(UiStyle.gap(2));
            cell.add(sport);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Choice> list, Choice value,
                                                      int index, boolean selected, boolean focused) {
            name.setText(value.text);
            name.setForeground(selected ? UiStyle.ACCENT_DARK : UiStyle.INK);
            sport.setText(value.detail);
            cell.setBackground(selected ? UiStyle.ACCENT_TINT : Color.WHITE);
            cell.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, UiStyle.px(3), 0, 0,
                            selected ? UiStyle.ACCENT : Color.WHITE),
                    UiStyle.pad(10, 13, 10, 16)));
            return cell;
        }
    }

    /** Draws a player as initials, display name and username, tinted when selected. */
    private static final class PlayerRenderer implements ListCellRenderer<Choice> {
        private final JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, UiStyle.px(12), 0));
        private final InitialsAvatar avatar = new InitialsAvatar(32, 12);
        private final JLabel name = UiStyle.label(" ", Font.BOLD, 14, UiStyle.INK);
        private final JLabel username = UiStyle.label(" ", Font.PLAIN, 12, UiStyle.MUTED);

        PlayerRenderer() {
            final JPanel names = UiStyle.stack();
            names.add(name);
            names.add(username);
            cell.setOpaque(true);
            cell.add(avatar);
            cell.add(names);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Choice> list, Choice value,
                                                      int index, boolean selected, boolean focused) {
            avatar.show(value.text, value.id, true);
            name.setText(value.text);
            username.setText(value.detail);
            cell.setBackground(selected ? UiStyle.ACCENT_TINT : Color.WHITE);
            cell.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.ROW_RULE),
                    UiStyle.pad(8, 0, 8, 12)));
            return cell;
        }
    }

    /** Gives every child the whole page, so the New team form can lie over it. */
    private static final class FillLayout implements LayoutManager {

        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            int width = 0;
            int height = 0;
            for (Component child : parent.getComponents()) {
                width = Math.max(width, child.getPreferredSize().width);
                height = Math.max(height, child.getPreferredSize().height);
            }
            return new Dimension(width, height);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(0, 0);
        }

        @Override
        public void layoutContainer(Container parent) {
            for (Component child : parent.getComponents()) {
                child.setBounds(0, 0, parent.getWidth(), parent.getHeight());
            }
        }
    }
}
