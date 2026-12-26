package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;

/** The computer of the bear. His right paw holds the mouse and the left one types. */
final class ComputerFramePanel extends BearFramePanel {
    private static final long serialVersionUID = 1L;
    private static final Rectangle SCREEN = new Rectangle(100, 24, 1080, 592);
    private static final int MARGIN = 14, TITLE_HEIGHT = 26;

    private final transient BufferedImage[] right = {RoomClip.picture("paw_mouse_0.png"),
            RoomClip.picture("paw_mouse_1.png"), RoomClip.picture("paw_mouse_2.png")};
    private final transient BufferedImage[] left = {RoomClip.picture("paw_keys_0.png"),
            RoomClip.picture("paw_keys_1.png"), RoomClip.picture("paw_keys_2.png")};
    private final transient BufferedImage behind;
    private double targetX, targetY, x, y, press, tap, slide, slideTarget;
    private boolean button;
    private int typing;

    ComputerFramePanel(JComponent page) {
        super("desk.png", SCREEN, page);
        behind = null;
    }

    /** A window inside the monitor, over the page that was there before. */
    private ComputerFramePanel(JComponent window, ComputerFramePanel before) {
        super("desk.png", SCREEN, window);
        behind = before.pictureWithoutPaws();
        x = targetX = before.x;
        y = targetY = before.y;
    }

    /**
     * Opens a dialog inside the monitor when its owner is shown there. Otherwise nothing changes.
     *
     * @param size the size of the dialog, or {@code null} for the size that it needs
     * @return whether the dialog is inside the monitor
     */
    static boolean putInside(JDialog dialog, Window owner, Dimension size) {
        Container page = owner instanceof RootPaneContainer window ? window.getContentPane() : null;
        if (!(page instanceof ComputerFramePanel before) || !before.hasPicture() || !before.isShowing()) return false;
        JLabel title = new JLabel("   " + dialog.getTitle());
        title.setFont(new Font("Segoe UI", Font.BOLD, 13));
        title.setForeground(Color.WHITE);
        title.setOpaque(true);
        title.setBackground(new Color(38, 52, 110));
        title.setPreferredSize(new Dimension(100, TITLE_HEIGHT));
        JPanel window = new JPanel(new BorderLayout());
        window.setBorder(BorderFactory.createLineBorder(new Color(70, 92, 170)));
        window.add(title, BorderLayout.NORTH);
        window.add(dialog.getContentPane(), BorderLayout.CENTER);
        Dimension wanted = size == null ? window.getPreferredSize() : size;
        Rectangle area = RoomMoviePanel.area(before);
        Dimension fits = new Dimension(
                Math.min(wanted.width, area.width * SCREEN.width / RoomMoviePanel.ROOM_WIDTH - 2 * MARGIN),
                Math.min(wanted.height, area.height * SCREEN.height / RoomMoviePanel.ROOM_HEIGHT - 2 * MARGIN));
        window.setPreferredSize(fits);
        window.setMinimumSize(fits);
        JPanel middle = new JPanel(new GridBagLayout());
        middle.setOpaque(false);
        middle.add(window);
        dialog.setContentPane(new ComputerFramePanel(middle, before));
        RoomMoviePanel.cover(dialog, before);
        return true;
    }

    @Override void paintBehind(Graphics2D g) {
        if (behind == null) {
            super.paintBehind(g);
            return;
        }
        g.drawImage(behind, 0, 0, getWidth(), getHeight(), null);
        g.setColor(new Color(8, 12, 32, 130));
        g.fill(getComponent(0).getBounds());
    }

    @Override void pointerAt(double px, double py) {
        targetX = Math.max(-1.15, Math.min(1.15, px * 1.14));
        targetY = Math.max(-1.15, Math.min(1.25, py * 1.2 + 0.1));
    }

    @Override void pressed(boolean down) {
        button = down;
    }

    @Override void typed(int keyCode) {
        typing = 7;
        slideTarget = (keyCode * 37 % 11 - 5) * 2.6;
    }

    @Override boolean step() {
        double before = x + y * 3 + press * 7 + tap * 11 + slide * 13;
        x = towards(x, targetX, .30);
        y = towards(y, targetY, .30);
        press = towards(press, button ? 1 : 0, .45);
        tap = towards(tap, typing > 3 ? 1 : 0, .50);
        slide = towards(slide, typing > 0 ? slideTarget : 0, .22);
        if (typing > 0) typing--;
        return before != x + y * 3 + press * 7 + tap * 11 + slide * 13;
    }

    @Override void paintPaws(Graphics2D g) {
        paintPaw(g, left[(int) Math.round(tap * 2)], 65 + slide, 491 + tap * 5, 1);
        paintPaw(g, right[(int) Math.round(press * 2)], 769 + x * 56, 497 + y * 19 + press * 4, 1 + y * .025);
    }
}
