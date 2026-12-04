package view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;

/** Keeps stacked page controls reachable in shorter windows and at larger UI scales. */
final class ScrollablePage extends JPanel implements Scrollable {
    private static final long serialVersionUID = 1L;

    private ScrollablePage(int gap) {
        super(new BorderLayout(0, UiStyle.px(gap)));
        setBackground(UiStyle.PAGE);
        setBorder(UiStyle.pad(28, 32, 28, 32));
    }

    static JPanel addTo(JPanel page, int gap) {
        final JPanel content = new ScrollablePage(gap);
        final JScrollPane scroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        page.setLayout(new BorderLayout());
        page.add(scroll, BorderLayout.CENTER);
        UiStyle.relayoutWhenShown(page);
        return content;
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return UiStyle.px(16);
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(UiStyle.px(16), visible.height - UiStyle.px(16));
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport viewport && viewport.getHeight() >= getPreferredSize().height;
    }
}
