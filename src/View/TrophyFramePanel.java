package View;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;

/** The board that the bear holds near his trophies. A finger taps on it with every click. */
final class TrophyFramePanel extends BearFramePanel {
    private static final long serialVersionUID = 1L;

    private final transient BufferedImage left = RoomClip.picture("paw_board_left.png");
    private final transient BufferedImage right = RoomClip.picture("paw_board_right.png");
    private final transient BufferedImage tapping = RoomClip.picture("paw_board_tap.png");
    private double targetX, targetY, x, y, tap;
    private int time;

    TrophyFramePanel(JComponent page) {
        super("trophies.png", new Rectangle(155, 22, 970, 640), page);
    }

    @Override void pointerAt(double px, double py) {
        targetX = px;
        targetY = py;
    }

    @Override void pressed(boolean down) {
        if (down) time = 8;
    }

    @Override boolean step() {
        double before = x + y * 3 + tap * 7;
        x = towards(x, targetX, .14);
        y = towards(y, targetY, .14);
        tap = towards(tap, time > 0 ? 1 : 0, .5);
        if (time > 0) time--;
        return before != x + y * 3 + tap * 7;
    }

    @Override void paintPaws(Graphics2D g) {
        paintPaw(g, left, -392 + x * 7, 474 + y * 7, 1);
        paintPaw(g, tap > .4 ? tapping : right, 1042 + x * 7, 474 + y * 7 + tap * 3, 1);
    }
}
