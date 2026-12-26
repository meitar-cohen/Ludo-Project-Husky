package View;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JButton;

/** A button of clear glass over the Ludo board: white words, a thin line, and sometimes a picture. */
final class GlassButton extends JButton {
    private static final long serialVersionUID = 1L;
    private static final int PICTURE_MARGIN = 12;

    private final String caption;
    private final transient BufferedImage picture;
    private boolean chosen;

    GlassButton(String text, int size) {
        this(text, null, size, null);
    }

    /** @param caption small words under the text, or {@code null}; @param picture a picture above it, or {@code null} */
    GlassButton(String text, String caption, int size, BufferedImage picture) {
        super(text);
        this.caption = caption;
        this.picture = picture;
        setFont(new Font("Segoe UI", Font.BOLD, size));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    void setChosen(boolean chosen) {
        this.chosen = chosen;
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        GameScreen.quality(g);
        boolean marked = getModel().isRollover() || isFocusOwner();
        float light = getModel().isPressed() ? .34f : chosen ? .20f : marked ? .14f : .03f;
        LudoBoardPanel.paintGlass(g, this, light, chosen ? 1f : marked ? .85f : .50f, chosen ? 2f : 1.1f);
        int top = picture == null ? 0 : paintPicture(g);
        FontMetrics metrics = g.getFontMetrics(getFont());
        int height = metrics.getAscent() + (caption == null ? 0 : 20);
        int base = top + (getHeight() - top - height) / 2 + metrics.getAscent() - 3;
        paintText(g, getText(), getFont(), base, 255);
        if (caption != null) paintText(g, caption, new Font("Segoe UI", Font.BOLD, 11), base + 23, 215);
        g.dispose();
    }

    /** @return the bottom of the picture */
    private int paintPicture(Graphics2D g) {
        int width = getWidth() - 2 * PICTURE_MARGIN, height = getHeight() - (caption == null ? 62 : 96);
        double scale = Math.max(width / (double) picture.getWidth(), height / (double) picture.getHeight());
        int w = (int) (picture.getWidth() * scale), h = (int) (picture.getHeight() * scale);
        Shape all = g.getClip();
        g.clip(new RoundRectangle2D.Double(PICTURE_MARGIN, PICTURE_MARGIN, width, height, 12, 12));
        g.drawImage(picture, (getWidth() - w) / 2, PICTURE_MARGIN + (height - h) / 2, w, h, null);
        g.setClip(all);
        return PICTURE_MARGIN + height;
    }

    private void paintText(Graphics2D g, String text, Font font, int base, int strength) {
        g.setFont(font);
        int x = (getWidth() - g.getFontMetrics().stringWidth(text)) / 2;
        g.setColor(new Color(0, 0, 10, strength * 2 / 5));
        g.drawString(text, x + 1, base + 2);
        g.setColor(new Color(255, 255, 255, strength));
        g.drawString(text, x, base);
    }
}
