package View;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;

/** The TV of the bear. He holds a game controller, and his thumb scrolls. */
final class TvFramePanel extends BearFramePanel {
    private static final long serialVersionUID = 1L;

    private final transient BufferedImage up = RoomClip.picture("paws_controller_up.png");
    private final transient BufferedImage rest = RoomClip.picture("paws_controller.png");
    private final transient BufferedImage down = RoomClip.picture("paws_controller_down.png");
    private double targetX, targetY, x, y, push;
    private int way, pushing;

    TvFramePanel(JComponent page) {
        super("tv.png", new Rectangle(100, 26, 1080, 560), page);
    }

    @Override void pointerAt(double px, double py) {
        targetX = px;
        targetY = py;
    }

    @Override void pressed(boolean isDown) {
        if (isDown) turnedWheel(1);
    }

    @Override void turnedWheel(int turn) {
        way = Integer.signum(turn);
        pushing = 9;
    }

    @Override boolean step() {
        double before = x + y * 3 + push * 7;
        x = towards(x, targetX, .16);
        y = towards(y, targetY, .16);
        push = towards(push, pushing > 0 ? 1 : 0, .5);
        if (pushing > 0) pushing--;
        return before != x + y * 3 + push * 7;
    }

    @Override void paintPaws(Graphics2D g) {
        BufferedImage paws = push <= .4 || way == 0 ? rest : way < 0 ? up : down;
        if (paws != null) paintPaw(g, paws, (RoomMoviePanel.ROOM_WIDTH - paws.getWidth()) / 2.0 + x * 16, 470 + y * 8 + push * 3, 1);
    }
}
