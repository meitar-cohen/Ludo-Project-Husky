package View;

import Enums.HomeDestination;

import java.awt.AWTEvent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The igloo room. It shows the way of the bear to a place in the room, and the same way backwards.
 * At the end of a way the bear opens his eyes and sees the next page; on the way back they close over it.
 * Over the Ludo board there is no bear, so there the page only fades in and out.
 */
final class RoomMoviePanel extends JPanel {
    private static final long serialVersionUID = 1L;
    static final int ROOM_WIDTH = 1280, ROOM_HEIGHT = 720;
    private static final String PLACE = "room.place", SIGN = "room.sign", LIGHT = "room.light";
    private static final double MOST_STRETCH = 1.10;
    private static final double BLINK_SECONDS = 0.27, FADE_SECONDS = 0.55, FADE_BEFORE_END = 0.28;
    private static final int PICTURES_AHEAD = 12, LID_SCALE = 4;
    private static final long SKIP_AFTER_NANOS = 500_000_000L;
    private static final double SIGN_GROWTH = 0.12, SIGN_BRIGHTNESS = 0.40, LIGHT_SECONDS = 0.15;
    static final Rectangle SOUND_BUTTON = new Rectangle(1138, 33, 49, 49);
    private static final Rectangle SOUND_PICTURE = new Rectangle(1132, 27, 61, 61);
    private static final double REST_SECONDS = 0.25, WAG_SECONDS = 2 * RoomSound.TUNE_BEAT, WAG_START = 0.34;
    private static final double LATE_STEP_SECONDS = 0.2;
    private static final int REST_MILLIS = 16;
    /** The first pictures of two ways are the same: long on the same side of the room, and short on different sides. */
    private static final int SAME_LEFT = 40, SAME_RIGHT = 56, SAME_ON_SOFA = 18;
    private static final double HURRY = 2.5, TURN_SECONDS = 0.13;
    private static final Color SIGN_GLOW = new Color(255, 232, 165, 22);

    private final transient BufferedImage room = RoomClip.picture("room.jpg");
    private final Timer timer = new Timer(8, e -> step());
    private final Timer lightTimer = new Timer(8, e -> stepLights());
    private long lightClock;
    private final Timer restTimer = new Timer(REST_MILLIS, e -> stepRest());
    private transient BufferedImage[] tail;         // null - the bear does not wag his tail in this panel
    private transient RoomClip tailClip;
    private int tailShown;
    private double rest = 1;                        // 1 - he sits on the sofa, 0 - he is on his way
    private double[] steps = {};
    private int nextStep;
    private HomeDestination place;
    private transient Runnable nextWay;             // where he goes in the middle of the way back
    private int turnAt, firstPicture;
    private long lastTick;
    private transient BufferedImage partBefore;
    private int leftBefore, topBefore;
    private double turned;                          // 0 - the picture before the turn, 1 - the new way
    private transient BufferedImage part;
    private int partLeft, partTop;
    private transient BufferedImage page;
    private transient Supplier<BufferedImage> pageMaker;
    private double pageShown;               // 0 - the page is not seen, 1 - it is all that is seen
    private transient RoomClip clip;
    private transient BlockingQueue<Future<BufferedImage>> ahead;
    private transient ExecutorService readers;
    private transient Runnable atEnd;
    private boolean backwards, fading;
    private int shown;
    private long started;

    RoomMoviePanel() {
        super(null);
        setBackground(new Color(14, 17, 30));
        enableEvents(AWTEvent.MOUSE_EVENT_MASK);
    }

    /** Without the picture of the room there is nothing to show, and the menu is a simple one. */
    boolean hasRoom() {
        return room != null;
    }

    boolean isPlaying() {
        return clip != null;
    }

    boolean isGoingBack() {
        return isPlaying() && backwards;
    }

    /** Shows only a picture of a page, without any movement. */
    void showPage(BufferedImage picture) {
        stop();
        page = picture;
        pageShown = 1;
        repaint();
    }

    /**
     * Shows the way to a place, then the next page, and calls {@code then}.
     * The page is made only when the eyes of the bear are closed, so the way starts right after the click.
     *
     * On the way back he does not jump to the sofa: he hurries, turns on the way, and goes to the new place.
     *
     * @param nextPage makes the next page and gives its picture; {@code null} when no page comes next
     */
    void play(HomeDestination destination, Supplier<BufferedImage> nextPage, Runnable then) {
        if (isGoingBack()) {
            turnAt = samePictures(place, destination);
            nextWay = () -> playFrom(turnAt, destination, nextPage, then);
        } else {
            playFrom(0, destination, nextPage, then);
        }
    }

    private int samePictures(HomeDestination from, HomeDestination to) {
        if (from == to) return lastPicture();
        if (from == HomeDestination.LUDO_BOARD || to == HomeDestination.LUDO_BOARD) return 0;
        if (isOnLeft(from) != isOnLeft(to)) return SAME_ON_SOFA;
        return isOnLeft(from) ? SAME_LEFT : SAME_RIGHT;
    }

    private static boolean isOnLeft(HomeDestination destination) {
        return destination == HomeDestination.TV || destination == HomeDestination.TROPHIES;
    }

    /** The two pictures at the turn are nearly the same, and one goes softly into the other. */
    private void turn() {
        turnAt = Math.min(turnAt, pictureAt(shown));
        BufferedImage before = part;
        leftBefore = partLeft;
        topBefore = partTop;
        nextWay.run();
        partBefore = before;
        turned = 0;
    }

    private void playFrom(int picture, HomeDestination destination, Supplier<BufferedImage> nextPage, Runnable then) {
        stop();
        page = null;
        pageMaker = nextPage;
        firstPicture = picture;
        begin(destination, then, false);
        if (isPlaying() && fading) makePage();
    }

    /** Shows the way back from a place to the sofa, starting from the page that was seen there. */
    void playBack(HomeDestination destination, BufferedImage lastPage) {
        stop();
        page = lastPage;
        pageMaker = null;
        firstPicture = 0;
        begin(destination, null, true);
    }

    private void makePage() {
        if (pageMaker == null) return;
        Supplier<BufferedImage> maker = pageMaker;
        pageMaker = null;
        long before = System.nanoTime();
        page = maker.get();
        if (started != 0) started += System.nanoTime() - before;
    }

    private void begin(HomeDestination destination, Runnable then, boolean back) {
        atEnd = then;
        backwards = back;
        fading = destination == HomeDestination.LUDO_BOARD;
        pageShown = back ? 1 : 0;
        for (Component sign : getComponents()) {        // on the way to a place the signs do not answer
            sign.setCursor(back || room == null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
        }
        try {
            clip = room == null ? null : RoomClip.load(destination);
        } catch (IOException e) {
            clip = null;
        }
        if (clip == null) {
            finish();
            return;
        }
        shown = firstPicture - 1;
        lastTick = 0;
        started = 0;
        place = destination;
        steps = RoomSound.stepTimes(destination, back);
        nextStep = 0;
        if (back) rest = 0;
        ahead = new ArrayBlockingQueue<>(PICTURES_AHEAD);
        readers = Executors.newFixedThreadPool(3, RoomMoviePanel::daemon);
        readAhead();
        timer.start();
        repaint();
    }

    private static Thread daemon(Runnable work) {
        Thread thread = new Thread(work, "igloo-pictures");
        thread.setDaemon(true);
        return thread;
    }

    private int lastPicture() {
        return clip.length() - 1;
    }

    /** Keeps the next pictures in work, in the order in which they are shown. */
    private void readAhead() {
        for (int next = shown + 1 + ahead.size(); next <= lastPicture() && ahead.remainingCapacity() > 0; next++) {
            RoomClip from = clip;
            int index = pictureAt(next);
            ahead.add(readers.submit(() -> from.part(index)));
        }
    }

    private int pictureAt(int position) {
        return backwards ? lastPicture() - position : position;
    }

    /** Jumps to the end of the way that is shown now. */
    void finish() {
        makePage();
        Runnable then = atEnd, way = nextWay;
        stop();
        if (backwards || page == null) {
            page = null;
            pageShown = 0;
        } else {
            pageShown = 1;
        }
        if (backwards) {
            part = null;
            findMouse();
        }
        repaint();
        if (then != null) then.run();
        if (way != null) {
            turnAt = 0;
            way.run();
        }
    }

    /** The player does not want to wait: Escape on every way, and a click only on the way back. */
    void skip() {
        if (isPlaying() && started != 0 && System.nanoTime() - started > SKIP_AFTER_NANOS) finish();
    }

    @Override protected void processMouseEvent(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_PRESSED && isGoingBack()) skip();
        super.processMouseEvent(event);
    }

    private void stop() {
        timer.stop();
        if (readers != null) readers.shutdownNow();
        readers = null;
        ahead = null;
        clip = null;
        atEnd = null;
        nextWay = null;
        partBefore = null;
    }

    /** One tick of the clock: the pictures keep to the real time, also when the computer is slow. */
    private void step() {
        if (clip == null) return;
        if (started == 0) {
            for (Future<BufferedImage> picture : ahead) {
                if (!picture.isDone()) return;
            }
            started = System.nanoTime();
        }
        long now = System.nanoTime();
        if (nextWay != null && lastTick != 0) started -= (long) ((now - lastTick) * (HURRY - 1));
        lastTick = now;
        double seconds = (now - started) / 1e9 + firstPicture / (double) clip.picturesPerSecond();
        double way = lastPicture() / (double) clip.picturesPerSecond();
        double pageSeconds = page == null ? 0 : fading ? FADE_SECONDS : BLINK_SECONDS;
        if (backwards) {
            pageShown = page == null ? 0 : 1 - seconds / pageSeconds;
            showPicturesUntil(seconds - (fading ? 0 : pageSeconds));
            hearStepsUntil(seconds - pageSeconds, way);
            if (nextWay != null && pageShown <= 0 && shown >= 0 && pictureAt(shown) <= turnAt) {
                turn();
                return;
            }
        } else {
            showPicturesUntil(seconds);
            hearStepsUntil(seconds, way);
            turned = (now - started) / 1e9 / TURN_SECONDS;
            if (turned >= 1) partBefore = null;
            rest = Math.max(0, Math.min(rest, 1 - seconds / REST_SECONDS));
            if (shown >= lastPicture() && pageMaker != null) {
                makePage();
                return;
            }
            double opening = seconds - way + (fading ? FADE_BEFORE_END : 0);
            pageShown = page == null || shown < lastPicture() && !fading ? 0 : opening / pageSeconds;
        }
        pageShown = Math.max(0, Math.min(1, pageShown));
        repaint();
        Toolkit.getDefaultToolkit().sync();
        if (shown >= lastPicture() && (backwards ? pageShown == 0 : page == null || pageShown == 1)) finish();
    }

    /** On the way back the pictures go backwards, so the last step comes first. */
    private void hearStepsUntil(double seconds, double way) {
        while (nextStep < steps.length) {
            int number = backwards ? steps.length - 1 - nextStep : nextStep;
            double late = seconds + RoomSound.DELAY - (backwards ? way - steps[number] : steps[number]);
            if (late < 0) return;
            if (late < LATE_STEP_SECONDS) RoomSound.step(place, number);
            nextStep++;
        }
    }

    private void showPicturesUntil(double seconds) {
        int due = (int) Math.min(lastPicture(), Math.floor(seconds * clip.picturesPerSecond()));
        while (shown < due) {
            Future<BufferedImage> next = ahead.peek();
            if (next == null || !next.isDone()) break;
            ahead.poll();
            shown++;
            try {
                part = next.get();
                partLeft = clip.left(pictureAt(shown));
                partTop = clip.top(pictureAt(shown));
            } catch (InterruptedException | ExecutionException e) {
                part = null;        // a damaged picture must not stop the player from getting to the page
            }
            readAhead();
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (room == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (page == null || pageShown < 1) {
            Rectangle area = area(this);
            Graphics2D r = (Graphics2D) g.create(area.x, area.y, area.width, area.height);
            r.scale(area.width / (double) ROOM_WIDTH, area.height / (double) ROOM_HEIGHT);
            r.drawImage(room, 0, 0, null);
            if (part != null) r.drawImage(part, partLeft, partTop, null);
            if (partBefore != null) paintBeforeTurn(r);
            if (tail != null && rest > 0) paintRest(r);
            if (!isPlaying() && page == null) paintLights(r);
            r.dispose();
        }
        if (page != null && pageShown > 0) paintPage(g);
        g.dispose();
    }

    // ------------------------------------------------------------------
    // As long as the bear sits on the sofa he wags his tail to the tune, and the sound button is seen
    // ------------------------------------------------------------------

    /** From now on the bear wags his tail whenever he sits. Without the pictures of the tail he sits still. */
    void wagTail() {
        try {
            tailClip = RoomClip.load("tail.clip");
            BufferedImage[] pictures = new BufferedImage[tailClip.length()];
            for (int i = 0; i < pictures.length; i++) pictures[i] = tailClip.part(i);
            tail = pictures;
        } catch (IOException e) {
            tail = new BufferedImage[0];
        }
        restTimer.start();
    }

    @Override public void removeNotify() {
        restTimer.stop();
        super.removeNotify();
    }

    private void stepRest() {
        if (isPlaying() || page != null || !isShowing()) return;
        if (rest < 1) {
            rest = Math.min(1, rest + REST_MILLIS / 1000.0 / REST_SECONDS);
            repaint();
        }
        if (tail.length == 0) return;
        double seconds = RoomSound.isPlaying() ? RoomSound.seconds() : System.nanoTime() / 1e9;
        double wag = seconds / WAG_SECONDS + WAG_START;
        int now = (int) ((wag - Math.floor(wag)) * tail.length);
        if (now == tailShown) return;
        repaintRoom(tailPlace(tailShown).union(tailPlace(now)));
        tailShown = now;
    }

    private Rectangle tailPlace(int index) {
        return new Rectangle(tailClip.left(index), tailClip.top(index), tail[index].getWidth(), tail[index].getHeight());
    }

    /** Paints again only one part of the room picture. */
    private void repaintRoom(Rectangle part) {
        Rectangle area = area(this);
        double sx = area.width / (double) ROOM_WIDTH, sy = area.height / (double) ROOM_HEIGHT;
        repaint(area.x + (int) (part.x * sx) - 1, area.y + (int) (part.y * sy) - 1,
                (int) (part.width * sx) + 3, (int) (part.height * sy) + 3);
    }

    private void paintRest(Graphics2D r) {
        Graphics2D g = (Graphics2D) r.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) rest));
        if (tail.length > 0) g.drawImage(tail[tailShown], tailClip.left(tailShown), tailClip.top(tailShown), null);
        paintSoundButton(g);
        g.dispose();
    }

    private static void paintSoundButton(Graphics2D g) {
        g.drawImage(RoomClip.picture(GameSound.isMuted() ? "sound_off.png" : "sound_on.png"),
                SOUND_PICTURE.x, SOUND_PICTURE.y, null);
    }

    // ------------------------------------------------------------------
    // The sign of the place that the mouse is over lights up and grows a little
    // ------------------------------------------------------------------

    /** @param sign the outline of the sign of this button in the room picture */
    void lightUp(JButton button, Shape sign) {
        button.putClientProperty(SIGN, sign);
        button.putClientProperty(LIGHT, 0.0);
        button.getModel().addChangeListener(e -> startLights());
    }

    /** After the way back the mouse can already be over a sign, or not be there any more. */
    private void findMouse() {
        for (Component child : getComponents()) {
            if (child instanceof JButton button) button.getModel().setRollover(button.getMousePosition() != null);
        }
    }

    private void startLights() {
        if (lightTimer.isRunning()) return;
        lightClock = System.nanoTime();
        lightTimer.start();
    }

    /** The lights keep to the real time, also when the computer is slow. */
    private void stepLights() {
        long now = System.nanoTime();
        double change = (now - lightClock) / 1e9 / LIGHT_SECONDS;
        lightClock = now;
        boolean moving = false;
        for (Component child : getComponents()) {
            if (child instanceof JButton button && button.getClientProperty(LIGHT) instanceof Double light) {
                double next = button.getModel().isRollover()
                        ? Math.min(1, light + change) : Math.max(0, light - change);
                moving |= next != light;
                button.putClientProperty(LIGHT, next);
            }
        }
        if (moving) repaint();
        else lightTimer.stop();
    }

    private void paintLights(Graphics2D r) {
        for (Component child : getComponents()) {
            if (child instanceof JButton button && button.getClientProperty(LIGHT) instanceof Double light && light > 0) {
                paintSign(r, (Shape) button.getClientProperty(SIGN), light);
            }
        }
    }

    private void paintSign(Graphics2D r, Shape sign, double light) {
        Rectangle box = sign.getBounds();
        Graphics2D g = (Graphics2D) r.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double size = 1 + SIGN_GROWTH * light;
        g.translate(box.getCenterX(), box.getCenterY());
        g.scale(size, size);
        g.translate(-box.getCenterX(), -box.getCenterY());
        g.setColor(SIGN_GLOW);
        for (int width = 2; width <= 26 * light; width += 2) {
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(sign);
        }
        g.drawImage(cutOut(sign, box, (float) (1 + SIGN_BRIGHTNESS * light)), box.x, box.y, null);
        g.dispose();
    }

    /** Only the sign itself, without the wall around it. */
    private BufferedImage cutOut(Shape sign, Rectangle box, float brightness) {
        BufferedImage picture = new BufferedImage(box.width + 1, box.height + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(-box.x, -box.y);
        g.fill(sign);
        g.setComposite(AlphaComposite.SrcIn);
        g.drawImage(room, 0, 0, null);
        g.setComposite(AlphaComposite.SrcAtop);
        paintSoundButton(g);
        g.dispose();
        return new RescaleOp(new float[]{brightness, brightness, brightness, 1}, new float[4], null)
                .filter(picture, null);
    }

    private void paintBeforeTurn(Graphics2D r) {
        Graphics2D g = (Graphics2D) r.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - turned)));
        g.drawImage(partBefore, leftBefore, topBefore, null);
        g.dispose();
    }

    private void paintPage(Graphics2D g) {
        double k = pageShown * pageShown * (3 - 2 * pageShown);
        if (fading) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) k));
        g.drawImage(page, 0, 0, getWidth(), getHeight(), null);
        if (!fading && k < 1) g.drawImage(eyelids(k), 0, 0, getWidth(), getHeight(), null);
    }

    /** The two dark eyelids. 0 - closed, 1 - open. */
    private BufferedImage eyelids(double open) {
        int w = Math.max(1, getWidth() / LID_SCALE), h = Math.max(1, getHeight() / LID_SCALE);
        BufferedImage lids = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double edge = (26 + 60 * open) / LID_SCALE;
        for (int x = 0; x < w; x++) {
            double side = (x - w / 2.0) / (w / 2.0);
            double half = h * 0.80 * open * (1 - 0.35 * side * side);
            for (int y = 0; y < h; y++) {
                double light = Math.max(0, Math.min(1, (half - Math.abs(y - h / 2.0)) / edge + 0.5));
                light = open == 0 ? 0 : light * light * (3 - 2 * light);
                lids.setRGB(x, y, (int) Math.round(255 * (1 - light)) << 24 | 0x08090E);
            }
        }
        return lids;
    }

    @Override public void doLayout() {
        layOut(this);
    }

    // ------------------------------------------------------------------
    // The room picture is 1280 x 720; these methods fit it to the size of the window
    // ------------------------------------------------------------------

    /** The part of a panel that the room picture fills. A small stretch is allowed, so there are no empty sides. */
    static Rectangle area(Component panel) {
        double x = panel.getWidth() / (double) ROOM_WIDTH, y = panel.getHeight() / (double) ROOM_HEIGHT;
        double w = Math.min(x, y * MOST_STRETCH) * ROOM_WIDTH, h = Math.min(y, x * MOST_STRETCH) * ROOM_HEIGHT;
        int width = (int) Math.round(w), height = (int) Math.round(h);
        return new Rectangle((panel.getWidth() - width) / 2, (panel.getHeight() - height) / 2, width, height);
    }

    /** Adds a component at a place that is given in the room picture. */
    static void place(Container panel, JComponent child, int x, int y, int width, int height) {
        child.putClientProperty(PLACE, new Rectangle(x, y, width, height));
        panel.add(child);
    }

    static void layOut(Container panel) {
        Rectangle area = area(panel);
        double sx = area.width / (double) ROOM_WIDTH, sy = area.height / (double) ROOM_HEIGHT;
        for (Component child : panel.getComponents()) {
            if (child instanceof JComponent c && c.getClientProperty(PLACE) instanceof Rectangle r) {
                int left = (int) Math.round(r.x * sx), top = (int) Math.round(r.y * sy);
                c.setBounds(area.x + left, area.y + top,
                        (int) Math.round((r.x + r.width) * sx) - left, (int) Math.round((r.y + r.height) * sy) - top);
            }
        }
    }

    /** What a panel shows now, as sharp as the screen, also when its window was not opened yet. */
    static BufferedImage pictureOf(Container panel) {
        GraphicsConfiguration screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        double sharp = screen.getDefaultTransform().getScaleX();
        BufferedImage picture = new BufferedImage((int) Math.ceil(Math.max(1, panel.getWidth()) * sharp),
                (int) Math.ceil(Math.max(1, panel.getHeight()) * sharp), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.scale(sharp, sharp);
        panel.paint(g);
        g.dispose();
        return picture;
    }

    /** Puts a dialog exactly over the page of the window behind it, without a frame of its own. */
    static void cover(JDialog dialog, Container behind) {
        dialog.setUndecorated(true);
        Point place = behind.isShowing() ? behind.getLocationOnScreen() : new Point();
        dialog.setBounds(new Rectangle(place, behind.getSize()));
    }
}
