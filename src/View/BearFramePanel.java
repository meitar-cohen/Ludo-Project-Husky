package View;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * A page of the game as the bear sees it: inside a thing of the igloo, with his paws in front of it.
 * The mouse and the keys go to the page as usual, and the paws only follow them.
 */
abstract class BearFramePanel extends JPanel implements AWTEventListener {
    private static final long serialVersionUID = 1L;
    private static final long EVENTS = AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK
            | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK;
    private static final int PAWS_TOP = 430;

    private final transient BufferedImage picture;
    private final Timer motion = new Timer(15, e -> movePaws());
    private boolean pawsHidden;

    /** @param place where the page is in the picture of the room, 1280 x 720 */
    BearFramePanel(String pictureName, Rectangle place, JComponent page) {
        super(null);
        // without this the mouse is not heard over the parts of the page that are not a button or a field
        enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
        picture = RoomClip.picture(pictureName);
        Rectangle all = picture != null ? place
                : new Rectangle(60, 30, RoomMoviePanel.ROOM_WIDTH - 120, RoomMoviePanel.ROOM_HEIGHT - 60);
        RoomMoviePanel.place(this, page, all.x, all.y, all.width, all.height);
    }

    boolean hasPicture() {
        return picture != null;
    }

    // What the paws of each page do. Places are from -1 to 1, and pictures are drawn in the 1280 x 720 room.

    abstract void pointerAt(double x, double y);

    abstract void pressed(boolean down);

    void turnedWheel(int way) { }

    void typed(int keyCode) { }

    /** One small step. @return whether something moved */
    abstract boolean step();

    abstract void paintPaws(Graphics2D g);

    /** One step from a value towards its target, or the target itself when it is already very near. */
    static double towards(double value, double target, double speed) {
        double next = value + (target - value) * speed;
        return Math.abs(target - next) < 0.002 ? target : next;
    }

    static void paintPaw(Graphics2D g, BufferedImage paw, double x, double y, double size) {
        if (paw == null) return;
        AffineTransform place = AffineTransform.getTranslateInstance(x, y);
        place.scale(size, size);
        g.drawImage(paw, place, null);
    }

    private void movePaws() {
        if (step()) {
            Rectangle area = RoomMoviePanel.area(this);
            int top = area.y + area.height * PAWS_TOP / RoomMoviePanel.ROOM_HEIGHT;
            repaint(0, top, getWidth(), getHeight() - top);
        }
    }

    @Override public void addNotify() {
        super.addNotify();
        if (!hasPicture()) return;
        Toolkit.getDefaultToolkit().addAWTEventListener(this, EVENTS);
        motion.start();
    }

    @Override public void removeNotify() {
        motion.stop();
        Toolkit.getDefaultToolkit().removeAWTEventListener(this);
        super.removeNotify();
    }

    @Override public void eventDispatched(AWTEvent event) {
        if (!(event.getSource() instanceof JComponent source) || !SwingUtilities.isDescendingFrom(source, this)) return;
        if (event instanceof MouseEvent mouse) {
            Point p = SwingUtilities.convertPoint(source, mouse.getPoint(), this);
            pointerAt(2.0 * p.x / Math.max(1, getWidth()) - 1, 2.0 * p.y / Math.max(1, getHeight()) - 1);
            if (mouse instanceof MouseWheelEvent wheel) turnedWheel(wheel.getWheelRotation());
            if (mouse.getID() == MouseEvent.MOUSE_PRESSED) pressed(true);
            if (mouse.getID() == MouseEvent.MOUSE_RELEASED) pressed(false);
        } else if (event instanceof KeyEvent key && key.getID() == KeyEvent.KEY_PRESSED) {
            typed(key.getKeyCode());
        }
    }

    /** The picture of this page without the paws, for a window that opens inside it. */
    BufferedImage pictureWithoutPaws() {
        pawsHidden = true;
        try {
            return RoomMoviePanel.pictureOf(this);
        } finally {
            pawsHidden = false;
        }
    }

    /** What is behind the page. */
    void paintBehind(Graphics2D g) {
        if (picture != null) {
            Rectangle area = RoomMoviePanel.area(this);
            g.drawImage(picture, area.x, area.y, area.width, area.height, null);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(14, 22, 54), getWidth(), getHeight(), new Color(43, 39, 100)));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(new Color(14, 17, 30));
        g.fillRect(0, 0, getWidth(), getHeight());
        paintBehind(g);
        g.dispose();
    }

    @Override protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        if (!hasPicture() || pawsHidden) return;
        Rectangle area = RoomMoviePanel.area(this);
        Graphics2D g = (Graphics2D) graphics.create(area.x, area.y, area.width, area.height);
        g.scale(area.width / (double) RoomMoviePanel.ROOM_WIDTH, area.height / (double) RoomMoviePanel.ROOM_HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        paintPaws(g);
        g.dispose();
    }

    /** When something in the page changes, the paws are painted again too, because they are in front of it. */
    @Override protected boolean isPaintingOrigin() {
        return true;
    }

    @Override public void doLayout() {
        RoomMoviePanel.layOut(this);
    }
}
