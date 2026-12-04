package view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.HierarchyEvent;
import java.util.Arrays;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicComboBoxUI;

/**
 * The look shared by the account pages: one palette, one type family, one size
 * scale, and the few rounded controls Swing does not draw on its own.
 *
 * Every size here is written in design pixels - what the page measures on a
 * 1440 by 900 screen - and multiplied by {@link #SCALE}, so a large monitor gets
 * proportionally larger type and controls instead of a small form lost in space.
 */
final class UiStyle {

    /** Body text. */
    static final Color INK = new Color(0x1B2430);
    /** Secondary text; 5.9:1 on white. */
    static final Color MUTED = new Color(0x5B6573);
    /** Card and table outlines. */
    static final Color BORDER = new Color(0xE3E6EB);
    /** Text field and secondary button outlines. */
    static final Color FIELD_BORDER = new Color(0xCDD2DA);
    /** The rule between table rows. */
    static final Color ROW_RULE = new Color(0xEEF0F3);
    /** The page behind white cards. */
    static final Color PAGE = new Color(0xF3F5F8);
    /** A table's header band. */
    static final Color HEADER_BAND = new Color(0xF8F9FB);
    /** Buttons, links and focus. */
    static final Color ACCENT = new Color(0x2557D6);
    /** Accent text on a tinted background. */
    static final Color ACCENT_DARK = new Color(0x1A43A8);
    /** The sign-in side panel and selected states. */
    static final Color ACCENT_TINT = new Color(0xEEF3FC);
    /** The basketball in the brand mark. */
    static final Color BRAND_ORANGE = new Color(0xE8772E);
    /** Refusals and the deactivate action. */
    static final Color DANGER = new Color(0xB42318);
    /** Outline of the deactivate action. */
    static final Color DANGER_BORDER = new Color(0xF1B4AC);
    /** Successes and active accounts. */
    static final Color SUCCESS = new Color(0x1F7A45);
    /** The local-file store dot. */
    static final Color AMBER = new Color(0xB45309);

    /**
     * How much larger than the design every size is drawn: 1 on a screen up to
     * 1440 by 900, growing with the screen to at most 1.8. The system property
     * team.uiScale overrides it, for a screenshot or a check; teamsports.uiScale,
     * its name before the app was renamed TEAM, is still read.
     */
    static final float SCALE = pickScale();

    /** Client property holding a rounded button's height, when it is not the default. */
    private static final String HEIGHT_KEY = "team.buttonHeight";

    private static final List<String> PREFERRED_FAMILIES =
            Arrays.asList("Inter", "Segoe UI", "Helvetica Neue", "Arial");
    private static final String FAMILY = pickFamily();

    private UiStyle() {
    }

    private static float pickScale() {
        final String forced = System.getProperty("team.uiScale",
                System.getProperty("teamsports.uiScale"));
        if (forced != null) {
            try {
                return clampScale(Float.parseFloat(forced));
            }
            catch (NumberFormatException ex) {
                // An unreadable override falls back to the screen.
            }
        }
        try {
            if (GraphicsEnvironment.isHeadless()) {
                return 1f;
            }
            final Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
            final float fit = Math.min(screen.width / 1440f, screen.height / 900f);
            // Steps of 0.05 keep every size a whole, repeatable number of pixels.
            return clampScale(Math.round(fit * 20) / 20f);
        }
        catch (RuntimeException | Error ex) {
            return 1f;
        }
    }

    private static float clampScale(float scale) {
        return Math.max(1f, Math.min(1.8f, scale));
    }

    /** The first installed family from the preferred list, else the logical sans serif. */
    private static String pickFamily() {
        try {
            final List<String> installed = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String family : PREFERRED_FAMILIES) {
                if (installed.contains(family)) {
                    return family;
                }
            }
        }
        catch (RuntimeException | Error ex) {
            // A headless or font-less environment still gets a usable font.
        }
        return Font.SANS_SERIF;
    }

    /**
     * A design size in screen pixels.
     *
     * @param designPixels the size on the 1440 by 900 design
     * @return the size to draw at
     */
    static int px(int designPixels) {
        return Math.round(designPixels * SCALE);
    }

    /**
     * The page font.
     *
     * @param style Font.PLAIN or Font.BOLD
     * @param size  the design point size
     * @return the font, scaled
     */
    static Font font(int style, int size) {
        return new Font(FAMILY, style, px(size));
    }

    /**
     * Vertical space between stacked pieces.
     *
     * @param designPixels the gap on the design
     * @return the spacer
     */
    static Component gap(int designPixels) {
        return Box.createVerticalStrut(px(designPixels));
    }

    /**
     * Horizontal space between pieces in a row.
     *
     * @param designPixels the gap on the design
     * @return the spacer
     */
    static Component hgap(int designPixels) {
        return Box.createHorizontalStrut(px(designPixels));
    }

    /**
     * Empty padding around a panel's content.
     *
     * @param top    the design top padding
     * @param left   the design left padding
     * @param bottom the design bottom padding
     * @param right  the design right padding
     * @return the border
     */
    static Border pad(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(px(top), px(left), px(bottom), px(right));
    }

    /**
     * A label in the page font.
     *
     * In a vertical stack it may take the whole width of its column. Text drawn on
     * a scaled display can come out a few pixels wider than Swing measured it, and
     * a label held to its measured width then ends in "...".
     *
     * @param text   the text
     * @param style  Font.PLAIN or Font.BOLD
     * @param size   the design point size
     * @param colour the text colour
     * @return the label, left aligned in a vertical box
     */
    static JLabel label(String text, int style, int size, Color colour) {
        final JLabel label = new JLabel(text) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        label.setFont(font(style, size));
        label.setForeground(colour);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setBorder(pad(0, 0, 0, 4));
        return label;
    }

    /**
     * A transparent panel, for grouping inside a card or a side panel.
     *
     * In a vertical stack it may grow sideways but never taller than its content,
     * and that height is read when the stack is laid out rather than fixed when
     * the page is built, so a row is never cut short on a scaled screen.
     *
     * @param layout the layout to use
     * @return the panel
     */
    static JPanel clear(LayoutManager layout) {
        final JPanel panel = new JPanel(layout) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getMaximumSize() {
                return isMaximumSizeSet() ? super.getMaximumSize()
                        : new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    /**
     * A transparent vertical stack.
     *
     * @return the panel
     */
    static JPanel stack() {
        final JPanel panel = clear(null);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    /**
     * A field with its label above it, the way every form on these pages is laid out.
     *
     * @param labelText the label
     * @param field     the input, already styled
     * @return the label and field, stacked
     */
    static JPanel fieldBlock(String labelText, JComponent field) {
        final JPanel block = stack();
        final JLabel label = label(labelText, Font.BOLD, 13, INK);
        label.setLabelFor(field);
        block.add(label);
        block.add(gap(6));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        block.add(field);
        return block;
    }

    /**
     * Gives a text or password field the rounded outline and the standard height.
     *
     * @param field the field to style
     * @param <T>   the field type
     * @return the same field
     */
    static <T extends JTextField> T field(T field) {
        field.setFont(font(Font.PLAIN, 14));
        field.setForeground(INK);
        field.setBorder(BorderFactory.createCompoundBorder(
                new RoundedBorder(FIELD_BORDER, px(8)), pad(0, 10, 0, 10)));
        field.setPreferredSize(new Dimension(px(120), px(40)));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, px(40)));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        return field;
    }

    /**
     * A filled accent button, for the one main action on a page or a form.
     *
     * @param text the button text
     * @return the button
     */
    static JButton primaryButton(String text) {
        return new RoundButton(text, ACCENT, ACCENT, Color.WHITE);
    }

    /**
     * An outlined button on white.
     *
     * @param text the button text
     * @return the button
     */
    static JButton secondaryButton(String text) {
        return new RoundButton(text, Color.WHITE, FIELD_BORDER, INK);
    }

    /**
     * An outlined button in a chosen colour, such as Deactivate.
     *
     * @param text    the button text
     * @param outline the outline colour
     * @param ink     the text colour
     * @return the button
     */
    static JButton outlinedButton(String text, Color outline, Color ink) {
        return new RoundButton(text, Color.WHITE, outline, ink);
    }

    /**
     * Makes a rounded button shorter or taller than the default, such as the
     * buttons inside a table row.
     *
     * @param button a button from this class
     * @param height its design height
     * @return the same button
     */
    static JButton height(JButton button, int height) {
        button.putClientProperty(HEIGHT_KEY, px(height));
        return button;
    }

    /**
     * Gives a drop-down the rounded outline and a flat chevron instead of the
     * look and feel's boxed arrow.
     *
     * @param box    the drop-down
     * @param width  its design width
     * @param height its design height
     */
    static void dropDown(JComboBox<?> box, int width, int height) {
        final int arrowHeight = px(height);
        box.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                final JButton arrow = new JButton() {
                    private static final long serialVersionUID = 1L;

                    @Override
                    protected void paintComponent(Graphics g) {
                        final Graphics2D g2 = smooth(g);
                        g2.setColor(MUTED);
                        g2.setStroke(new BasicStroke(1.8f * SCALE, BasicStroke.CAP_ROUND,
                                BasicStroke.JOIN_ROUND));
                        final int cx = getWidth() / 2;
                        final int cy = getHeight() / 2;
                        final int w = px(4);
                        final int h = px(2);
                        g2.drawPolyline(new int[] {cx - w, cx, cx + w},
                                new int[] {cy - h, cy + h, cy - h}, 3);
                        g2.dispose();
                    }
                };
                arrow.setBorder(BorderFactory.createEmptyBorder());
                arrow.setContentAreaFilled(false);
                arrow.setFocusPainted(false);
                arrow.setOpaque(false);
                arrow.setPreferredSize(new Dimension(px(24), arrowHeight));
                return arrow;
            }
        });
        box.setBorder(BorderFactory.createCompoundBorder(
                new RoundedBorder(FIELD_BORDER, px(8)), pad(0, 6, 0, 2)));
        box.setBackground(Color.WHITE);
        box.setForeground(INK);
        final Dimension size = new Dimension(px(width), px(height));
        box.setPreferredSize(size);
        box.setMaximumSize(size);
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    /**
     * A button drawn as a link: accent text, no box.
     *
     * @param text the link text
     * @return the button
     */
    static JButton linkButton(String text) {
        final JButton link = new JButton(text);
        link.setFont(font(Font.BOLD, 14));
        link.setForeground(ACCENT);
        link.setBorder(pad(0, 0, 0, 4));
        link.setContentAreaFilled(false);
        link.setFocusPainted(false);
        link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return link;
    }

    /**
     * One choice in a row of mutually exclusive choices, such as the sign-up role.
     *
     * @param text the choice text
     * @return the toggle; put it in a ButtonGroup with its siblings
     */
    static JToggleButton choice(String text) {
        return new RoundToggle(text);
    }

    /**
     * Sets a component's size, in design pixels, for a layout that honours it.
     *
     * @param component the component
     * @param width     its design width
     * @param height    its design height
     */
    static void size(JComponent component, int width, int height) {
        final Dimension size = new Dimension(px(width), px(height));
        component.setPreferredSize(size);
        component.setMaximumSize(size);
        component.setMinimumSize(size);
    }

    /**
     * Lays a page out again, from every nested panel up, whenever it is shown or
     * moves to a screen with another scaling. Text measured before the window
     * existed, or on the other screen, would otherwise keep its old size.
     *
     * @param page the page's root panel
     */
    static void relayoutWhenShown(JComponent page) {
        page.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && page.isShowing()) {
                invalidateTree(page);
                page.revalidate();
                page.repaint();
            }
        });
        page.addPropertyChangeListener("graphicsConfiguration", e -> {
            invalidateTree(page);
            page.revalidate();
        });
    }

    private static void invalidateTree(Container container) {
        container.invalidate();
        for (Component child : container.getComponents()) {
            if (child instanceof Container) {
                invalidateTree((Container) child);
            }
            else {
                child.invalidate();
            }
        }
    }

    /** Turns on anti-aliasing for the shapes and text a component paints. */
    static Graphics2D smooth(Graphics g) {
        final Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    /** A one-pixel rounded outline, two pixels and accent-coloured on a focused field. */
    static final class RoundedBorder extends AbstractBorder {

        private static final long serialVersionUID = 1L;

        private final Color colour;
        private final int radius;

        RoundedBorder(Color colour, int radius) {
            this.colour = colour;
            this.radius = radius;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            final Graphics2D g2 = smooth(g);
            final boolean focused = c.hasFocus() && c instanceof JTextField;
            g2.setColor(focused ? ACCENT : colour);
            g2.setStroke(new BasicStroke(focused ? 2f * SCALE : Math.max(1f, SCALE * 0.9f)));
            g2.drawRoundRect(x + 1, y + 1, width - 3, height - 3, radius * 2, radius * 2);
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            final int inset = px(2);
            return new Insets(inset, inset, inset, inset);
        }
    }

    /** A transparent vertical stack that always asks for the same width. */
    static final class Column extends JPanel {

        private static final long serialVersionUID = 1L;

        private final int width;

        /**
         * Creates the column.
         *
         * @param designWidth its width on the design
         */
        Column(int designWidth) {
            this.width = px(designWidth);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
            setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(width, super.getPreferredSize().height);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(width, Integer.MAX_VALUE);
        }
    }

    /** A white card that keeps one design width in a row, whatever its height. */
    static final class FixedWidthCard extends Card {

        private static final long serialVersionUID = 1L;

        private final int width;

        /**
         * Creates the card.
         *
         * @param layout       its layout
         * @param designRadius its corner radius on the design
         * @param designWidth  its width on the design
         */
        FixedWidthCard(LayoutManager layout, int designRadius, int designWidth) {
            super(layout, designRadius);
            this.width = px(designWidth);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(width, super.getPreferredSize().height);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(width, 0);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(width, Integer.MAX_VALUE);
        }
    }

    /** A white card with a rounded outline. */
    static class Card extends JPanel {

        private static final long serialVersionUID = 1L;

        private final int radius;

        /**
         * Creates the card.
         *
         * @param layout       its layout
         * @param designRadius its corner radius on the design
         */
        Card(LayoutManager layout, int designRadius) {
            super(layout);
            this.radius = px(designRadius);
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2 = smooth(g);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** A button that paints its own rounded fill and outline. */
    private static final class RoundButton extends JButton {

        private static final long serialVersionUID = 1L;

        private final Color fill;
        private final Color outline;

        RoundButton(String text, Color fill, Color outline, Color ink) {
            super(text);
            this.fill = fill;
            this.outline = outline;
            setForeground(ink);
            setFont(font(Font.BOLD, 14));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(pad(0, 16, 0, 16));
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        public Dimension getPreferredSize() {
            final Dimension size = super.getPreferredSize();
            final Object height = getClientProperty(HEIGHT_KEY);
            return new Dimension(size.width, height instanceof Integer ? (Integer) height : px(40));
        }

        @Override
        public Dimension getMaximumSize() {
            // A box layout sizes a button up to its maximum, which must match the
            // painted shape or the button is squashed to its text height.
            return new Dimension(super.getMaximumSize().width, getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2 = smooth(g);
            Color background = fill;
            if (getModel().isPressed()) {
                background = background.darker();
            }
            else if (getModel().isRollover()) {
                background = Color.WHITE.equals(fill) ? HEADER_BAND : ACCENT_DARK;
            }
            final int arc = px(16);
            g2.setColor(background);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.setColor(outline);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            if (hasFocus()) {
                g2.setColor(ACCENT);
                g2.setStroke(new BasicStroke(2f * SCALE));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc - 2, arc - 2);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** A toggle drawn as a rounded choice: accent outline and tint when selected. */
    private static final class RoundToggle extends JToggleButton {

        private static final long serialVersionUID = 1L;

        RoundToggle(String text) {
            super(text);
            setFont(font(Font.PLAIN, 14));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addItemListener(e -> restyle(this));
            restyle(this);
        }

        private static void restyle(AbstractButton button) {
            button.setForeground(button.isSelected() ? ACCENT_DARK : INK);
            button.setFont(font(button.isSelected() ? Font.BOLD : Font.PLAIN, 14));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(super.getPreferredSize().width, px(40));
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2 = smooth(g);
            final int arc = px(16);
            g2.setColor(isSelected() ? ACCENT_TINT : Color.WHITE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.setColor(isSelected() ? ACCENT : FIELD_BORDER);
            g2.setStroke(new BasicStroke(isSelected() ? 2f * SCALE : 1f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc - 2, arc - 2);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
