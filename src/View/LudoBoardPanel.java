package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * The Ludo board of the igloo from above. The settings of a new game are written on it in white,
 * with controls of clear glass, so the board is always seen behind them.
 */
class LudoBoardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int CORNER = 18;

    private final transient BufferedImage board = RoomClip.picture("board.jpg");
    private final transient BufferedImage softBoard = RoomClip.picture("board_soft.jpg");

    LudoBoardPanel(String step, String title, String note) {
        super(null);
        setPreferredSize(new Dimension(RoomMoviePanel.ROOM_WIDTH, RoomMoviePanel.ROOM_HEIGHT));
        addWords(step, Font.BOLD, 13, new Rectangle(60, 26, 1160, 24));
        addWords(title, Font.BOLD, 38, new Rectangle(60, 48, 1160, 54));
        addWords(note, Font.PLAIN, 16, new Rectangle(60, 100, 1160, 28));
    }

    /** White words on the board. The place is given in the 1280 x 720 picture. */
    final JLabel addWords(String text, int style, int size, Rectangle place) {
        JLabel words = new JLabel(text, SwingConstants.CENTER);
        words.setFont(new Font("Segoe UI", style, size));
        words.setForeground(Color.WHITE);
        addControl(words, place);
        return words;
    }

    final void addControl(JComponent control, Rectangle place) {
        RoomMoviePanel.place(this, control, place.x, place.y, place.width, place.height);
    }

    @Override public void doLayout() {
        RoomMoviePanel.layOut(this);
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        GameScreen.quality(g);
        paintBoard(g, board);
        for (Component child : getComponents()) {
            if (child instanceof JLabel words && words.isVisible()) paintShadow(g, words);
        }
        g.dispose();
    }

    private void paintBoard(Graphics2D g, BufferedImage picture) {
        g.setPaint(picture == null ? new GradientPaint(0, 0, new Color(14, 22, 54),
                getWidth(), getHeight(), new Color(43, 39, 100)) : new Color(18, 14, 18));
        g.fillRect(0, 0, getWidth(), getHeight());
        if (picture != null) {
            Rectangle area = RoomMoviePanel.area(this);
            g.drawImage(picture, area.x, area.y, area.width, area.height, null);
        }
    }

    /** A soft shadow under the words, so they can be read also over the white squares of the board. */
    private static void paintShadow(Graphics2D g, JLabel words) {
        g.setFont(words.getFont());
        g.setColor(new Color(0, 0, 10, 46));
        FontMetrics metrics = g.getFontMetrics();
        int free = words.getWidth() - metrics.stringWidth(words.getText());
        int x = words.getX() + (words.getHorizontalAlignment() == SwingConstants.LEFT ? 0 : free / 2);
        int y = words.getY() + (words.getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 3; dy++) g.drawString(words.getText(), x + dx, y + dy);
        }
    }

    /**
     * Paints a control as clear glass: the board behind it is seen soft, with a thin white line around.
     *
     * @param light how much white is on the glass, from 0 to 1
     * @param line how strong the line is, from 0 to 1
     */
    static void paintGlass(Graphics2D g, JComponent control, float light, float line, float lineWidth) {
        RoundRectangle2D shape = new RoundRectangle2D.Double(1.5, 1.5,
                control.getWidth() - 3, control.getHeight() - 3, CORNER, CORNER);
        LudoBoardPanel page = (LudoBoardPanel) SwingUtilities.getAncestorOfClass(LudoBoardPanel.class, control);
        if (page != null && page.softBoard != null) {
            Graphics2D behind = (Graphics2D) g.create();
            behind.clip(shape);
            behind.translate(-control.getX(), -control.getY());
            page.paintBoard(behind, page.softBoard);
            behind.dispose();
        }
        g.setPaint(new GradientPaint(0, 0, new Color(1f, 1f, 1f, Math.min(1, light + .06f)),
                0, control.getHeight(), new Color(1f, 1f, 1f, light * .5f)));
        g.fill(shape);
        g.setColor(new Color(1f, 1f, 1f, line));
        g.setStroke(new BasicStroke(lineWidth));
        g.draw(shape);
    }
}
