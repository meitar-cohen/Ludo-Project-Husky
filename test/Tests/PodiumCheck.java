package Tests;

import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import Controller.GameController;
import Controller.MovementController;
import Model.Game;
import Model.Player;
import View.GameScreen;

/**
 * The end screen of the 3D version: the winners stand on a podium with three places (even with two
 * players), a trophy above them, and the 4th player lies on the floor next to the podium. The 2D
 * version keeps the old end screen. The View classes are package-private, so they are used through
 * reflection.
 */
public final class PodiumCheck {
    private static final int W = 1150, H = 800;

    private PodiumCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Constructor<?> constructor;
    private static Method paintScene;
    private static Object theme;

    private static BufferedImage render(String[] names, String[] colors, double time) throws Exception {
        JPanel panel = (JPanel) constructor.newInstance(names, colors, "Easy", "00:10:00", "", theme);
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        paintScene.invoke(panel, g, W, H, time);
        g.dispose();
        return image;
    }

    private static int hash(BufferedImage image) {
        return Arrays.hashCode(image.getRGB(0, 0, W, H, null, 0, W));
    }

    /** Number of pixels in the region that are different in the two images. */
    private static int different(BufferedImage one, BufferedImage two, int x0, int y0, int x1, int y1) {
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (one.getRGB(x, y) != two.getRGB(x, y)) count++;
            }
        }
        return count;
    }

    /** Pixels in the region that look like the gold of the first-place cup. */
    private static int goldPixels(BufferedImage image, int x0, int y0, int x1, int y1) {
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
                if (r > 200 && gr > 150 && gr < 225 && b < 110) count++;
            }
        }
        return count;
    }

    public static void main(String[] args) throws Exception {
        Class<?> themeClass = Class.forName("View.WorldTheme");
        Class<?> panelClass = Class.forName("View.PodiumPanel");
        constructor = panelClass.getDeclaredConstructor(String[].class, String[].class, String.class, String.class,
                String.class, themeClass);
        constructor.setAccessible(true);
        paintScene = panelClass.getDeclaredMethod("paintScene", Graphics2D.class, int.class, int.class, double.class);
        paintScene.setAccessible(true);
        Class<?> themes = Class.forName("View.Themes");
        Method all = themes.getDeclaredMethod("all");
        all.setAccessible(true);
        List<?> worlds = (List<?>) all.invoke(null);
        theme = worlds.get(0);

        String[] colors = {"Green", "Red", "Blue", "Yellow"};
        String[] four = {"Dana", "Omer", "Noa", "Yuval"};
        String[] three = Arrays.copyOf(four, 3);
        String[] two = Arrays.copyOf(four, 2);

        // every world paints a full picture, and the picture moves (confetti, camera, trophy)
        for (Object world : worlds) {
            theme = world;
            BufferedImage early = render(four, colors, 0.5);
            BufferedImage later = render(four, colors, 2.7);
            Set<Integer> colours = new HashSet<>();
            for (int y = 0; y < H; y += 5) {
                for (int x = 0; x < W; x += 5) colours.add(early.getRGB(x, y));
            }
            check(colours.size() > 300, "the podium is painted, not empty (" + colours.size() + " colours)");
            check(hash(early) != hash(later), "the scene is animated");
        }
        theme = worlds.get(0);
        System.out.println("PASS - the podium is painted in every world and is animated");

        // the first place has a gold trophy above the winner (the middle of the screen, high up)
        BufferedImage withFour = render(four, colors, 1.6);
        check(goldPixels(withFour, 480, 80, 680, 220) > 150, "a gold trophy above the winner");
        System.out.println("PASS - a gold trophy above the winner");

        // the podium always has three places, even with two players: the third place is empty
        BufferedImage withTwo = render(two, colors, 1.6);
        BufferedImage withThree = render(three, colors, 1.6);
        check(different(withTwo, withThree, 640, 220, 860, 560) > 3000, "the third place changes when a third player exists");
        check(different(withTwo, withThree, 80, 80, 400, 520) < different(withTwo, withThree, 640, 220, 860, 560),
                "the difference is on the third place, not on the others");
        System.out.println("PASS - the podium has three places, the third one is empty with two players");

        // the 4th player lies on the floor next to the podium, nothing is there with three players
        check(different(withThree, withFour, 900, 400, 1150, 700) > 3000, "the fourth player appears next to the podium");
        check(different(withThree, withFour, 80, 80, 400, 520) < 600, "the rest of the scene is the same");
        System.out.println("PASS - the 4th player lies next to the podium");

        // missing data does not break the screen
        BufferedImage nothing = render(null, null, 1.0);
        check(nothing != null, "no ranking at all");
        BufferedImage one = render(new String[]{"Solo"}, new String[]{"Blue"}, 1.0);
        check(hash(one) != hash(nothing), "a single player is shown");
        BufferedImage longName = render(new String[]{"A very very long player name indeed", "B", "C", "D"}, colors, 1.0);
        check(longName != null, "a long name");
        System.out.println("PASS - missing and long data are handled");

        // the 3D game ends on the podium, the 2D game keeps the old end screen
        Class<?> gameScreen = GameScreen.class;
        Method showEnd = gameScreen.getDeclaredMethod("showEndScreen");
        showEnd.setAccessible(true);
        String[] contents = new String[2];
        for (int mode = 0; mode < 2; mode++) {
            boolean threeD = mode == 0;
            int index = mode;
            SwingUtilities.invokeAndWait(() -> {
                try {
                    Game game = new Game(new Player[]{new Player("Ann", "Green"), new Player("Bob", "Red")}, "Easy");
                    GameController controller = TestPlayers.controllerFor(game, new MovementController(game));
                    JFrame frame = new JFrame();
                    GameScreen screen = new GameScreen(controller, "Easy", threeD);
                    frame.setContentPane(screen);
                    frame.setSize(1150, 800);
                    frame.setVisible(true);
                    showEnd.invoke(screen);
                    Container content = frame.getContentPane();
                    contents[index] = content.getClass().getSimpleName();
                    frame.dispose();
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
            });
        }
        check("PodiumPanel".equals(contents[0]), "the 3D game ends with the podium, not " + contents[0]);
        check("EndGameScreen".equals(contents[1]), "the 2D game keeps the old end screen, not " + contents[1]);
        System.out.println("PASS - 3D ends on the podium, 2D keeps the end screen");
        System.out.println("All podium checks passed.");
        System.exit(0);
    }
}
