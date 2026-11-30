package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import entity.AccountRules;
import entity.Role;
import interface_adapter.Session;
import interface_adapter.manage_users.ChangeUserRoleController;
import interface_adapter.manage_users.CreateUserController;
import interface_adapter.manage_users.DeactivateUserController;
import interface_adapter.manage_users.ListAccountsController;
import interface_adapter.manage_users.ManageUsersViewModel;
import interface_adapter.manage_users.ReactivateUserController;
import use_case.manage_users.ManageUsersOutputData.AccountData;

/**
 * Administrator page: every account on the platform in one table, with each
 * row's own role picker (and a Save button while the pick differs from the
 * stored role) and its Deactivate or Reactivate button, and a New account form
 * that opens over the page.
 *
 * The page only collects input and shows messages; who may use it, which role may
 * be assigned and whether an account can be deactivated or reactivated are all
 * decided by the interactors. The page leaves its own row without controls only
 * as a convenience: the use cases refuse a self-change either way. An account is
 * never deleted - deactivating keeps the history that events, announcements and
 * attendance point at, and reactivating undoes it.
 */
public class ManageUsersView extends JPanel implements PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    /** The share of the table's width each column takes: account, role, status, actions. */
    private static final double[] COLUMNS = {1.4, 0.8, 0.8, 2.2};
    private static final int ROW_HEIGHT = UiStyle.px(60);
    private static final String NO_ACCOUNTS = "No accounts loaded. Sign in as an administrator.";

    private final ListAccountsController listAccountsController;
    private final CreateUserController createUserController;
    private final ChangeUserRoleController changeUserRoleController;
    private final DeactivateUserController deactivateUserController;
    private final ReactivateUserController reactivateUserController;
    private final ManageUsersViewModel viewModel;
    private final Session session;

    private final MessageBanner messageBanner = new MessageBanner();
    private final JLabel accountCount = count();
    private final JLabel adminCount = count();
    private final JLabel deactivatedCount = count();
    private final JPanel rowsPanel = new JPanel();
    /** The controls of each listed account, by username, so tests can drive one row. */
    private final Map<String, AccountRow> rows = new LinkedHashMap<>();
    private final List<String> listedLines = new ArrayList<>();
    /** True while the rows are being rebuilt, so the pickers' events are ignored. */
    private boolean rebuilding;

    private final JPanel createOverlay;
    private final MessageBanner createBanner = new MessageBanner();
    private final JTextField usernameField = UiStyle.field(new JTextField(16));
    private final JTextField displayNameField = UiStyle.field(new JTextField(16));
    private final JPasswordField passwordField = UiStyle.field(new JPasswordField(16));
    private final JPasswordField repeatPasswordField = UiStyle.field(new JPasswordField(16));
    private final JComboBox<String> newRoleBox = picker();

    /**
     * Creates the page.
     *
     * @param listAccountsController    the read that fills the page
     * @param createUserController      the Create User use case
     * @param changeUserRoleController  the Change User Role use case
     * @param deactivateUserController  the Deactivate User use case
     * @param reactivateUserController  the Reactivate User use case
     * @param viewModel                 the page state
     * @param session                   who is signed in, so the page reloads for the
     *                                  next user and empties when they leave
     */
    public ManageUsersView(ListAccountsController listAccountsController,
                           CreateUserController createUserController,
                           ChangeUserRoleController changeUserRoleController,
                           DeactivateUserController deactivateUserController,
                           ReactivateUserController reactivateUserController,
                           ManageUsersViewModel viewModel,
                           Session session) {
        this.listAccountsController = listAccountsController;
        this.createUserController = createUserController;
        this.changeUserRoleController = changeUserRoleController;
        this.deactivateUserController = deactivateUserController;
        this.reactivateUserController = reactivateUserController;
        this.viewModel = viewModel;
        this.session = session;
        this.viewModel.addPropertyChangeListener(this);
        this.session.addPropertyChangeListener(this::onSessionChanged);

        // A new account starts as the least-privileged role, as on the sign-up page.
        newRoleBox.setSelectedItem(Role.PLAYER.name());

        // The New account form lies over the page, so the first child is on top.
        setLayout(new FillLayout());
        createOverlay = buildCreateOverlay();
        add(createOverlay);
        add(buildPage());

        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeCreate");
        getActionMap().put("closeCreate", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                closeCreateForm();
            }
        });

        UiStyle.relayoutWhenShown(this);
        refresh();
    }

    /** Lets the overlay paint over the page rather than beside it. */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    // ------------------------------------------------------------------
    // Page
    // ------------------------------------------------------------------
    private JComponent buildPage() {
        final JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(UiStyle.PAGE);
        page.setBorder(UiStyle.pad(28, 32, 28, 32));

        page.add(buildHeader());
        page.add(UiStyle.gap(16));
        page.add(messageBanner);
        page.add(UiStyle.gap(12));
        page.add(buildCounts());
        page.add(UiStyle.gap(20));
        page.add(buildTable());
        return page;
    }

    private JComponent buildHeader() {
        final JPanel header = UiStyle.clear(new BorderLayout(UiStyle.px(16), 0));

        final JPanel titles = UiStyle.clear(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(UiStyle.label("Manage users", Font.BOLD, 24, UiStyle.INK));
        titles.add(UiStyle.gap(4));
        titles.add(UiStyle.label("Administrators only. Deactivated accounts keep their history "
                + "and can be reactivated.", Font.PLAIN, 14, UiStyle.MUTED));
        header.add(titles, BorderLayout.CENTER);

        final JButton refreshButton = UiStyle.secondaryButton("");
        refreshButton.setIcon(new LineIcon(LineIcon.Kind.REFRESH, UiStyle.px(16), UiStyle.INK));
        refreshButton.setToolTipText("Refresh the list");
        refreshButton.getAccessibleContext().setAccessibleName("Refresh the list");
        refreshButton.setBorder(UiStyle.pad(0, 12, 0, 12));
        refreshButton.addActionListener(e -> onRefresh());

        final JButton newButton = UiStyle.primaryButton("New account");
        newButton.setIcon(new LineIcon(LineIcon.Kind.PLUS, UiStyle.px(16), Color.WHITE));
        newButton.setIconTextGap(UiStyle.px(8));
        newButton.addActionListener(e -> openCreateForm());

        final JPanel buttons = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, UiStyle.px(10), 0));
        buttons.add(refreshButton);
        buttons.add(newButton);
        header.add(buttons, BorderLayout.EAST);
        return header;
    }

    private JComponent buildCounts() {
        final JPanel counts = UiStyle.clear(new GridLayout(1, 3, UiStyle.px(12), 0));
        counts.add(countCard("Accounts", accountCount));
        counts.add(countCard("Active administrators", adminCount));
        counts.add(countCard("Deactivated", deactivatedCount));
        return counts;
    }

    private static JComponent countCard(String caption, JLabel value) {
        final JPanel card = new UiStyle.Card(null, 12);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(UiStyle.pad(14, 16, 14, 16));
        card.add(UiStyle.label(caption, Font.PLAIN, 12, UiStyle.MUTED));
        card.add(UiStyle.gap(2));
        card.add(value);
        return card;
    }

    private static JLabel count() {
        return UiStyle.label("0", Font.BOLD, 22, UiStyle.INK);
    }

    private JComponent buildTable() {
        final JPanel table = new UiStyle.Card(new BorderLayout(), 12);
        table.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));

        final JPanel head = new JPanel(new ColumnsLayout());
        head.setBackground(UiStyle.HEADER_BAND);
        head.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.BORDER),
                UiStyle.pad(0, 20, 0, 20)));
        UiStyle.size(head, 600, 40);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, UiStyle.px(40)));
        head.add(cell(caption("ACCOUNT"), GridBagConstraints.WEST));
        head.add(cell(caption("ROLE"), GridBagConstraints.WEST));
        head.add(cell(caption("STATUS"), GridBagConstraints.WEST));
        head.add(cell(caption("ACTIONS"), GridBagConstraints.EAST));
        table.add(head, BorderLayout.NORTH);

        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        rowsPanel.setBackground(Color.WHITE);
        final JPanel rowsHolder = new JPanel(new BorderLayout());
        rowsHolder.setBackground(Color.WHITE);
        rowsHolder.add(rowsPanel, BorderLayout.NORTH);
        final JScrollPane scroll = new JScrollPane(rowsHolder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(ROW_HEIGHT / 3);
        table.add(scroll, BorderLayout.CENTER);
        return table;
    }

    private static JLabel caption(String text) {
        return UiStyle.label(text, Font.BOLD, 12, UiStyle.MUTED);
    }

    /** Wraps a cell's content so it sits vertically centred at one side of its column. */
    private static JComponent cell(JComponent content, int anchor) {
        final JPanel cell = UiStyle.clear(new GridBagLayout());
        final GridBagConstraints at = new GridBagConstraints();
        at.anchor = anchor;
        at.weightx = 1;
        cell.add(content, at);
        return cell;
    }

    // ------------------------------------------------------------------
    // Rows
    // ------------------------------------------------------------------

    /** The controls of one listed account. */
    private static final class AccountRow {
        private final JComboBox<String> rolePicker;
        private final JComponent saveButton;
        private final Runnable saveRole;
        private final JButton actionButton;
        private final Runnable action;

        AccountRow(JComboBox<String> rolePicker, JComponent saveButton, Runnable saveRole,
                   JButton actionButton, Runnable action) {
            this.rolePicker = rolePicker;
            this.saveButton = saveButton;
            this.saveRole = saveRole;
            this.actionButton = actionButton;
            this.action = action;
        }
    }

    private void rebuildRows(List<AccountData> accounts) {
        rebuilding = true;
        try {
            rowsPanel.removeAll();
            rows.clear();
            listedLines.clear();
            if (accounts.isEmpty()) {
                final JPanel empty = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, UiStyle.px(20), UiStyle.px(20)));
                empty.add(UiStyle.label(NO_ACCOUNTS, Font.PLAIN, 14, UiStyle.MUTED));
                rowsPanel.add(empty);
                listedLines.add(NO_ACCOUNTS);
            }
            final String me = session.getCurrentUsername();
            for (AccountData account : accounts) {
                rowsPanel.add(buildRow(account, account.getUsername().equals(me)));
                listedLines.add(line(account));
            }
        }
        finally {
            rebuilding = false;
        }
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    private JComponent buildRow(AccountData account, boolean isSelf) {
        final JPanel row = new JPanel(new ColumnsLayout());
        row.setBackground(Color.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.ROW_RULE),
                UiStyle.pad(0, 20, 0, 20)));
        row.setPreferredSize(new Dimension(UiStyle.px(600), ROW_HEIGHT));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, ROW_HEIGHT));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        final Color nameInk = account.isActive() ? UiStyle.INK : UiStyle.MUTED;
        final JPanel who = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, UiStyle.px(12), 0));
        final InitialsAvatar avatar = new InitialsAvatar(34, 13);
        avatar.show(account.getDisplayName(), account.getUsername(), account.isActive());
        who.add(avatar);
        final JPanel names = UiStyle.clear(null);
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));
        names.add(UiStyle.label(account.getDisplayName(), Font.BOLD, 14, nameInk));
        names.add(UiStyle.label(account.getUsername(), Font.PLAIN, 12, UiStyle.MUTED));
        who.add(names);
        row.add(cell(who, GridBagConstraints.WEST));

        row.add(cell(new RoleBadge(account.getRole()), GridBagConstraints.WEST));

        final Color statusInk = account.isActive() ? UiStyle.SUCCESS : UiStyle.MUTED;
        final JLabel status = UiStyle.label(account.isActive() ? "Active" : "Deactivated",
                Font.PLAIN, 13, statusInk);
        status.setIcon(new Dot(statusInk));
        status.setIconTextGap(UiStyle.px(6));
        row.add(cell(status, GridBagConstraints.WEST));

        // A box rather than a flow, so a narrow column cannot wrap the button out of sight.
        final JPanel actions = UiStyle.clear(null);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JComboBox<String> rolePicker = null;
        JPanel saveHolder = null;
        Runnable saveRole = null;
        JButton actionButton = null;
        Runnable action = null;
        if (isSelf) {
            actions.add(UiStyle.label("This is you", Font.PLAIN, 13, UiStyle.MUTED));
        }
        else {
            final String username = account.getUsername();
            final String stored = account.getRole().name();
            final JComboBox<String> picker = picker();
            picker.setSelectedItem(stored);
            picker.getAccessibleContext().setAccessibleName("Role for " + username);

            // Save appears only while the picker differs from the stored role, so a
            // stray pick in the list never re-roles anybody by itself.
            final JButton save = UiStyle.height(UiStyle.primaryButton("Save"), 34);
            save.setFont(UiStyle.font(Font.BOLD, 13));
            save.getAccessibleContext().setAccessibleName("Save the role for " + username);
            saveRole = () -> {
                final Object chosen = picker.getSelectedItem();
                if (chosen != null && !stored.equals(chosen)) {
                    changeUserRoleController.execute(username, chosen.toString());
                }
            };
            final Runnable pressSave = saveRole;
            save.addActionListener(e -> pressSave.run());
            saveHolder = UiStyle.clear(null);
            saveHolder.setLayout(new BoxLayout(saveHolder, BoxLayout.X_AXIS));
            saveHolder.add(UiStyle.hgap(8));
            saveHolder.add(save);
            saveHolder.setVisible(false);
            final JPanel holder = saveHolder;
            picker.addActionListener(e -> {
                if (!rebuilding) {
                    holder.setVisible(!stored.equals(picker.getSelectedItem()));
                    actions.revalidate();
                    actions.repaint();
                }
            });
            rolePicker = picker;
            if (account.isActive()) {
                actionButton = UiStyle.outlinedButton("Deactivate", UiStyle.DANGER_BORDER, UiStyle.DANGER);
                action = () -> deactivateUserController.execute(username);
            }
            else {
                actionButton = UiStyle.outlinedButton("Reactivate", new Color(0xB9CBF2),
                        UiStyle.ACCENT_DARK);
                action = () -> reactivateUserController.execute(username);
            }
            actionButton.setFont(UiStyle.font(Font.BOLD, 13));
            UiStyle.height(actionButton, 34);
            final Runnable press = action;
            actionButton.addActionListener(e -> press.run());
            actions.add(picker);
            actions.add(saveHolder);
            actions.add(UiStyle.hgap(8));
            actions.add(actionButton);
        }
        row.add(cell(actions, GridBagConstraints.EAST));

        rows.put(account.getUsername(),
                new AccountRow(rolePicker, saveHolder, saveRole, actionButton, action));
        return row;
    }

    private static JComboBox<String> picker() {
        final Role[] roles = Role.values();
        final String[] names = new String[roles.length];
        for (int i = 0; i < roles.length; i++) {
            names[i] = roles[i].name();
        }
        final JComboBox<String> picker = new JComboBox<>(names);
        picker.setFont(UiStyle.font(Font.PLAIN, 13));
        UiStyle.dropDown(picker, 112, 34);
        return picker;
    }

    /** One line of the account list as text: who the account is, its role and its status. */
    private static String line(AccountData account) {
        return account.getUsername() + " - " + account.getDisplayName() + " - "
                + account.getRole() + (account.isActive() ? " - active" : " - deactivated");
    }

    private void updateCounts(List<AccountData> accounts) {
        int admins = 0;
        int deactivated = 0;
        for (AccountData account : accounts) {
            if (!account.isActive()) {
                deactivated++;
            }
            else if (account.getRole() == Role.ADMIN) {
                admins++;
            }
        }
        accountCount.setText(Integer.toString(accounts.size()));
        adminCount.setText(Integer.toString(admins));
        deactivatedCount.setText(Integer.toString(deactivated));
    }

    // ------------------------------------------------------------------
    // New account form
    // ------------------------------------------------------------------
    private JPanel buildCreateOverlay() {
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

        final JPanel card = new UiStyle.Card(new BorderLayout(), 14);
        card.setBorder(UiStyle.pad(28, 28, 28, 28));
        final JPanel form = new UiStyle.Column(384);

        final JPanel titleRow = UiStyle.clear(new BorderLayout());
        titleRow.add(UiStyle.label("New account", Font.BOLD, 18, UiStyle.INK), BorderLayout.WEST);
        final JButton close = UiStyle.linkButton("Close");
        close.setFont(UiStyle.font(Font.PLAIN, 13));
        close.setForeground(UiStyle.MUTED);
        close.addActionListener(e -> closeCreateForm());
        titleRow.add(close, BorderLayout.EAST);
        form.add(titleRow);
        form.add(UiStyle.gap(16));

        form.add(pair(UiStyle.fieldBlock("Username", usernameField),
                UiStyle.fieldBlock("Display name (optional)", displayNameField)));
        form.add(UiStyle.gap(12));
        form.add(pair(UiStyle.fieldBlock("Password", passwordField),
                UiStyle.fieldBlock("Repeat password", repeatPasswordField)));
        form.add(UiStyle.gap(12));
        newRoleBox.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(newRoleBox, 120, 40);
        newRoleBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, UiStyle.px(40)));
        form.add(UiStyle.fieldBlock("Role", newRoleBox));
        form.add(UiStyle.gap(12));
        form.add(UiStyle.label("Passwords need " + AccountRules.PASSWORD_MIN + " to "
                + AccountRules.PASSWORD_MAX + " characters.", Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.label("Usernames are unique regardless of capital letters.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(12));
        form.add(createBanner);
        form.add(UiStyle.gap(6));

        final JButton cancel = UiStyle.secondaryButton("Cancel");
        cancel.addActionListener(e -> closeCreateForm());
        final JButton create = UiStyle.primaryButton("Create account");
        create.addActionListener(e -> onCreate());
        final JPanel buttons = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, UiStyle.px(10), 0));
        buttons.add(cancel);
        buttons.add(create);
        form.add(buttons);

        card.add(form, BorderLayout.CENTER);
        scrim.add(card);
        return scrim;
    }

    private static JComponent pair(JComponent left, JComponent right) {
        final JPanel row = UiStyle.clear(new GridLayout(1, 2, UiStyle.px(12), 0));
        row.add(left);
        row.add(right);
        return row;
    }

    private void openCreateForm() {
        createBanner.clear();
        createOverlay.setVisible(true);
        usernameField.requestFocusInWindow();
        revalidate();
        repaint();
    }

    private void closeCreateForm() {
        createOverlay.setVisible(false);
        createBanner.clear();
        repaint();
    }

    // ------------------------------------------------------------------
    // Behaviour
    // ------------------------------------------------------------------

    /** Presses Create account in the New account form. */
    void onCreate() {
        createUserController.execute(usernameField.getText(), displayNameField.getText(),
                new String(passwordField.getPassword()),
                new String(repeatPasswordField.getPassword()),
                (String) newRoleBox.getSelectedItem());
    }

    /** Presses Refresh: reloads the account list. */
    void onRefresh() {
        listAccountsController.execute();
    }

    /**
     * Empties the page and asks for the list again whenever somebody signs in or
     * out.
     *
     * The page does not decide who may read accounts: the read use case checks the
     * caller and the presenter reports the outcome, so a stale list cannot be kept
     * on screen by a view that guessed wrong. Emptying first also means the next
     * user never sees the previous one's accounts or a half-typed form, even if the
     * read fails.
     *
     * @param evt the session change
     */
    private void onSessionChanged(PropertyChangeEvent evt) {
        if (!"session".equals(evt.getPropertyName())) {
            return;
        }
        clearCreateFields();
        closeCreateForm();
        viewModel.clear();
        listAccountsController.execute();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        refresh();
    }

    /** Redraws the counts and the rows, then shows the latest message. */
    private void refresh() {
        final List<AccountData> accounts = viewModel.getAccounts();
        updateCounts(accounts);
        rebuildRows(accounts);

        final String error = viewModel.getErrorMessage();
        if (!error.isEmpty()) {
            if (createOverlay.isVisible()) {
                createBanner.showError(error);
            }
            else {
                messageBanner.showError(error);
            }
            return;
        }
        final String success = viewModel.getSuccessMessage();
        if (!success.isEmpty()) {
            messageBanner.showSuccess(success);
            clearCreateFields();
            closeCreateForm();
            return;
        }
        messageBanner.clear();
    }

    private void clearCreateFields() {
        usernameField.setText("");
        displayNameField.setText("");
        passwordField.setText("");
        repeatPasswordField.setText("");
        newRoleBox.setSelectedItem(Role.PLAYER.name());
    }

    // ------------------------------------------------------------------
    // Painted pieces
    // ------------------------------------------------------------------

    /** Gives every child the whole page, so the New account form can lie over it. */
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

    /**
     * Lays a row's cells out by share of the width, so the header and every row
     * line up whatever each cell's content asks for.
     */
    private static final class ColumnsLayout implements LayoutManager {

        private static final int GAP = UiStyle.px(12);

        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            final Insets in = parent.getInsets();
            int height = 0;
            for (Component child : parent.getComponents()) {
                height = Math.max(height, child.getPreferredSize().height);
            }
            return new Dimension(UiStyle.px(600) + in.left + in.right, height + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }

        @Override
        public void layoutContainer(Container parent) {
            final Insets in = parent.getInsets();
            final int count = Math.min(parent.getComponentCount(), COLUMNS.length);
            final int width = parent.getWidth() - in.left - in.right - GAP * (count - 1);
            final int height = parent.getHeight() - in.top - in.bottom;
            double total = 0;
            for (int i = 0; i < count; i++) {
                total += COLUMNS[i];
            }
            int x = in.left;
            for (int i = 0; i < count; i++) {
                final int w = (int) Math.round(width * COLUMNS[i] / total);
                parent.getComponent(i).setBounds(x, in.top, w, height);
                x += w + GAP;
            }
        }
    }

    /** The small dot before a status. */
    private static final class Dot implements Icon {

        private final Color colour;

        Dot(Color colour) {
            this.colour = colour;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            final Graphics2D g2 = UiStyle.smooth(g);
            g2.setColor(colour);
            g2.fillOval(x, y, UiStyle.px(7), UiStyle.px(7));
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return UiStyle.px(7);
        }

        @Override
        public int getIconHeight() {
            return UiStyle.px(7);
        }
    }

    // ------------------------------------------------------------------
    // Test seams: package-private so tests can drive the page without a mouse.
    // ------------------------------------------------------------------

    /**
     * Types the New account form the way a user would.
     *
     * @param username       the new username
     * @param displayName    the display name, possibly empty
     * @param password       the chosen password
     * @param repeatPassword the same password again
     */
    void typeNewAccount(String username, String displayName, String password,
                        String repeatPassword) {
        usernameField.setText(username);
        displayNameField.setText(displayName);
        passwordField.setText(password);
        repeatPasswordField.setText(repeatPassword);
    }

    /**
     * Chooses the role for a new account.
     *
     * @param roleName the role to select
     */
    void selectNewRole(String roleName) {
        newRoleBox.setSelectedItem(roleName);
    }

    /** Presses New account. */
    void clickNewAccount() {
        openCreateForm();
    }

    /** Presses Cancel in the New account form. */
    void clickCancelCreate() {
        closeCreateForm();
    }

    /**
     * Says whether the New account form is open.
     *
     * @return true while it lies over the page
     */
    boolean isCreateFormOpen() {
        return createOverlay.isVisible();
    }

    /** Presses Create account the way a test would. */
    void clickCreate() {
        onCreate();
    }

    /** Presses Refresh the way a test would. */
    void clickRefresh() {
        onRefresh();
    }

    /**
     * Picks a role in one account's row, the way an administrator would. Nothing is
     * sent until Save is pressed.
     *
     * @param username the account's row
     * @param roleName the role to pick
     */
    void chooseRole(String username, String roleName) {
        rows.get(username).rolePicker.setSelectedItem(roleName);
    }

    /**
     * Presses Save in one account's row.
     *
     * @param username the account's row
     */
    void clickSaveRole(String username) {
        rows.get(username).saveRole.run();
    }

    /**
     * Says whether one row's Save button is showing.
     *
     * @param username the account's row
     * @return true while its picker differs from the stored role
     */
    boolean isSaveShown(String username) {
        return rows.get(username).saveButton.isVisible();
    }

    /**
     * Reads back the role an account's row shows.
     *
     * @param username the account's row
     * @return the role in its picker
     */
    String roleShown(String username) {
        return String.valueOf(rows.get(username).rolePicker.getSelectedItem());
    }

    /**
     * Presses the Deactivate or Reactivate button in one account's row.
     *
     * @param username the account's row
     */
    void clickAccountAction(String username) {
        rows.get(username).action.run();
    }

    /**
     * Reads back the label of one row's action button.
     *
     * @param username the account's row
     * @return Deactivate or Reactivate
     */
    String accountAction(String username) {
        return rows.get(username).actionButton.getText();
    }

    /**
     * Says whether one row offers controls; the signed-in administrator's does not.
     *
     * @param username the account's row
     * @return true when the row has a role picker and an action button
     */
    boolean hasControls(String username) {
        return rows.get(username).rolePicker != null;
    }

    /**
     * Reads back the three counts above the table.
     *
     * @return accounts, active administrators and deactivated, as one string
     */
    String counts() {
        return "accounts=" + accountCount.getText() + " admins=" + adminCount.getText()
                + " deactivated=" + deactivatedCount.getText();
    }

    /**
     * Reads back the page's message line.
     *
     * @return the message currently shown, or a single space
     */
    String status() {
        return messageBanner.message();
    }

    /**
     * Reads back the New account form's message line.
     *
     * @return the message currently shown there, or a single space
     */
    String createStatus() {
        return createBanner.message();
    }

    /**
     * Reads back the listed accounts as text, one line each.
     *
     * @return the lines currently listed
     */
    String listedAccounts() {
        return String.join("\n", listedLines);
    }
}
