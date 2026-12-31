import Controller.GameController;
import Controller.HistoryController;
import Controller.QuestionManagementController;
import Controller.TurnController;
import Enums.SurpriseEventType;
import Model.Question;
import Model.QuestionRepository;
import View.AcademyPanel;
import View.AcademyRulebookPanel;
import View.AdminLoginScreen;
import View.EndGameScreen;
import View.GameHistoryScreen;
import View.GameScreen;
import View.GameSetupScreen;
import View.MainMenuScreen;
import View.PlayerSetupPanel;
import View.QuestionDialog;
import View.QuestionManagementScreen;
import View.QuickRulesDialog;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SRS performance check: verifies all interactive UI transitions, game actions,
 * and CSV read/write operations respond in under 1 second.
 */
public class ResponseTimeCheck {

    private static final double MAX_RESPONSE_MS = 1000.0;
    private static int measuredCount;

    public static void main(String[] args) throws Exception {
        Path tempDir = Files.createTempDirectory("ludo-perf-");
        Throwable[] error = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    warmUpSwing();

                    measure("MainMenuScreen open", () -> {
                        MainMenuScreen menu = new MainMenuScreen();
                        paintOffscreen(menu.getContentPane(), 1120, 690);
                        menu.dispose();
                    });

                    measure("GameSetupScreen open", () -> {
                        GameSetupScreen setup = new GameSetupScreen();
                        paintOffscreen(setup.getContentPane(), 1120, 690);
                        setup.dispose();
                    });

                    measure("PlayerSetupPanel open", () -> {
                        PlayerSetupPanel panel = new PlayerSetupPanel(4, "Hard");
                        paintOffscreen(panel, 1120, 690);
                    });

                    measure("Start Hard 2D game (CSV + GameScreen)", () -> {
                        GameController gc = GameController.createNewGame(
                                new String[]{"Alice", "Bob", "Cara", "Dan"},
                                new String[]{"Green", "Yellow", "Blue", "Red"}, "Hard");
                        GameScreen gs = new GameScreen(gc, "Hard", false);
                        paintOffscreen(gs, 1120, 760);
                        cleanup(gs);
                    });

                    measure("Start Hard 3D game (GameScreen 3D + 1st frame)", () -> {
                        GameController gc = GameController.createNewGame(
                                new String[]{"Alice", "Bob", "Cara", "Dan"},
                                new String[]{"Green", "Yellow", "Blue", "Red"}, "Hard");
                        GameScreen gs = new GameScreen(gc, "Hard", true);
                        paintOffscreen(gs, 1120, 760);
                        cleanup(gs);
                    });

                    GameController gc = GameController.createNewGame(
                            new String[]{"Alice", "Bob"}, new String[]{"Blue", "Red"}, "Hard");
                    GameScreen activeScreen = new GameScreen(gc, "Hard", false);
                    try {
                        measure("Dice roll + UltraBoost step calculation", () -> {
                            TurnController tc = gc.getTurnController();
                            int step = tc.rollStepDie();
                            int boost = tc.rollBoostDie();
                            tc.finishRoll(step, boost);
                        });

                        measure("Take out, move piece & Undo move", () -> {
                            gc.startGameClock();
                            gc.getTurnController().finishRoll(6, 2);
                            gc.takeOutPiece(0);
                            gc.getTurnController().finishRoll(3, 2);
                            gc.movePiece(0, 3, 72);
                            gc.getTurnController().passTurn();
                            gc.markLastMoveUndoable();
                            if (!gc.undoLastMove()) {
                                throw new AssertionError("Expected undoLastMove to succeed");
                            }
                            gc.movePiece(0, 3, 72);
                        });

                        measure("Question selection + QuestionDialog open", () -> {
                            gc.selectQuestion("hard");
                            QuestionDialog dialog = new QuestionDialog(null, gc);
                            paintOffscreen(dialog.getContentPane(), 660, 520);
                            dialog.dispose();
                        });

                        measure("Surprise resolution + SurpriseDialog open", () -> {
                            gc.getSurpriseController().resolveForPiece(
                                    SurpriseEventType.BACK_3_SQUARES, 0, 72);
                            JDialog dialog = createSurpriseDialog();
                            paintOffscreen(dialog.getContentPane(), 510, 390);
                            dialog.dispose();
                        });

                        measure("QuickRulesDialog open + render", () -> {
                            QuickRulesDialog dialog = new QuickRulesDialog(null, "Hard");
                            paintOffscreen(dialog.getContentPane(), 820, 660);
                            dialog.dispose();
                        });

                        measure("AcademyPanel (Husky Academy) open + render", () -> {
                            AcademyPanel academy = new AcademyPanel(() -> {}, () -> {});
                            paintOffscreen(academy, 1120, 690);
                        });

                        measure("AcademyRulebookPanel open + render", () -> {
                            AcademyRulebookPanel rulebook = new AcademyRulebookPanel(() -> {});
                            paintOffscreen(rulebook, 960, 680);
                        });

                        measure("HistoryController.saveFinishedGame() (temp CSV)", () -> {
                            File tempHistory = tempDir.resolve("history.csv").toFile();
                            HistoryController tempHistoryCtrl = TestPlayers.historyFor(tempHistory);
                            String saveErr = gc.saveFinishedGame(tempHistoryCtrl);
                            if (saveErr != null) {
                                throw new AssertionError("History save failed: " + saveErr);
                            }
                        });
                    } finally {
                        cleanup(activeScreen);
                    }

                    measure("EndGameScreen (2D) open + render", () -> {
                        EndGameScreen end = new EndGameScreen(
                                new String[]{"Alice", "Bob", "Cara", "Dan"},
                                new String[]{"Blue", "Red", "Green", "Yellow"},
                                "Hard", "00:08:42", "Saved to history.");
                        paintOffscreen(end, 700, 600);
                    });

                    measure("PodiumPanel (3D) open + 1st frame", () -> {
                        JPanel podium = createPodiumPanel();
                        try {
                            paintOffscreen(podium, 1150, 800);
                        } finally {
                            stopPodiumTimer(podium);
                        }
                    });

                    measure("HistoryController.loadHistory()", () -> {
                        HistoryController.getInstance().loadHistory();
                    });

                    measure("GameHistoryScreen open", () -> {
                        GameHistoryScreen history = new GameHistoryScreen();
                        paintOffscreen(history.getContentPane(), 1000, 640);
                        history.dispose();
                    });

                    measure("AdminLoginScreen open", () -> {
                        AdminLoginScreen login = new AdminLoginScreen();
                        paintOffscreen(login.getContentPane(), 980, 620);
                        login.dispose();
                    });

                    measure("QuestionManagementScreen open (CSV load)", () -> {
                        try {
                            QuestionManagementScreen qms = new QuestionManagementScreen();
                            paintOffscreen(qms.getContentPane(), 1100, 680);
                            qms.dispose();
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });

                    Path tempQuestionsCsv = tempDir.resolve("questions_copy.csv");
                    Files.copy(QuestionRepository.getProjectCsvPath(), tempQuestionsCsv);
                    measure("Question CRUD add + delete (temp CSV)", () -> {
                        try {
                            QuestionManagementController qmc =
                                    new QuestionManagementController(tempQuestionsCsv);
                            Question sample = new Question(
                                    "Performance check sample question?",
                                    new String[]{"Option A", "Option B", "Option C", "Option D"},
                                    0, "easy");
                            int id = qmc.add(sample, "MVC", "Separation", "Test");
                            qmc.delete(id);
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });
                } catch (Throwable t) {
                    error[0] = t;
                }
            });
        } finally {
            deleteTree(tempDir);
        }

        if (error[0] != null) {
            throw new AssertionError("ResponseTimeCheck failed", error[0]);
        }
        System.out.println("PASS - ResponseTimeCheck (all " + measuredCount + " actions < 1000 ms)");
    }

    /** Warms up JVM class loading and Swing/HTML rendering once before measuring user actions. */
    private static void warmUpSwing() {
        JLabel htmlWarmup = new JLabel("<html><b>warmup</b></html>");
        htmlWarmup.setSize(100, 24);
        BufferedImage img = new BufferedImage(100, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        htmlWarmup.paint(g);
        g.dispose();

        MainMenuScreen warmMenu = new MainMenuScreen();
        warmMenu.dispose();
    }

    private static JDialog createSurpriseDialog() {
        try {
            Class<?> cls = Class.forName("View.SurpriseDialog");
            Constructor<?> ctor = cls.getDeclaredConstructor(
                    Window.class, String.class, String.class, String.class);
            ctor.setAccessible(true);
            return (JDialog) ctor.newInstance(
                    null, "A LITTLE DETOUR!", "-3 SQUARES", "Your piece moves back 3 squares.");
        } catch (Exception e) {
            throw new RuntimeException("Could not create SurpriseDialog", e);
        }
    }

    private static JPanel createPodiumPanel() {
        try {
            Class<?> themesCls = Class.forName("View.Themes");
            Method defaultTheme = themesCls.getDeclaredMethod("defaultTheme");
            defaultTheme.setAccessible(true);
            Object theme = defaultTheme.invoke(null);

            Class<?> worldThemeCls = Class.forName("View.WorldTheme");
            Class<?> podiumCls = Class.forName("View.PodiumPanel");
            Constructor<?> ctor = podiumCls.getDeclaredConstructor(
                    String[].class, String[].class, String.class, String.class,
                    String.class, worldThemeCls);
            ctor.setAccessible(true);
            return (JPanel) ctor.newInstance(
                    new String[]{"Alice", "Bob", "Cara", "Dan"},
                    new String[]{"Blue", "Red", "Green", "Yellow"},
                    "Hard", "00:08:42", "Saved to history.", theme);
        } catch (Exception e) {
            throw new RuntimeException("Could not create PodiumPanel", e);
        }
    }

    private static void stopPodiumTimer(JPanel podium) {
        try {
            Field f = podium.getClass().getDeclaredField("timer");
            f.setAccessible(true);
            Timer timer = (Timer) f.get(podium);
            if (timer != null) {
                timer.stop();
            }
        } catch (Exception ignored) {
        }
    }

    private static void measure(String actionName, Runnable action) {
        long start = System.nanoTime();
        action.run();
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        measuredCount++;
        System.out.printf("  %-48s : %7.2f ms%n", actionName, elapsedMs);
        if (elapsedMs >= MAX_RESPONSE_MS) {
            throw new AssertionError(String.format(
                    "%s exceeded %.0f ms limit (took %.2f ms)",
                    actionName, MAX_RESPONSE_MS, elapsedMs));
        }
    }

    private static void paintOffscreen(Component component, int width, int height) {
        component.setSize(width, height);
        layoutTree(component);
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        component.paint(g);
        g.dispose();
    }

    private static void layoutTree(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                layoutTree(child);
            }
        }
    }

    private static void cleanup(GameScreen screen) {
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
            Method stop3d = GameScreen.class.getDeclaredMethod("stopBoard3D");
            stop3d.setAccessible(true);
            stop3d.invoke(screen);
        } catch (Exception ignored) {
        }
        try {
            Method cleanup = GameScreen.class.getDeclaredMethod("cleanupObservers");
            cleanup.setAccessible(true);
            cleanup.invoke(screen);
        } catch (Exception ignored) {
        }
    }

    private static void deleteTree(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted((a, b) -> b.compareTo(a)).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }
}
