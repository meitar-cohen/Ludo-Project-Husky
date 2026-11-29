package Tests;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * The transition screen between the choice of a 3D world and the game: every world has its own line,
 * the frames change over time and fade out at the end, and the screen opens the game by itself
 * (or at once on a click), but never before the game is ready. The View classes are package-private,
 * so they are used through reflection.
 */
public final class WorldIntroCheck {
    private WorldIntroCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static int hash(BufferedImage image) {
        return Arrays.hashCode(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
    }

    private static double brightness(BufferedImage image) {
        double sum = 0;
        int count = 0;
        for (int y = 0; y < image.getHeight(); y += 8) {
            for (int x = 0; x < image.getWidth(); x += 8) {
                int rgb = image.getRGB(x, y);
                sum += ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
                count++;
            }
        }
        return sum / (3.0 * count);
    }

    public static void main(String[] args) throws Exception {
        Class<?> themes = Class.forName("View.Themes");
        Method all = themes.getDeclaredMethod("all");
        all.setAccessible(true);
        List<?> list = (List<?>) all.invoke(null);
        Class<?> themeClass = Class.forName("View.WorldTheme");
        Method introLine = themeClass.getDeclaredMethod("introLine");
        introLine.setAccessible(true);
        Class<?> screenClass = Class.forName("View.WorldIntroScreen");
        Method paintFrame = screenClass.getDeclaredMethod("paintFrame", Graphics2D.class, themeClass, int.class, int.class, double.class);
        paintFrame.setAccessible(true);
        Field secondsField = screenClass.getDeclaredField("SECONDS");
        secondsField.setAccessible(true);
        double seconds = secondsField.getDouble(null);

        // every world has its own line
        Set<String> lines = new HashSet<>();
        for (Object theme : list) {
            String line = (String) introLine.invoke(theme);
            check(line != null && line.trim().length() >= 10 && line.length() <= 40, "a short line for every world: " + line);
            lines.add(line);
        }
        check(lines.size() == list.size(), "the worlds have different lines: " + lines);
        System.out.println("PASS - every world has its own line: " + lines);

        // the frames change over time, and the end fades out
        for (Object theme : list) {
            BufferedImage[] frames = new BufferedImage[4];
            double[] times = {0.3, 1.0, 2.2, seconds};
            for (int i = 0; i < frames.length; i++) {
                frames[i] = new BufferedImage(1150, 800, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = frames[i].createGraphics();
                paintFrame.invoke(null, g, theme, 1150, 800, times[i]);
                g.dispose();
            }
            Set<Integer> pictures = new HashSet<>();
            for (BufferedImage frame : frames) {
                pictures.add(hash(frame));
            }
            check(pictures.size() == frames.length, "the frames are different from each other");
            check(brightness(frames[3]) < brightness(frames[2]) * 0.5, "the last frame is faded out");
        }
        System.out.println("PASS - the frames change over time and fade out at the end");

        // the screen opens the game by itself after the time, never before the game is ready
        Constructor<?> constructor = screenClass.getDeclaredConstructor(themeClass);
        constructor.setAccessible(true);
        Method whenReady = screenClass.getDeclaredMethod("whenGameReady", Runnable.class);
        whenReady.setAccessible(true);
        Object theme = list.get(0);

        AtomicInteger opened = new AtomicInteger();
        CountDownLatch byItself = new CountDownLatch(1);
        long[] begin = new long[1], end = new long[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                begin[0] = System.nanoTime();
                JPanel screen = (JPanel) constructor.newInstance(theme);
                whenReady.invoke(screen, (Runnable) () -> {
                    end[0] = System.nanoTime();
                    opened.incrementAndGet();
                    byItself.countDown();
                });
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        check(byItself.await((long) (seconds + 3), TimeUnit.SECONDS), "the game opens by itself");
        double took = (end[0] - begin[0]) / 1e9;
        check(took >= seconds - 0.1 && took < seconds + 0.8, "after about " + seconds + " seconds, took " + took);
        Thread.sleep(200);
        check(opened.get() == 1, "the game opens only once");
        System.out.println("PASS - the game opens by itself after the animation");

        // a click skips it at once, and a game that is not ready yet is not opened
        AtomicInteger skippedOpen = new AtomicInteger();
        CountDownLatch bySkip = new CountDownLatch(1);
        long[] skipBegin = new long[1], skipEnd = new long[1];
        JPanel[] holder = new JPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                holder[0] = (JPanel) constructor.newInstance(theme);
                holder[0].dispatchEvent(new MouseEvent(holder[0], MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                        0, 5, 5, 1, false));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        Thread.sleep(300);
        check(skippedOpen.get() == 0, "nothing opens while the game is not ready");
        SwingUtilities.invokeAndWait(() -> {
            try {
                skipBegin[0] = System.nanoTime();
                whenReady.invoke(holder[0], (Runnable) () -> {
                    skipEnd[0] = System.nanoTime();
                    skippedOpen.incrementAndGet();
                    bySkip.countDown();
                });
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        check(bySkip.await(2, TimeUnit.SECONDS), "after a click the game opens as soon as it is ready");
        check((skipEnd[0] - skipBegin[0]) / 1e9 < 0.5 && skippedOpen.get() == 1, "at once, and only once");
        System.out.println("PASS - a click skips the screen");
        System.out.println("All world intro checks passed.");
        System.exit(0);
    }
}
