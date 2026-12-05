package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** L2 page layouts using the application's shared visual style. */
final class L2FormStyles {
    static final int FORM_WIDTH = UiStyle.px(720);

    private L2FormStyles() { }

    static JPanel page(String title, String subtitle) {
        final JPanel panel = new UiStyle.Card(null, 12);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(UiStyle.pad(24, 24, 24, 24));
        panel.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        panel.putClientProperty("pageTitle", title);
        panel.putClientProperty("pageSubtitle", subtitle);
        return panel;
    }

    static void field(JPanel page, String label, JComponent control) {
        if (control instanceof JComboBox<?> combo) {
            dropDown(combo, 650, 40);
        }
        else if (control instanceof JTextField textField) {
            UiStyle.field(textField);
        }
        control.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        control.setMaximumSize(new Dimension(FORM_WIDTH, control.getPreferredSize().height));
        final JPanel block = UiStyle.fieldBlock(label, control);
        block.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        page.add(block);
        page.add(UiStyle.gap(16));
    }

    /** Use the shared outline and arrow, plus consistent closed and popup text. */
    static void dropDown(JComboBox<?> combo, int width, int height) {
        UiStyle.dropDown(combo, width, height);
        comboLabels(combo, value -> value == null ? "" : value.toString());
    }

    static void comboLabels(JComboBox<?> combo, Function<Object, String> formatter) {
        combo.setFont(UiStyle.font(Font.PLAIN, 14));
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                putClientProperty("html.disable", Boolean.TRUE);
                setText(formatter.apply(value));
                setFont(UiStyle.font(Font.PLAIN, 14));
                setBorder(UiStyle.pad(5, 8, 5, 8));
                setOpaque(true);
                // index -1 is the closed field, not a highlighted list row.
                setBackground(index >= 0 && selected ? UiStyle.ACCENT_TINT : Color.WHITE);
                setForeground(!combo.isEnabled() ? UiStyle.MUTED
                        : index >= 0 && selected ? UiStyle.ACCENT_DARK : UiStyle.INK);
                setHorizontalAlignment(SwingConstants.LEFT);
                return this;
            }
        });
    }

    static void textArea(JTextArea area) {
        area.setFont(UiStyle.font(Font.PLAIN, 14));
        area.setForeground(UiStyle.INK);
        area.setBackground(Color.WHITE);
        area.setCaretColor(UiStyle.INK);
        area.setBorder(UiStyle.pad(8, 10, 8, 10));
    }

    static void scrollPane(JScrollPane pane) {
        pane.setOpaque(false);
        pane.setBorder(BorderFactory.createCompoundBorder(
                new UiStyle.RoundedBorder(UiStyle.FIELD_BORDER, UiStyle.px(8)),
                UiStyle.pad(4, 4, 4, 4)));
        pane.getViewport().setBackground(Color.WHITE);
        pane.getVerticalScrollBar().setUnitIncrement(UiStyle.px(18));
    }

    static void table(JTable table) {
        table.setFont(UiStyle.font(Font.PLAIN, 13));
        table.setForeground(UiStyle.INK);
        table.setBackground(Color.WHITE);
        table.setRowHeight(UiStyle.px(38));
        table.setGridColor(UiStyle.ROW_RULE);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(UiStyle.ACCENT_TINT);
        table.setSelectionForeground(UiStyle.INK);
        table.getTableHeader().setFont(UiStyle.font(Font.BOLD, 12));
        table.getTableHeader().setBackground(UiStyle.HEADER_BAND);
        table.getTableHeader().setForeground(UiStyle.INK);
        table.getTableHeader().setReorderingAllowed(false);

        final TableCellRenderer originalRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((source, value, selected, focused, row, column) -> {
            final Component component = originalRenderer.getTableCellRendererComponent(
                    source, value, selected, focused, row, column);
            if (component instanceof JLabel label) {
                label.setOpaque(true);
                label.setBackground(UiStyle.HEADER_BAND);
                label.setForeground(UiStyle.INK);
                label.setFont(UiStyle.font(Font.BOLD, 12));
                label.setHorizontalAlignment(SwingConstants.LEFT);
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.BORDER),
                        UiStyle.pad(8, 10, 8, 10)));
            }
            return component;
        });
        table.getTableHeader().setPreferredSize(new Dimension(
                table.getTableHeader().getPreferredSize().width, UiStyle.px(38)));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setDefaultRenderer(Object.class, new DataCellRenderer());
        table.setDefaultRenderer(String.class, new DataCellRenderer());
    }

    /** Uniform table-cell padding and selection colors; specialised cells extend this. */
    static class DataCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            putClientProperty("html.disable", Boolean.TRUE);
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            setFont(UiStyle.font(Font.PLAIN, 13));
            setBorder(UiStyle.pad(0, 10, 0, 10));
            setHorizontalAlignment(SwingConstants.LEFT);
            setForeground(selected ? table.getSelectionForeground() : UiStyle.INK);
            setBackground(selected ? table.getSelectionBackground() : Color.WHITE);
            setToolTipText(null);
            return this;
        }
    }

    static JPanel leftAligned(JPanel form) {
        final JPanel content = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                final Dimension preferred = super.getPreferredSize();
                return new Dimension(FORM_WIDTH, preferred.height);
            }
        };
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.add(UiStyle.label((String) form.getClientProperty("pageTitle"),
                Font.BOLD, 24, UiStyle.INK));
        content.add(UiStyle.gap(4));
        content.add(UiStyle.label((String) form.getClientProperty("pageSubtitle"),
                Font.PLAIN, 14, UiStyle.MUTED));
        content.add(UiStyle.gap(20));
        content.add(form);

        final JPanel outer = new JPanel(new GridBagLayout());
        outer.setBackground(UiStyle.PAGE);
        outer.setBorder(UiStyle.pad(28, 32, 28, 32));
        outer.add(content);

        final JScrollPane scroll = new JScrollPane(outer);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(UiStyle.px(18));
        scroll.getViewport().setBackground(UiStyle.PAGE);

        final JPanel page = new JPanel(new BorderLayout());
        page.setBackground(UiStyle.PAGE);
        page.add(scroll, BorderLayout.CENTER);
        UiStyle.relayoutWhenShown(page);
        return page;
    }
}
