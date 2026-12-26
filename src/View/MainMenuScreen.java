package View;

import Enums.HomeDestination;

import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Window;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JWindow;
import javax.swing.KeyStroke;
import javax.swing.RootPaneContainer;
import javax.swing.Timer;

/**
 * The home screen: the igloo of the bear. Every sign in the room is a button. A click shows the way
 * of the bear to the place, and there the page opens. Leaving a page shows the same way back to the sofa.
 * When the pictures of the igloo are missing, the same buttons are shown as a simple menu.
 */
public class MainMenuScreen extends JFrame implements FocusListener {

    private static final Color NAVY = new Color(12, 20, 49);
    private static final int COVER_MILLIS = 50, OPENING_MILLIS = 260;
    private static final Image APP_ICON = loadAppIcon();

    private final RoomMoviePanel room = new RoomMoviePanel();
    private Window nextPage;
    private Runnable wayBack;

    public MainMenuScreen() {
        setTitle("Ludo - Play. Learn. Win.");
        applyAppIcon(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        addSpot("New Game", HomeDestination.LUDO_BOARD, new Rectangle(626, 448, 180, 98),
                new Rectangle(675, 504, 102, 20));
        // SRS 3.2.8.3.4 - the game history screen reads the saved games from the history file.
        addSpot("Game History", HomeDestination.TROPHIES, new Rectangle(390, 190, 176, 198),
                new Polygon(new int[]{396, 440, 540, 547, 548, 540, 403, 394},
                        new int[]{196, 194, 192, 198, 222, 229, 233, 226}, 8));
        // ניהול שאלות מוצג בתפריט, אך נפתח רק לאחר אימות מנהל.
        addSpot("Question Management", HomeDestination.COMPUTER, new Rectangle(1040, 205, 195, 205),
                new Polygon(new int[]{1048, 1100, 1216, 1228, 1229, 1220, 1145, 1052, 1047},
                        new int[]{214, 216, 222, 230, 270, 281, 272, 261, 254}, 9));
        addSpot("Game Rules", HomeDestination.TV, new Rectangle(92, 196, 222, 248),
                new Polygon(new int[]{115, 175, 252, 258, 258, 250, 130, 121},
                        new int[]{205, 200, 199, 206, 238, 246, 259, 254}, 8));
        addSpot("Exit", HomeDestination.DOOR, new Rectangle(736, 132, 157, 284),
                new Polygon(new int[]{744, 795, 872, 881, 881, 874, 750, 743},
                        new int[]{138, 135, 133, 139, 170, 174, 174, 168}, 8));
        if (room.hasRoom()) {
            addSpot("Power off", HomeDestination.DOOR, new Rectangle(1198, 34, 49, 49),
                    new Ellipse2D.Double(1198, 34, 49, 49));
            Rectangle sound = RoomMoviePanel.SOUND_BUTTON;
            addSpot("Sound", e -> changeSound(), sound, new Ellipse2D.Double(sound.x, sound.y, sound.width, sound.height));
            room.wagTail();
        } else {
            room.setBackground(NAVY);
        }
        setContentPane(room);
        getRootPane().registerKeyboardAction(e -> room.skip(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        fitToRoom(this);
    }

    /** The tune starts with the home screen, and goes on in all its pages until a game starts. */
    @Override public void setVisible(boolean visible) {
        if (visible && room.hasRoom()) RoomSound.play(RoomSound.HOME);
        super.setVisible(visible);
    }

    /** The same setting as the sound button of the game. */
    private void changeSound() {
        if (room.isPlaying()) {
            if (room.isGoingBack()) room.skip();
            return;
        }
        GameSound.setMuted(!GameSound.isMuted());
        room.repaint();
    }

    /** Opens the home screen in the place of a page, and shows the way back from there to the sofa. */
    static void returnFrom(JFrame page, HomeDestination from) {
        MainMenuScreen menu = new MainMenuScreen();
        if (page.isShowing()) {
            BufferedImage last = RoomMoviePanel.pictureOf(page.getContentPane());
            menu.room.showPage(last);
            menu.wayBack = () -> menu.room.playBack(from, last);
        }
        changeWindow(page, menu);
    }

    /** All the pages of the igloo have the same size, so the change from one to another is not seen. */
    static void fitToRoom(JFrame frame) {
        frame.getContentPane().setPreferredSize(
                new Dimension(RoomMoviePanel.ROOM_WIDTH, RoomMoviePanel.ROOM_HEIGHT));
        frame.pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setSize(Math.min(frame.getWidth(), screen.width), Math.min(frame.getHeight(), screen.height));
        frame.setMinimumSize(frame.getSize());      // in a smaller window parts of the pages would be hidden
        frame.setLocationRelativeTo(null);
        frame.setResizable(true);
    }

    /**
     * Opens the next window exactly where the previous one is, and closes the previous one.
     * The system shows a new window growing, so for this short time a still picture of the page is in front of it.
     */
    static void changeWindow(JFrame previous, JFrame next) {
        if (!previous.isEnabled()) {
            next.dispose();         // a second press, while the first one is already changing the window
            return;
        }
        previous.setEnabled(false);
        boolean smooth = previous.isShowing() && new RoomMoviePanel().hasRoom();
        next.setBounds(previous.getBounds());
        GameScreen.applyWindowState(previous, next);
        JWindow cover = new JWindow();
        if (smooth) {
            Container page = previous.getContentPane();
            RoomMoviePanel still = new RoomMoviePanel();
            still.showPage(pageBeforeOpening(next, page.getSize()));
            cover.setContentPane(still);
            cover.setBounds(new Rectangle(page.getLocationOnScreen(), page.getSize()));
            cover.setAlwaysOnTop(true);
            cover.setVisible(true);
            still.paintImmediately(0, 0, still.getWidth(), still.getHeight());
            // the cover must be on the screen before the next window starts to open under it
            after(COVER_MILLIS, () -> {
                next.setVisible(true);
                after(OPENING_MILLIS, () -> endOfChange(cover, previous, next));
            });
        } else {
            next.setVisible(true);
            endOfChange(cover, previous, next);
        }
    }

    private static void after(int millis, Runnable work) {
        Timer timer = new Timer(millis, e -> work.run());
        timer.setRepeats(false);
        timer.start();
    }

    private static void endOfChange(JWindow cover, JFrame previous, JFrame next) {
        previous.dispose();
        cover.dispose();
        if (next instanceof MainMenuScreen menu && menu.wayBack != null) {
            Runnable way = menu.wayBack;
            menu.wayBack = null;
            way.run();
        }
    }

    /** @param sign the outline of the sign in the room picture; it lights up when the mouse is over the place */
    private void addSpot(String text, HomeDestination destination, Rectangle place, Shape sign) {
        addSpot(text, e -> go(destination), place, sign);
    }

    private void addSpot(String text, ActionListener action, Rectangle place, Shape sign) {
        JButton spot = new JButton(text);
        spot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        spot.addActionListener(action);
        if (room.hasRoom()) {
            // the sign is a part of the picture, so the button itself is not seen
            spot.setForeground(new Color(0, 0, 0, 0));
            spot.setOpaque(false);
            spot.setContentAreaFilled(false);
            spot.setFocusPainted(false);
            spot.setBorder(BorderFactory.createLineBorder(new Color(255, 236, 190), 2, true));
            spot.setBorderPainted(false);
            spot.addFocusListener(this);
            room.lightUp(spot, sign);
        } else {
            spot.setFont(new Font("Segoe UI", Font.BOLD, 19));
            place = new Rectangle(440, 150 + room.getComponentCount() * 84, 400, 66);
        }
        RoomMoviePanel.place(room, spot, place.x, place.y, place.width, place.height);
    }

    /** A line around the sign shows where the keyboard is. */
    @Override public void focusGained(FocusEvent event) {
        FocusEvent.Cause cause = event.getCause();
        ((JButton) event.getComponent()).setBorderPainted(cause == FocusEvent.Cause.TRAVERSAL_FORWARD
                || cause == FocusEvent.Cause.TRAVERSAL_BACKWARD);
    }

    @Override public void focusLost(FocusEvent event) {
        ((JButton) event.getComponent()).setBorderPainted(false);
    }

    private void go(HomeDestination destination) {
        // on the way to a place the signs do not answer until its page opens
        if (!isEnabled() || room.isPlaying() && !room.isGoingBack()) return;
        wayBack = null;
        switch (destination) {
            case LUDO_BOARD -> goTo(destination, GameSetupScreen::new);
            case TROPHIES -> goTo(destination, GameHistoryScreen::new);
            case COMPUTER -> goTo(destination, AdminLoginScreen::new);
            case TV -> goToRules();
            case DOOR -> room.play(destination, null, this::dispose);
        }
    }

    private void goTo(HomeDestination destination, Supplier<JFrame> maker) {
        room.play(destination, () -> {
            JFrame page = maker.get();
            nextPage = page;
            return pageBeforeOpening(page, room.getSize());
        }, () -> {
            if (room.hasRoom()) RoomSound.play(RoomSound.PAGE);
            changeWindow(this, (JFrame) nextPage);
        });
    }

    private void goToRules() {
        room.play(HomeDestination.TV, () -> {
            QuickRulesDialog rules = new QuickRulesDialog(this);
            nextPage = rules;
            return pageBeforeOpening(rules, room.getSize());
        }, () -> {
            if (room.hasRoom()) RoomSound.play(RoomSound.PAGE);
            nextPage.setVisible(true);         // waits until the rules are closed
            if (room.hasRoom()) RoomSound.play(RoomSound.HOME);
            room.playBack(HomeDestination.TV,
                    RoomMoviePanel.pictureOf(((RootPaneContainer) nextPage).getContentPane()));
        });
    }

    /** The page as it will look in its window, so that the bear sees it when he opens his eyes. */
    private static BufferedImage pageBeforeOpening(Window window, Dimension size) {
        Container page = ((RootPaneContainer) window).getContentPane();
        window.addNotify();
        page.setSize(size);
        page.validate();
        return RoomMoviePanel.pictureOf(page);
    }

    public static void applyAppIcon(Window window) {
        if (APP_ICON != null) {
            window.setIconImage(APP_ICON);
        }
    }

    private static Image loadAppIcon() {
        try (InputStream iconStream = openAppIconStream()) {
            return iconStream == null ? null : ImageIO.read(iconStream);
        } catch (IOException e) {
            return null;
        }
    }

    private static InputStream openAppIconStream() throws IOException {
        InputStream iconStream = MainMenuScreen.class.getResourceAsStream("/resources/app-icon.png");
        return iconStream != null ? iconStream : Files.newInputStream(Paths.get("resources", "app-icon.png"));
    }
}
