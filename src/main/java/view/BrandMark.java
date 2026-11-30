package view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

import javax.swing.Icon;

/**
 * The app's mark: an orange basketball with white seams.
 *
 * It is an Icon so any label can carry it next to "Team Sports", which keeps the
 * sign-in pages and the sidebar showing the same mark at whatever size each needs.
 */
public final class BrandMark implements Icon {

    private final int size;

    /**
     * Creates the mark.
     *
     * @param size its width and height in pixels
     */
    public BrandMark(int size) {
        this.size = size;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        final Graphics2D g2 = UiStyle.smooth(g);
        g2.translate(x, y);
        g2.setColor(UiStyle.BRAND_ORANGE);
        g2.fill(new Ellipse2D.Double(0, 0, size, size));

        // The seams are drawn on a 24-unit grid and scaled, like the design's SVG.
        final double unit = size / 36.0;
        g2.translate(size / 2.0 - 12 * unit, size / 2.0 - 12 * unit);
        g2.scale(unit, unit);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(2.5, 2.5, 19, 19));
        final Path2D seams = new Path2D.Double();
        seams.moveTo(12, 2.5);
        seams.lineTo(12, 21.5);
        seams.moveTo(2.5, 12);
        seams.lineTo(21.5, 12);
        seams.moveTo(5.3, 5.3);
        seams.curveTo(8.7, 8.7, 8.7, 15.3, 5.3, 18.7);
        seams.moveTo(18.7, 5.3);
        seams.curveTo(15.3, 8.7, 15.3, 15.3, 18.7, 18.7);
        g2.draw(seams);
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
