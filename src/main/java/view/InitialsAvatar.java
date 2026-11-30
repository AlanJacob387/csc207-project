package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Locale;

import javax.swing.JComponent;

/** A round badge with an account's initials, tinted while the account is active. */
final class InitialsAvatar extends JComponent {

    private static final long serialVersionUID = 1L;

    private String letters;
    private boolean active;

    /**
     * Creates the badge.
     *
     * @param designSize its diameter on the design
     * @param fontSize   the design size of the letters
     */
    InitialsAvatar(int designSize, int fontSize) {
        UiStyle.size(this, designSize, designSize);
        setFont(UiStyle.font(Font.BOLD, fontSize));
        show("", "", true);
    }

    /**
     * Shows another account.
     *
     * @param displayName the account's display name
     * @param username    the account's username, for when the display name is blank
     * @param isActive    whether the account is active
     */
    void show(String displayName, String username, boolean isActive) {
        this.letters = initials(displayName, username);
        this.active = isActive;
        repaint();
    }

    /**
     * Up to two initials from the display name, else the username's first letter.
     *
     * @param displayName the display name, possibly blank
     * @param username    the username, possibly blank
     * @return the initials in capitals
     */
    static String initials(String displayName, String username) {
        final StringBuilder found = new StringBuilder();
        for (String word : (displayName == null ? "" : displayName).trim().split("\\s+")) {
            if (!word.isEmpty() && found.length() < 2) {
                found.append(word.charAt(0));
            }
        }
        if (found.length() == 0 && username != null && !username.isEmpty()) {
            found.append(username.charAt(0));
        }
        return found.toString().toUpperCase(Locale.ROOT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        final Graphics2D g2 = UiStyle.smooth(g);
        final int size = Math.min(getWidth(), getHeight());
        g2.setColor(active ? UiStyle.ACCENT_TINT : new Color(0xF0F1F3));
        g2.fillOval(0, 0, size, size);
        g2.setColor(active ? UiStyle.ACCENT_DARK : UiStyle.MUTED);
        g2.setFont(getFont());
        final FontMetrics metrics = g2.getFontMetrics();
        g2.drawString(letters, (size - metrics.stringWidth(letters)) / 2,
                (size - metrics.getHeight()) / 2 + metrics.getAscent());
        g2.dispose();
    }
}
