package view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

/**
 * Small stroke icons for the account pages, drawn on a 24-unit grid so they stay
 * sharp at any size and need no image files.
 */
final class LineIcon implements Icon {

    /** Which picture to draw. */
    enum Kind {
        /** A calendar page. */
        CALENDAR,
        /** A tick. */
        CHECK,
        /** A speech bubble. */
        MESSAGE,
        /** A head and shoulders. */
        PERSON,
        /** A padlock. */
        LOCK,
        /** A plus sign. */
        PLUS,
        /** A circular arrow. */
        REFRESH
    }

    private final Kind kind;
    private final int size;
    private final Color colour;

    LineIcon(Kind kind, int size, Color colour) {
        this.kind = kind;
        this.size = size;
        this.colour = colour;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        final Graphics2D g2 = UiStyle.smooth(g);
        g2.translate(x, y);
        g2.scale(size / 24.0, size / 24.0);
        g2.setColor(colour);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        final Path2D path = new Path2D.Double();
        switch (kind) {
            case CALENDAR:
                g2.draw(new RoundRectangle2D.Double(3, 5, 18, 16, 4, 4));
                path.moveTo(3, 10);
                path.lineTo(21, 10);
                path.moveTo(8, 3);
                path.lineTo(8, 7);
                path.moveTo(16, 3);
                path.lineTo(16, 7);
                break;
            case CHECK:
                path.moveTo(20, 6);
                path.lineTo(9, 17);
                path.lineTo(4, 12);
                break;
            case MESSAGE:
                path.moveTo(4, 5);
                path.lineTo(20, 5);
                path.lineTo(20, 16);
                path.lineTo(8, 16);
                path.lineTo(4, 20);
                path.closePath();
                break;
            case PERSON:
                g2.draw(new Ellipse2D.Double(8, 4, 8, 8));
                path.moveTo(4, 21);
                path.curveTo(5.5, 17, 8.5, 15, 12, 15);
                path.curveTo(15.5, 15, 18.5, 17, 20, 21);
                break;
            case LOCK:
                g2.draw(new RoundRectangle2D.Double(5, 11, 14, 10, 4, 4));
                path.moveTo(8, 11);
                path.lineTo(8, 8);
                path.curveTo(8, 2.7, 16, 2.7, 16, 8);
                path.lineTo(16, 11);
                break;
            case PLUS:
                path.moveTo(12, 5);
                path.lineTo(12, 19);
                path.moveTo(5, 12);
                path.lineTo(19, 12);
                break;
            case REFRESH:
            default:
                path.moveTo(20, 11);
                path.curveTo(19.5, 6.5, 15.9, 3.5, 12, 3.5);
                path.curveTo(7.3, 3.5, 3.5, 7.3, 3.5, 12);
                path.curveTo(3.5, 16.7, 7.3, 20.5, 12, 20.5);
                path.curveTo(14.4, 20.5, 16.4, 19.5, 17.7, 17.7);
                path.moveTo(20, 5);
                path.lineTo(20, 11);
                path.lineTo(14, 11);
                break;
        }
        g2.draw(path);
        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
