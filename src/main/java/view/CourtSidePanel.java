package view;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * The tinted left half of the sign-in and sign-up pages: the brand, a heading,
 * a few short points, and faint half-court lines along the bottom.
 *
 * It takes a share of the window rather than a fixed width, and the court is
 * drawn to the panel's width, so the page keeps its proportions on any screen.
 */
final class CourtSidePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The panel's share of the window's width. */
    private static final double SHARE = 0.36;

    /** The width the court lines are drawn at on the design. */
    private static final double COURT_DESIGN_WIDTH = 460.0;

    /** How far the court reaches up from the panel's foot, at the design width. */
    private static final double COURT_DESIGN_RISE = 260.0;

    private static final float COURT_OPACITY = 0.14f;

    /** One short point under the heading. */
    static final class Point {
        private final LineIcon.Kind icon;
        private final String text;

        Point(LineIcon.Kind icon, String text) {
            this.icon = icon;
            this.text = text;
        }
    }

    private final Box.Filler courtSpace;

    /**
     * Creates the panel.
     *
     * @param heading the large line in the middle
     * @param points  the short points under it
     */
    CourtSidePanel(String heading, List<Point> points) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(UiStyle.ACCENT_TINT);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, UiStyle.BORDER),
                UiStyle.pad(48, 48, 48, 48)));

        final JLabel brand = UiStyle.label("Team Sports", Font.BOLD, 18, UiStyle.INK);
        brand.setIcon(new BrandMark(UiStyle.px(36)));
        brand.setIconTextGap(UiStyle.px(10));
        add(brand);
        add(Box.createVerticalGlue());

        // HTML wraps the heading; its width follows the scale like everything else.
        add(UiStyle.label("<html><div style='width:" + UiStyle.px(330) + "px'>" + heading
                + "</div></html>", Font.BOLD, 28, UiStyle.INK));
        add(UiStyle.gap(22));
        for (Point point : points) {
            final JLabel line = UiStyle.label(point.text, Font.PLAIN, 14, new Color(0x3D4654));
            line.setIcon(new LineIcon(point.icon, UiStyle.px(18), UiStyle.ACCENT));
            line.setIconTextGap(UiStyle.px(10));
            add(line);
            add(UiStyle.gap(14));
        }
        add(Box.createVerticalGlue());

        // Keeps the heading and points above the court lines, whatever the width.
        courtSpace = new Box.Filler(new Dimension(0, 0), new Dimension(0, 0), new Dimension(0, 0));
        add(courtSpace);
    }

    /** The panel's width: its share of the window, within limits that keep it readable. */
    @Override
    public Dimension getPreferredSize() {
        final int windowWidth = getParent() == null ? 0 : getParent().getWidth();
        final int design = UiStyle.px((int) COURT_DESIGN_WIDTH);
        final int width = windowWidth <= 0 ? design
                : Math.max(UiStyle.px(380), Math.min(UiStyle.px(640), (int) (windowWidth * SHARE)));
        return new Dimension(width, super.getPreferredSize().height);
    }

    @Override
    public void doLayout() {
        // The court grows with the panel, so the space kept for it does too.
        final int rise = (int) (COURT_DESIGN_RISE * courtScale()) - UiStyle.px(48);
        final Dimension space = new Dimension(0, Math.max(0, rise));
        if (!space.equals(courtSpace.getPreferredSize())) {
            courtSpace.changeShape(space, space, space);
        }
        super.doLayout();
    }

    private double courtScale() {
        return Math.max(1, getWidth()) / COURT_DESIGN_WIDTH;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        final Graphics2D g2 = UiStyle.smooth(g);
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, COURT_OPACITY));
        g2.setColor(UiStyle.ACCENT);
        // A half court seen from above, drawn on the design's 460-wide grid and scaled
        // to the panel, its baseline 260 design pixels above the panel's foot.
        final double scale = courtScale();
        g2.translate(0, getHeight() - COURT_DESIGN_RISE * scale);
        g2.scale(scale, scale);
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new Rectangle2D.Double(40, 0, 380, 300));
        g2.draw(new Rectangle2D.Double(170, 0, 120, 150));
        g2.draw(new Ellipse2D.Double(170, 90, 120, 120));
        g2.draw(new Line2D.Double(70, 0, 70, 70));
        g2.draw(new Line2D.Double(390, 0, 390, 70));
        g2.draw(new Arc2D.Double(70, -90, 320, 320, 180, 180, Arc2D.OPEN));
        g2.draw(new Ellipse2D.Double(221, 21, 18, 18));
        g2.draw(new Line2D.Double(205, 18, 255, 18));
        g2.dispose();
    }
}
