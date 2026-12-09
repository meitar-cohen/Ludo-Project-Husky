package View;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Reusable, compact scrollbar styling for light Ludo surfaces. */
final class ModernScrollBarUI extends BasicScrollBarUI {
    private static final Color TRACK = new Color(235, 239, 249);
    private static final Color THUMB = new Color(158, 172, 208);
    private static final Color ACTIVE = new Color(75, 110, 248);

    static void apply(JScrollPane pane) {
        style(pane.getVerticalScrollBar());
        style(pane.getHorizontalScrollBar());
    }

    private static void style(JScrollBar bar) {
        bar.setUI(new ModernScrollBarUI());
        bar.setBorder(BorderFactory.createEmptyBorder());
        bar.setOpaque(false);
        bar.setPreferredSize(bar.getOrientation() == JScrollBar.VERTICAL
                ? new Dimension(12, 48) : new Dimension(48, 12));
    }

    @Override protected JButton createDecreaseButton(int orientation) {
        return hiddenButton();
    }

    @Override protected JButton createIncreaseButton(int orientation) {
        return hiddenButton();
    }

    private static JButton hiddenButton() {
        JButton button = new JButton();
        Dimension zero = new Dimension(0, 0);
        button.setPreferredSize(zero);
        button.setMinimumSize(zero);
        button.setMaximumSize(zero);
        button.setFocusable(false);
        return button;
    }

    @Override protected Dimension getMinimumThumbSize() {
        return scrollbar.getOrientation() == JScrollBar.VERTICAL
                ? new Dimension(12, 32) : new Dimension(32, 12);
    }

    @Override protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        paintPill(graphics, bounds, TRACK);
    }

    @Override protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) return;
        paintPill(graphics, bounds, isDragging || isThumbRollover() ? ACTIVE : THUMB);
    }

    private void paintPill(Graphics graphics, Rectangle bounds, Color color) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color);
            boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
            int x = bounds.x + (vertical ? 3 : 1);
            int y = bounds.y + (vertical ? 1 : 3);
            int width = bounds.width - (vertical ? 6 : 2);
            int height = bounds.height - (vertical ? 2 : 6);
            if (width > 0 && height > 0) {
                int arc = Math.min(width, height);
                g.fillRoundRect(x, y, width, height, arc, arc);
            }
        } finally {
            g.dispose();
        }
    }
}
