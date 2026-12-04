package view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

import interface_adapter.browse_events.BrowseEventsController;
import interface_adapter.browse_events.BrowseEventsViewModel;

/**
 * The Events page: every event of the signed-in user's teams as a list, with
 * filters by type and team. Clicking a row opens its details.
 *
 * The filters are only read here and sent to the controller; the use case does
 * the filtering, so this view only ever holds the rows it shows.
 *
 * Colours, fonts and controls come from {@link UiStyle}, so the page matches the
 * account and roster pages. UiStyle has nothing for a JTable, so the header band
 * and row look are set up here in the same colours as the Manage Users table.
 */
public class EventsListView extends JPanel implements PropertyChangeListener {

    private static final String[] TYPE_LABELS = {"All types", "Practices", "Games"};
    private static final String[] TYPE_VALUES = {null, "PRACTICE", "GAME"};
    private static final String[] COLUMNS = {"Date", "Time", "Event", "Team", "Location", "Status"};
    private static final int STATUS_COLUMN = 5;

    private static final String TABLE_CARD = "table";
    private static final String MESSAGE_CARD = "message";

    private BrowseEventsController controller;
    private BrowseEventsViewModel viewModel;
    private Consumer<String> onOpenEvent;

    private final JComboBox<String> typeBox = new JComboBox<>(TYPE_LABELS);
    private final JComboBox<TeamItem> teamBox = new JComboBox<>();
    // Set while the team box is refilled, so that doesn't fire a new request.
    private boolean updatingFilters;

    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    // Event id and cancelled flag for each table row, in the same order.
    private final List<String> rowEventIds = new ArrayList<>();
    private final List<Boolean> rowCancelled = new ArrayList<>();
    private java.util.Map<String, String> rainRiskFlags = java.util.Map.of();

    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JLabel messageLabel = new JLabel(" ", SwingConstants.CENTER);

    /** Builds the page. It shows nothing until a controller is connected. */
    public EventsListView() {
        setLayout(new BorderLayout(0, UiStyle.px(20)));
        setBackground(UiStyle.PAGE);
        setBorder(UiStyle.pad(28, 32, 28, 32));

        add(buildHeader(), BorderLayout.NORTH);

        table.setFont(UiStyle.font(Font.PLAIN, 14));
        table.setRowHeight(UiStyle.px(44));
        table.setShowVerticalLines(false);
        table.setGridColor(UiStyle.ROW_RULE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(UiStyle.ACCENT_TINT);
        table.setSelectionForeground(UiStyle.ACCENT_DARK);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        styleHeader(table.getTableHeader());
        table.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        table.setDefaultRenderer(Object.class, new RowRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                final int row = table.rowAtPoint(e.getPoint());
                if (row >= 0 && onOpenEvent != null) {
                    onOpenEvent.accept(rowEventIds.get(row));
                }
            }
        });

        final JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(UiStyle.px(44) / 3);

        messageLabel.setFont(UiStyle.font(Font.PLAIN, 15));
        messageLabel.setForeground(UiStyle.MUTED);

        body.setOpaque(false);
        body.add(scroll, TABLE_CARD);
        body.add(messageLabel, MESSAGE_CARD);

        // The one-pixel inset leaves the card's rounded outline visible around the table.
        final JPanel card = new UiStyle.Card(new BorderLayout(), 12);
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, UiStyle.px(10), 1));
        card.add(body, BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);

        // Reload whenever the page comes on screen, so changes made elsewhere
        // (a new event, a different user) show up. The team filter goes back
        // to "all", since a different user may not be on the team picked before.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                updatingFilters = true;
                teamBox.setSelectedItem(TeamItem.ALL);
                updatingFilters = false;
                refresh();
            }
        });
        UiStyle.relayoutWhenShown(this);
    }

    private JComponent buildHeader() {
        final JPanel titles = UiStyle.stack();
        titles.add(UiStyle.label("Events", Font.BOLD, 24, UiStyle.INK));
        titles.add(UiStyle.gap(4));
        titles.add(UiStyle.label("Every practice and game for your teams. Click a row to open it.",
                Font.PLAIN, 14, UiStyle.MUTED));

        typeBox.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(typeBox, 140, 40);
        typeBox.getAccessibleContext().setAccessibleName("Event type");
        teamBox.setFont(UiStyle.font(Font.PLAIN, 14));
        UiStyle.dropDown(teamBox, 220, 40);
        teamBox.getAccessibleContext().setAccessibleName("Team");

        final JPanel filters = UiStyle.clear(new FlowLayout(FlowLayout.RIGHT, UiStyle.px(8), 0));
        filters.add(filterLabel("Type", typeBox));
        filters.add(typeBox);
        filters.add(UiStyle.hgap(8));
        filters.add(filterLabel("Team", teamBox));
        filters.add(teamBox);

        final JPanel header = UiStyle.clear(new BorderLayout(UiStyle.px(16), 0));
        header.add(titles, BorderLayout.CENTER);
        header.add(filters, BorderLayout.EAST);

        teamBox.addItem(TeamItem.ALL);
        typeBox.addActionListener(e -> {
            if (!updatingFilters) {
                refresh();
            }
        });
        teamBox.addActionListener(e -> {
            if (!updatingFilters) {
                refresh();
            }
        });
        return header;
    }

    /**
     * Connects the page to the Browse Events use case.
     *
     * @param browseController asked for events whenever the page or a filter changes
     * @param browseViewModel  observed for the rows to show
     */
    public void setBrowseEventsController(BrowseEventsController browseController,
                                          BrowseEventsViewModel browseViewModel) {
        this.controller = browseController;
        this.viewModel = browseViewModel;
        browseViewModel.addPropertyChangeListener(this);
    }

    /**
     * Sets what happens when a row is clicked.
     *
     * @param onOpenEvent receives the clicked event's id
     */
    public void setOnOpenEvent(Consumer<String> onOpenEvent) {
        this.onOpenEvent = onOpenEvent;
    }

    /**
     * Forgets everything loaded for the previous user: the rows, the message,
     * both filters and the previous user's teams. Called when the session changes.
     *
     * Nothing is requested here. The page reloads the next time it comes on
     * screen, under whoever is signed in by then.
     */
    public void reset() {
        tableModel.setRowCount(0);
        rowEventIds.clear();
        rowCancelled.clear();
        updatingFilters = true;
        typeBox.setSelectedIndex(0);
        teamBox.removeAllItems();
        teamBox.addItem(TeamItem.ALL);
        updatingFilters = false;
        messageLabel.setText(" ");
        cards.show(body, TABLE_CARD);
    }

    /** Reloads the list with the current filters. */
    public void refresh() {
        if (controller == null) {
            return;
        }
        final TeamItem team = (TeamItem) teamBox.getSelectedItem();
        controller.execute(TYPE_VALUES[typeBox.getSelectedIndex()],
                team == null ? null : team.teamId);
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (!viewModel.isError()) {
            refillTeams(viewModel.getTeams());
        }

        tableModel.setRowCount(0);
        rowEventIds.clear();
        rowCancelled.clear();
        for (BrowseEventsViewModel.Entry entry : viewModel.getEntries()) {
            tableModel.addRow(new Object[] {
                entry.getDate(), entry.getTime(), entry.getTitle(), entry.getTeamName(),
                entry.getLocation(), entry.isCancelled() ? "Cancelled"
                        : rainRiskFlags.getOrDefault(entry.getEventId(), ""),
            });
            rowEventIds.add(entry.getEventId());
            rowCancelled.add(entry.isCancelled());
        }

        if (viewModel.getEntries().isEmpty()) {
            messageLabel.setText(viewModel.getMessage());
            messageLabel.setForeground(viewModel.isError() ? UiStyle.DANGER : UiStyle.MUTED);
            cards.show(body, MESSAGE_CARD);
        }
        else {
            cards.show(body, TABLE_CARD);
        }
    }

    /** Updates forecast status while keeping cancellation status visible. */
    public void setRainRiskFlags(java.util.Map<String, String> flags) {
        rainRiskFlags = java.util.Map.copyOf(flags);
        for (int row = 0; row < rowEventIds.size(); row++) {
            tableModel.setValueAt(rowCancelled.get(row) ? "Cancelled"
                    : rainRiskFlags.getOrDefault(rowEventIds.get(row), ""), row, STATUS_COLUMN);
        }
    }

    /** Rebuilds the team filter, keeping the current choice if it still exists. */
    private void refillTeams(List<BrowseEventsViewModel.TeamChoice> teams) {
        final TeamItem selected = (TeamItem) teamBox.getSelectedItem();
        final String selectedId = selected == null ? null : selected.teamId;

        updatingFilters = true;
        teamBox.removeAllItems();
        teamBox.addItem(TeamItem.ALL);
        for (BrowseEventsViewModel.TeamChoice team : teams) {
            final TeamItem item = new TeamItem(team.getTeamId(), team.getName());
            teamBox.addItem(item);
            if (team.getTeamId().equals(selectedId)) {
                teamBox.setSelectedItem(item);
            }
        }
        updatingFilters = false;
    }

    private static JLabel filterLabel(String text, JComponent filter) {
        final JLabel label = new JLabel(text);
        label.setFont(UiStyle.font(Font.BOLD, 13));
        label.setForeground(UiStyle.MUTED);
        label.setLabelFor(filter);
        return label;
    }

    /** The header band from the Manage Users table: tinted, upper-case muted captions, one rule. */
    private static void styleHeader(JTableHeader header) {
        final DefaultTableCellRenderer captions = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                super.getTableCellRendererComponent(tbl, value, false, false, row, column);
                setText(value == null ? "" : value.toString().toUpperCase(java.util.Locale.ROOT));
                setFont(UiStyle.font(Font.BOLD, 12));
                setForeground(UiStyle.MUTED);
                setBackground(UiStyle.HEADER_BAND);
                setBorder(UiStyle.pad(0, 12, 0, 12));
                return this;
            }
        };
        header.setDefaultRenderer(captions);
        header.setBackground(UiStyle.HEADER_BAND);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.BORDER));
        header.setPreferredSize(new Dimension(UiStyle.px(600), UiStyle.px(40)));
    }

    /** Greys out cancelled rows and shows their status in red. */
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            final Component cell = super.getTableCellRendererComponent(
                    tbl, value, isSelected, false, row, column);
            if (!isSelected) {
                final boolean cancelled = row < rowCancelled.size() && rowCancelled.get(row);
                cell.setBackground(Color.WHITE);
                if (column == STATUS_COLUMN && cancelled) {
                    cell.setForeground(UiStyle.DANGER);
                }
                else {
                    cell.setForeground(cancelled ? UiStyle.MUTED : UiStyle.INK);
                }
            }
            setBorder(UiStyle.pad(0, 12, 0, 12));
            return cell;
        }
    }

    /** An entry in the team filter; a null id means all of the user's teams. */
    private static final class TeamItem {
        static final TeamItem ALL = new TeamItem(null, "All my teams");

        private final String teamId;
        private final String label;

        TeamItem(String teamId, String label) {
            this.teamId = teamId;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
