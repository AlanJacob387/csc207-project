package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * The line a page uses to report a refusal or a success, drawn as a tinted box
 * that is hidden while there is nothing to say.
 *
 * The text reads back as a single space when the banner is empty, which is what
 * the pages' message lines have always returned, so their tests keep one meaning.
 */
final class MessageBanner extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color ERROR_FILL = new Color(0xFEF3F2);
    private static final Color ERROR_EDGE = new Color(0xFDD8D3);
    private static final Color ERROR_INK = new Color(0x9B1C1C);
    private static final Color OK_FILL = new Color(0xECFDF3);
    private static final Color OK_EDGE = new Color(0xB7E4C7);
    private static final Color OK_INK = new Color(0x1F5E3A);

    private final JLabel text = new JLabel(" ");
    private Color fill = ERROR_FILL;
    private Color edge = ERROR_EDGE;

    MessageBanner() {
        super(new BorderLayout());
        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setBorder(UiStyle.pad(9, 12, 9, 12));
        text.setFont(UiStyle.font(Font.PLAIN, 13));
        add(text, BorderLayout.CENTER);
        setVisible(false);
    }

    /**
     * Shows a refusal.
     *
     * @param message what went wrong; blank hides the banner
     */
    void showError(String message) {
        show(message, ERROR_FILL, ERROR_EDGE, ERROR_INK);
    }

    /**
     * Shows a success.
     *
     * @param message what happened; blank hides the banner
     */
    void showSuccess(String message) {
        show(message, OK_FILL, OK_EDGE, OK_INK);
    }

    /**
     * Shows a neutral note, such as that a check is running.
     *
     * @param message what is happening; blank hides the banner
     */
    void showInfo(String message) {
        show(message, UiStyle.ACCENT_TINT, new Color(0xC9D7F5), UiStyle.ACCENT_DARK);
    }

    /** Hides the banner. */
    void clear() {
        show(" ", fill, edge, text.getForeground());
    }

    /**
     * Reads back what the banner says.
     *
     * @return the message, or a single space when it is hidden
     */
    String message() {
        return text.getText();
    }

    private void show(String message, Color newFill, Color newEdge, Color ink) {
        final boolean blank = message == null || message.isBlank();
        fill = newFill;
        edge = newEdge;
        text.setForeground(ink);
        text.setText(blank ? " " : message);
        setVisible(!blank);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        final Graphics2D g2 = UiStyle.smooth(g);
        final int arc = UiStyle.px(16);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.setColor(edge);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.dispose();
        super.paintComponent(g);
    }
}
