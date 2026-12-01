package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.HierarchyEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import entity.AttendanceRecord;
import entity.Role;
import interface_adapter.Session;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryController;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryViewModel;
import interface_adapter.view_stats.ViewStatsController;
import interface_adapter.view_stats.ViewStatsViewModel;
import use_case.view_attendance_history.AttendanceHistoryRow;
import use_case.view_stats.ViewStatsOutputData;

/** Player-only read-only attendance summary and history. */
public final class MyStatsView extends JPanel {
    public MyStatsView(ViewAttendanceHistoryController historyController,
            ViewAttendanceHistoryViewModel historyModel,
            ViewStatsController statsController, ViewStatsViewModel statsModel,
            Session session) {
        setLayout(new BorderLayout());
        setBackground(UiStyle.PAGE);

        final JPanel form = L2FormStyles.page("My Stats",
                "Review your attendance rate and past events.");
        final JLabel presentValue = UiStyle.label("—", Font.BOLD, 26, UiStyle.SUCCESS);
        final JLabel absentValue = UiStyle.label("—", Font.BOLD, 26, UiStyle.DANGER);
        final JLabel excusedValue = UiStyle.label("—", Font.BOLD, 26, UiStyle.AMBER);
        final JLabel rateValue = UiStyle.label("—", Font.BOLD, 26, UiStyle.ACCENT);
        final JPanel summary = UiStyle.clear(new GridLayout(1, 4, UiStyle.px(10), 0));
        summary.add(statCard("Present", presentValue));
        summary.add(statCard("Absent", absentValue));
        summary.add(statCard("Excused", excusedValue));
        summary.add(statCard("Attendance rate", rateValue));
        L2FormStyles.field(form, "Attendance summary", summary);

        final DefaultTableModel model = new DefaultTableModel(
                new String[] {"Event ID", "Date", "Type", "Attendance", "Performance notes"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return switch (column) {
                    case 1 -> LocalDateTime.class;
                    case 3 -> AttendanceRecord.Status.class;
                    default -> String.class;
                };
            }
        };
        final JTable table = new JTable(model);
        L2FormStyles.table(table);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        configureColumns(table);

        final JScrollPane history = new JScrollPane(table);
        history.setPreferredSize(new Dimension(UiStyle.px(660), UiStyle.px(280)));
        L2FormStyles.scrollPane(history);
        L2FormStyles.field(form, "Attendance history", history);

        final JButton refresh = UiStyle.secondaryButton("Refresh history and stats");
        refresh.setAlignmentX(LEFT_ALIGNMENT);
        form.add(refresh);
        form.add(UiStyle.gap(12));
        final JLabel error = UiStyle.label(" ", Font.PLAIN, 13, UiStyle.DANGER);
        form.add(error);
        add(L2FormStyles.leftAligned(form), BorderLayout.CENTER);

        final Runnable resetSummary = () -> {
            presentValue.setText("—");
            absentValue.setText("—");
            excusedValue.setText("—");
            rateValue.setText("—");
        };
        final Runnable load = () -> {
            if (session.getCurrentRole() == Role.PLAYER) {
                historyController.execute();
                statsController.execute();
            }
        };
        refresh.addActionListener(e -> load.run());
        historyModel.addPropertyChangeListener(e -> {
            model.setRowCount(0);
            for (AttendanceHistoryRow row : historyModel.getRows()) {
                model.addRow(new Object[] {row.getEventId(), row.getDate(), row.getType(),
                    row.getStatus(), row.getNotes() == null ? "" : row.getNotes()});
            }
            error.setText(historyModel.getError());
        });
        statsModel.addPropertyChangeListener(e -> {
            if (!statsModel.getError().isEmpty()) {
                error.setText(statsModel.getError());
                resetSummary.run();
                return;
            }
            final ViewStatsOutputData data = statsModel.getData();
            presentValue.setText(String.valueOf(data.getPresent()));
            absentValue.setText(String.valueOf(data.getAbsent()));
            excusedValue.setText(String.valueOf(data.getExcused()));
            rateValue.setText(String.format("%.1f%%", data.getAttendanceRate() * 100));
        });
        session.addPropertyChangeListener(e -> {
            model.setRowCount(0);
            resetSummary.run();
            error.setText(" ");
            if (isShowing()) {
                load.run();
            }
        });
        // Refresh when CardLayout brings this page to the foreground.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                load.run();
            }
        });
    }

    private static JPanel statCard(String title, JLabel value) {
        final JPanel card = new UiStyle.Card(null, 10);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(UiStyle.pad(14, 12, 14, 12));
        card.add(UiStyle.label(title, Font.BOLD, 12, UiStyle.MUTED));
        card.add(UiStyle.gap(8));
        card.add(value);
        return card;
    }

    private static void configureColumns(JTable table) {
        final int[] widths = {100, 140, 90, 100, 230};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(UiStyle.px(widths[i]));
        }
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                final String id = value == null ? "" : value.toString();
                setText(id.length() > 8 ? id.substring(0, 8) + "…" : id);
                setToolTipText(id);
            }
        });
        table.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            private final DateTimeFormatter format = DateTimeFormatter.ofPattern("MMM d, HH:mm");

            @Override
            protected void setValue(Object value) {
                if (value instanceof LocalDateTime date) {
                    setText(date.format(format));
                    setToolTipText(date.toString());
                }
                else {
                    super.setValue(value);
                    setToolTipText(null);
                }
            }
        });
        table.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value,
                    boolean selected, boolean focused, int row, int column) {
                super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                setFont(UiStyle.font(Font.BOLD, 12));
                if (!selected) {
                    switch (String.valueOf(value)) {
                        case "PRESENT" -> setForeground(UiStyle.SUCCESS);
                        case "ABSENT" -> setForeground(UiStyle.DANGER);
                        case "EXCUSED" -> setForeground(UiStyle.AMBER);
                        default -> setForeground(UiStyle.INK);
                    }
                }
                setBorder(UiStyle.pad(0, 8, 0, 8));
                return this;
            }
        });
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                super.setValue(value);
                setToolTipText(value == null ? null : value.toString());
            }
        });
    }
}
