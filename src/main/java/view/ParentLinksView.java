package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.HierarchyEvent;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import entity.Role;
import interface_adapter.Session;
import interface_adapter.link_parent_to_player.LinkParentToPlayerController;
import interface_adapter.link_parent_to_player.LinkParentToPlayerViewModel;
import use_case.link_parent_to_player.LinkParentToPlayerOutputData;

/** Administrator page for managing approved parent and player relationships. */
public class ParentLinksView extends JPanel {
    private final LinkParentToPlayerController controller;
    private final LinkParentToPlayerViewModel viewModel;
    private final Session session;
    private final JComboBox<AccountOption> parents = new JComboBox<>();
    private final JComboBox<AccountOption> players = new JComboBox<>();
    private final DefaultListModel<LinkOption> links = new DefaultListModel<>();
    private final JList<LinkOption> linkList = new JList<>(links);
    private final JLabel feedback = CommunicationPageStyle.feedback();
    private final JLabel count = UiStyle.label("Approved links (0)", Font.BOLD, 16, UiStyle.INK);
    private final JButton link = UiStyle.primaryButton("Link accounts");
    private final JButton unlink = UiStyle.outlinedButton("Unlink accounts", UiStyle.DANGER_BORDER, UiStyle.DANGER);
    private final JButton refreshButton = UiStyle.secondaryButton("Refresh");
    private boolean updating;

    public ParentLinksView(LinkParentToPlayerController controller,
                           LinkParentToPlayerViewModel viewModel, Session session) {
        this.controller = controller;
        this.viewModel = viewModel;
        this.session = session;

        final JPanel content = ScrollablePage.addTo(this, 16);
        final JPanel header = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        final JPanel heading = UiStyle.stack();
        heading.add(UiStyle.label("Parent links", Font.BOLD, 24, UiStyle.INK));
        heading.add(UiStyle.gap(4));
        heading.add(UiStyle.label("Manage which players a parent can follow.", Font.PLAIN, 14, UiStyle.MUTED));
        header.add(heading, BorderLayout.CENTER);
        refreshButton.setIcon(new LineIcon(LineIcon.Kind.REFRESH, UiStyle.px(16), UiStyle.INK));
        refreshButton.addActionListener(event -> refresh());
        final JPanel refreshActions = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        refreshActions.add(refreshButton);
        header.add(refreshActions, BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        final JPanel body = UiStyle.clear(new BorderLayout(0, UiStyle.px(16)));
        body.add(buildLinkCard(), BorderLayout.NORTH);
        body.add(buildLinksCard(), BorderLayout.CENTER);
        body.add(feedback, BorderLayout.SOUTH);
        content.add(body, BorderLayout.CENTER);

        viewModel.addPropertyChangeListener(event -> render());
        session.addPropertyChangeListener(event -> {
            viewModel.clear();
            refresh();
        });
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                refresh();
            }
        });
        viewModel.clear();
        refresh();
    }

    private JPanel buildLinkCard() {
        final JPanel card = CommunicationPageStyle.card();
        card.add(UiStyle.label("Add a relationship", Font.BOLD, 16, UiStyle.INK), BorderLayout.NORTH);
        parents.setName("parentLinkParent");
        players.setName("parentLinkPlayer");
        parents.getAccessibleContext().setAccessibleName("Parent account");
        players.getAccessibleContext().setAccessibleName("Player account");
        L2FormStyles.dropDown(parents, 240, 40);
        L2FormStyles.dropDown(players, 240, 40);
        final JPanel selectors = UiStyle.clear(new GridLayout(1, 2, UiStyle.px(16), 0));
        selectors.add(UiStyle.fieldBlock("Parent account", parents));
        selectors.add(UiStyle.fieldBlock("Player account", players));
        card.add(selectors, BorderLayout.CENTER);
        link.setName("parentLinkSave");
        link.addActionListener(event -> linkAccounts());
        final JPanel actions = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.add(link);
        card.add(actions, BorderLayout.SOUTH);
        parents.addActionListener(event -> accountChanged());
        players.addActionListener(event -> accountChanged());
        return card;
    }

    private JPanel buildLinksCard() {
        final JPanel card = CommunicationPageStyle.card();
        final JPanel header = UiStyle.stack();
        header.add(count);
        header.add(UiStyle.gap(4));
        header.add(UiStyle.label("Select an existing relationship to remove it.", Font.PLAIN, 13, UiStyle.MUTED));
        card.add(header, BorderLayout.NORTH);
        linkList.setName("parentLinkList");
        linkList.getAccessibleContext().setAccessibleName("Approved parent and player links");
        linkList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        linkList.setFont(UiStyle.font(Font.PLAIN, 14));
        linkList.setBackground(Color.WHITE);
        linkList.setForeground(UiStyle.INK);
        linkList.setSelectionBackground(UiStyle.ACCENT_TINT);
        linkList.setSelectionForeground(UiStyle.ACCENT_DARK);
        linkList.setFixedCellHeight(UiStyle.px(40));
        linkList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                           boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                putClientProperty("html.disable", Boolean.TRUE);
                setBorder(UiStyle.pad(6, 10, 6, 10));
                setFont(UiStyle.font(Font.PLAIN, 14));
                return this;
            }
        });
        linkList.addListSelectionListener(event -> {
            if (!updating && !event.getValueIsAdjusting()) {
                final LinkOption selected = linkList.getSelectedValue();
                if (selected != null) {
                    updating = true;
                    try {
                        select(parents, selected.row().parentUsername());
                        select(players, selected.row().playerUsername());
                    }
                    finally {
                        updating = false;
                    }
                }
                updateButtons();
            }
        });
        final JScrollPane scroll = new JScrollPane(linkList);
        L2FormStyles.scrollPane(scroll);
        scroll.setPreferredSize(new Dimension(UiStyle.px(480), UiStyle.px(240)));
        card.add(scroll, BorderLayout.CENTER);
        unlink.setName("parentLinkDelete");
        unlink.addActionListener(event -> unlinkAccounts());
        final JPanel actions = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.add(unlink);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private boolean isAdministrator() {
        return session.isLoggedIn() && session.getCurrentRole() == Role.ADMIN;
    }

    private void refresh() {
        if (isAdministrator()) {
            controller.execute("load", null, null);
        }
    }

    private void accountChanged() {
        if (!updating) {
            linkList.clearSelection();
            updateButtons();
        }
    }

    private void linkAccounts() {
        final AccountOption parent = (AccountOption) parents.getSelectedItem();
        final AccountOption player = (AccountOption) players.getSelectedItem();
        if (isAdministrator() && parent != null && player != null) {
            controller.execute("link", parent.row().username(), player.row().username());
        }
    }

    private void unlinkAccounts() {
        final LinkOption selected = linkList.getSelectedValue();
        if (isAdministrator() && selected != null) {
            controller.execute("unlink", selected.row().parentUsername(), selected.row().playerUsername());
        }
    }

    private void updateButtons() {
        final boolean canEdit = isAdministrator() && viewModel.getData() != null;
        parents.setEnabled(canEdit && parents.getItemCount() > 0);
        players.setEnabled(canEdit && players.getItemCount() > 0);
        link.setEnabled(canEdit && parents.getSelectedItem() != null && players.getSelectedItem() != null);
        unlink.setEnabled(canEdit && linkList.getSelectedValue() != null);
        linkList.setEnabled(canEdit);
        refreshButton.setEnabled(isAdministrator());
    }

    private void render() {
        final LinkParentToPlayerOutputData data = isAdministrator() ? viewModel.getData() : null;
        final AccountOption previousParent = (AccountOption) parents.getSelectedItem();
        final AccountOption previousPlayer = (AccountOption) players.getSelectedItem();
        updating = true;
        try {
            parents.removeAllItems();
            players.removeAllItems();
            links.clear();
            if (data != null) {
                data.parents().forEach(row -> parents.addItem(new AccountOption(row)));
                data.players().forEach(row -> players.addItem(new AccountOption(row)));
                data.links().forEach(row -> links.addElement(new LinkOption(row)));
                if (previousParent != null) {
                    select(parents, previousParent.row().username());
                }
                if (previousPlayer != null) {
                    select(players, previousPlayer.row().username());
                }
            }
            // Removal always requires an explicit row selection, even after refresh.
            linkList.clearSelection();
        }
        finally {
            updating = false;
        }
        count.setText("Approved links (" + links.size() + ")");
        updateButtons();
        if (!isAdministrator()) {
            CommunicationPageStyle.showFeedback(feedback, "", UiStyle.MUTED);
        }
        else if (!viewModel.getErrorMessage().isEmpty()) {
            CommunicationPageStyle.showFeedback(feedback, viewModel.getErrorMessage(), UiStyle.DANGER);
        }
        else if (data != null && !data.message().isEmpty()) {
            CommunicationPageStyle.showFeedback(feedback, data.message(), UiStyle.SUCCESS);
        }
        else if (parents.getItemCount() == 0 || players.getItemCount() == 0) {
            CommunicationPageStyle.showFeedback(feedback,
                    "Create parent and player accounts before linking them.", UiStyle.MUTED);
        }
        else if (links.isEmpty()) {
            CommunicationPageStyle.showFeedback(feedback, "No parent/player links yet.", UiStyle.MUTED);
        }
        else {
            CommunicationPageStyle.showFeedback(feedback, "", UiStyle.MUTED);
        }
        revalidate();
        repaint();
    }

    private static void select(JComboBox<AccountOption> selector, String username) {
        for (int index = 0; index < selector.getItemCount(); index++) {
            if (selector.getItemAt(index).row().username().equals(username)) {
                selector.setSelectedIndex(index);
                return;
            }
        }
        selector.setSelectedIndex(-1);
    }

    private record AccountOption(LinkParentToPlayerOutputData.AccountRow row) {
        @Override
        public String toString() {
            return row.displayName() + " (" + row.username() + ")";
        }
    }

    private record LinkOption(LinkParentToPlayerOutputData.LinkRow row) {
        @Override
        public String toString() {
            return row.parentName() + " (" + row.parentUsername() + ") → "
                    + row.playerName() + " (" + row.playerUsername() + ")";
        }
    }
}
