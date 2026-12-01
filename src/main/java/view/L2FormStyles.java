package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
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
            UiStyle.dropDown(combo, 650, 40);
        }
        else if (control instanceof JTextField textField) {
            UiStyle.field(textField);
        }
        control.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        control.setMaximumSize(new Dimension(
                FORM_WIDTH, control.getPreferredSize().height));
        final JPanel block = UiStyle.fieldBlock(label, control);
        block.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        page.add(block);
        page.add(UiStyle.gap(16));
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
        table.setRowHeight(UiStyle.px(36));
        table.setGridColor(UiStyle.ROW_RULE);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(UiStyle.ACCENT_TINT);
        table.setSelectionForeground(UiStyle.INK);
        table.getTableHeader().setFont(UiStyle.font(Font.BOLD, 12));
        table.getTableHeader().setBackground(UiStyle.HEADER_BAND);
        table.getTableHeader().setForeground(UiStyle.INK);
        table.getTableHeader().setReorderingAllowed(false);

        final TableCellRenderer originalRenderer =
                table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer(
                (source, value, selected, focused, row, column) -> {
                    final Component component = originalRenderer.getTableCellRendererComponent(
                            source, value, selected, focused, row, column);
                    if (component instanceof JLabel label) {
                        label.setOpaque(true);
                        label.setBackground(UiStyle.HEADER_BAND);
                        label.setForeground(UiStyle.INK);
                        label.setFont(UiStyle.font(Font.BOLD, 12));
                        label.setBorder(BorderFactory.createCompoundBorder(
                                BorderFactory.createMatteBorder(0, 0, 1, 0, UiStyle.BORDER),
                                UiStyle.pad(8, 10, 8, 10)));
                    }
                    return component;
                });
        table.getTableHeader().setPreferredSize(new Dimension(
                table.getTableHeader().getPreferredSize().width, UiStyle.px(38)));
        table.setIntercellSpacing(new Dimension(0, 1));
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
