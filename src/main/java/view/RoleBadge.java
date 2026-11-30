package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.JLabel;

import entity.Role;

/** An account's role as a coloured pill, one colour per role. */
final class RoleBadge extends JLabel {

    private static final long serialVersionUID = 1L;

    private Color fill = UiStyle.ACCENT_TINT;

    /**
     * Creates the badge.
     *
     * @param role the role to show, or null for none yet
     */
    RoleBadge(Role role) {
        setFont(UiStyle.font(Font.BOLD, 12));
        setBorder(UiStyle.pad(3, 9, 3, 9));
        show(role);
    }

    /**
     * Shows another role.
     *
     * @param role the role, or null to show nothing
     */
    void show(Role role) {
        setText(role == null ? " " : role.name());
        setVisible(role != null);
        if (role == null) {
            return;
        }
        switch (role) {
            case ADMIN:
                fill = new Color(0xEEF0FF);
                setForeground(new Color(0x3730A3));
                break;
            case COACH:
                fill = new Color(0xE6F4F1);
                setForeground(new Color(0x0F5F55));
                break;
            case PARENT:
                fill = new Color(0xFDF3E7);
                setForeground(new Color(0x8A4B0B));
                break;
            case PLAYER:
            default:
                fill = UiStyle.ACCENT_TINT;
                setForeground(UiStyle.ACCENT_DARK);
                break;
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        final Graphics2D g2 = UiStyle.smooth(g);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }
}
