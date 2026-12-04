package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/** Uses the shared page, card and field styles for the communication feeds. */
final class CommunicationPageStyle {
    private CommunicationPageStyle() {
    }

    static JPanel header(String title, JButton refresh, JPanel filter, JLabel feedback) {
        refresh.setIcon(new LineIcon(LineIcon.Kind.REFRESH, UiStyle.px(16), UiStyle.INK));
        refresh.setIconTextGap(UiStyle.px(8));
        final JPanel heading = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        heading.add(UiStyle.label(title, Font.BOLD, 24, UiStyle.INK), BorderLayout.CENTER);
        heading.add(refresh, BorderLayout.EAST);
        final JPanel header = UiStyle.clear(new BorderLayout(0, UiStyle.px(12)));
        header.add(heading, BorderLayout.NORTH);
        header.add(filter, BorderLayout.CENTER);
        header.add(feedback, BorderLayout.SOUTH);
        return header;
    }

    static JPanel feed(JTextArea text, String name, String accessibleName) {
        text.setName(name);
        text.getAccessibleContext().setAccessibleName(accessibleName);
        text.setEditable(false);
        final JPanel card = card();
        card.setPreferredSize(new Dimension(UiStyle.px(320), UiStyle.px(140)));
        card.add(textScroll(text), BorderLayout.CENTER);
        return card;
    }

    static JPanel card() {
        final JPanel card = new UiStyle.Card(new BorderLayout(0, UiStyle.px(12)), 12);
        card.setBorder(UiStyle.pad(16, 20, 16, 20));
        return card;
    }

    static JScrollPane textScroll(JTextArea text) {
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(UiStyle.font(Font.PLAIN, 14));
        text.setForeground(UiStyle.INK);
        text.setBackground(Color.WHITE);
        final JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(UiStyle.px(16));
        if (text.isEditable()) {
            text.setBorder(UiStyle.pad(8, 10, 8, 10));
            scroll.setBorder(new UiStyle.RoundedBorder(UiStyle.FIELD_BORDER, UiStyle.px(8)));
        }
        return scroll;
    }

    static JLabel feedback() {
        final JLabel label = UiStyle.label("", Font.PLAIN, 13, UiStyle.DANGER);
        label.putClientProperty("html.disable", true);
        label.setVisible(false);
        return label;
    }

    static void showFeedback(JLabel label, String message, Color color) {
        label.setText(message);
        label.setForeground(color);
        label.setVisible(message != null && !message.isBlank());
    }
}
