import View.GameScreen;
import View.QuickRulesDialog;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Verifies the in-game (?) Quick Rules button and QuickRulesDialog across all modes. */
public class QuickRulesDialogCheck {

    public static void main(String[] args) throws Exception {
        for (String difficulty : new String[]{"Easy", "Medium", "Hard"}) {
            verifyMode(difficulty);
        }
        verifyLiveButtonOpensAndClosesDialog();
        System.out.println("PASS - QuickRulesDialogCheck");
    }

    private static void verifyMode(String difficulty) throws Exception {
        Throwable[] error = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            GameScreen screen = null;
            QuickRulesDialog dialog = null;
            try {
                screen = new GameScreen(TestPlayers.gameController(
                        new String[]{"Alice", "Bob"},
                        new String[]{"Blue", "Red"},
                        difficulty), difficulty);

                JButton button = findByName(screen, "quickRulesButton", JButton.class);
                check(button != null, difficulty + ": quickRulesButton missing from GameScreen");
                check("Quick Rules".equals(button.getText()),
                        difficulty + ": button text should be 'Quick Rules'");
                check(button.getIcon() != null, difficulty + ": quickRulesButton should have a (?) icon");
                check(button.isEnabled(), difficulty + ": quickRulesButton should be enabled");
                check(button.getActionListeners().length > 0,
                        difficulty + ": quickRulesButton should have an action listener");

                Method factory = GameScreen.class.getDeclaredMethod("createQuickRulesDialog");
                factory.setAccessible(true);
                dialog = (QuickRulesDialog) factory.invoke(screen);
                check(dialog != null, difficulty + ": QuickRulesDialog was null");
                check(difficulty.equals(dialog.getDifficulty()),
                        difficulty + ": dialog difficulty mismatch");

                // Render the dialog content off-screen to ensure layout and custom painting succeed
                dialog.doLayout();
                Container content = dialog.getContentPane();
                content.setSize(dialog.getSize());
                layoutTree(content);
                BufferedImage img = new BufferedImage(
                        dialog.getWidth(), dialog.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                content.paint(g2);
                g2.dispose();

                JScrollPane scroll = (JScrollPane) ((BorderLayout) content.getLayout())
                        .getLayoutComponent(BorderLayout.CENTER);
                JScrollBar bar = scroll.getVerticalScrollBar();
                check("ModernScrollBarUI".equals(bar.getUI().getClass().getSimpleName()),
                        difficulty + ": the scroll bar should look like the one in question management");
                bar.setValue(bar.getMaximum());
                check(bar.getValue() > 0, difficulty + ": the rules should scroll to their end");

                String allText = collectLabelText(content);
                check(allText.contains("Steps = Step Die") && allText.contains("(Boost \u2212 1)"),
                        difficulty + ": Boost formula missing from QuickRulesDialog");
                check(allText.contains("(UltraBoost \u2212 1)"),
                        difficulty + ": UltraBoost formula missing from QuickRulesDialog");
                check(allText.contains("Start Square (#)"),
                        difficulty + ": Start symbol explanation missing");
                check(allText.contains("Protection Square (Star)"),
                        difficulty + ": Star symbol explanation missing");
                check(allText.contains("Arrow Square"),
                        difficulty + ": Arrow symbol explanation missing");
                check(allText.contains("Surprise Square (!)"),
                        difficulty + ": Surprise symbol explanation missing");
                check(allText.contains("Easy Question (?)")
                        && allText.contains("Medium Question (?)")
                        && allText.contains("Hard Question (?)"),
                        difficulty + ": Question symbol explanations missing");
                check(allText.contains("Double Block"),
                        difficulty + ": Double Block explanation missing");
                check(allText.contains("Home Path"),
                        difficulty + ": Home Path explanation missing");
                check(allText.contains("[ACTIVE]"),
                        difficulty + ": ACTIVE difficulty indicator missing");
                check(allText.contains("ULTRA BOOST ROLL"),
                        difficulty + ": Surprise UltraBoost event missing");
                check(allText.contains("INSTANT FINISH"),
                        difficulty + ": Surprise Instant Finish event missing");
                check(allText.contains("30%"),
                        difficulty + ": Surprise probabilities missing");

                JButton gotIt = findByName(content, "quickRulesGotItButton", JButton.class);
                check(gotIt != null, difficulty + ": Got it button missing");
            } catch (Throwable t) {
                error[0] = t;
            } finally {
                if (dialog != null) {
                    dialog.dispose();
                }
                cleanupScreen(screen);
            }
        });
        if (error[0] != null) {
            throw new AssertionError("QuickRulesDialog check failed for " + difficulty, error[0]);
        }
        System.out.println("PASS - " + difficulty + " quick rules button & dialog content verified");
    }

    private static void verifyLiveButtonOpensAndClosesDialog() throws Exception {
        Throwable[] error = new Throwable[1];
        boolean[] dialogObserved = new boolean[1];
        SwingUtilities.invokeAndWait(() -> {
            GameScreen screen = null;
            JFrame frame = null;
            try {
                screen = new GameScreen(TestPlayers.gameController(
                        new String[]{"Alice", "Bob"},
                        new String[]{"Green", "Yellow"},
                        "Hard"), "Hard");
                frame = new JFrame("QuickRules Test");
                frame.setSize(1100, 760);
                frame.setContentPane(screen);
                frame.setVisible(true);

                JButton button = findByName(screen, "quickRulesButton", JButton.class);
                check(button != null, "Live test: quickRulesButton missing");

                Timer closer = new Timer(120, e -> {
                    for (Window w : Window.getWindows()) {
                        if (w instanceof QuickRulesDialog && w.isShowing()) {
                            dialogObserved[0] = true;
                            JButton gotIt = findByName(w, "quickRulesGotItButton", JButton.class);
                            if (gotIt != null) {
                                gotIt.doClick();
                            } else {
                                w.dispose();
                            }
                            ((Timer) e.getSource()).stop();
                            return;
                        }
                    }
                });
                closer.setRepeats(true);
                closer.start();

                button.doClick();
                closer.stop();

                check(dialogObserved[0], "Clicking (?) button did not show QuickRulesDialog");
                for (Window w : Window.getWindows()) {
                    if (w instanceof QuickRulesDialog && w.isShowing()) {
                        throw new AssertionError("QuickRulesDialog did not close after clicking Got it");
                    }
                }
            } catch (Throwable t) {
                error[0] = t;
            } finally {
                cleanupScreen(screen);
                if (frame != null) {
                    frame.dispose();
                }
            }
        });
        if (error[0] != null) {
            throw new AssertionError("Live QuickRulesDialog open/close check failed", error[0]);
        }
        System.out.println("PASS - clicking (?) button opens and closes QuickRulesDialog");
    }

    private static void cleanupScreen(GameScreen screen) {
        if (screen == null) {
            return;
        }
        try {
            Field timerField = GameScreen.class.getDeclaredField("gameTimer");
            timerField.setAccessible(true);
            Timer timer = (Timer) timerField.get(screen);
            if (timer != null) {
                timer.stop();
            }
        } catch (Exception ignored) {
        }
        try {
            Method cleanup = GameScreen.class.getDeclaredMethod("cleanupObservers");
            cleanup.setAccessible(true);
            cleanup.invoke(screen);
        } catch (Exception ignored) {
        }
    }

    private static void layoutTree(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                layoutTree(child);
            }
        }
    }

    private static <T extends Component> T findByName(Component root, String name, Class<T> type) {
        if (name.equals(root.getName()) && type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                T found = findByName(child, name, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String collectLabelText(Component root) {
        StringBuilder sb = new StringBuilder();
        collectLabelText(root, sb);
        return sb.toString();
    }

    private static void collectLabelText(Component c, StringBuilder sb) {
        if (c instanceof JLabel) {
            String text = ((JLabel) c).getText();
            if (text != null) {
                sb.append(text).append('\n');
            }
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                collectLabelText(child, sb);
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
