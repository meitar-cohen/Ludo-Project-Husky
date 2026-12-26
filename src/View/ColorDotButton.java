package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import javax.swing.JButton;

/** One of the four colors of the players, as a round button. The chosen color has a white ring. */
final class ColorDotButton extends JButton {
    private static final long serialVersionUID = 1L;

    private final Color color;
    private boolean chosen;

    ColorDotButton(Color color, String name) {
        this.color = color;
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(name);
    }

    void setChosen(boolean chosen) {
        this.chosen = chosen;
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        GameScreen.quality(g);
        int size = chosen ? 34 : getModel().isRollover() ? 32 : 28;
        g.setColor(color);
        g.fill(circle(size));
        g.setColor(new Color(255, 255, 255, chosen ? 255 : isFocusOwner() ? 230 : 120));
        g.setStroke(new BasicStroke(chosen || isFocusOwner() ? 2.2f : 1.1f));
        g.draw(circle(chosen ? 45 : size));
        g.dispose();
    }

    private Ellipse2D circle(int size) {
        return new Ellipse2D.Double((getWidth() - size) / 2.0, (getHeight() - size) / 2.0, size, size);
    }
}
