package Tests;

import Controller.GameController;
import Controller.MovementController;
import Enums.SquareType;
import Enums.Stage;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.SurpriseEngine;
import View.BoardPanel;
import View.GameScreen;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Window;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** בדיקת אינטגרציה לדרישה 3.2.3.3.7: אין שרשרת אירועי שאלה או הפתעה. */
public final class SpecialSquareActivationCheck {
    private SpecialSquareActivationCheck() { }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Object field(Object object, String name) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(object);
    }

    private static void invoke(Object object, String name, Class<?>[] types,
            Object... args) throws Exception {
        Method m = object.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(object, args);
    }

    private static JButton button(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton b && text.equals(b.getText())) return b;
            if (c instanceof Container child) {
                JButton found = button(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    // נקבע הגרלה של חזרה שלוש משבצות בלי לשנות את מנגנון ההגרלה בייצור.
    private static void forceBackThree(GameController controller) throws Exception {
        SurpriseEngine engine = (SurpriseEngine) field(controller.getSurpriseController(), "engine");
        Random random = (Random) field(engine, "random");
        long seed = 0;
        while (true) {
            int roll = new Random(seed).nextInt(100);
            if (roll >= 30 && roll < 60) break;
            seed++;
        }
        random.setSeed(seed);
    }

    private static void scenario(SquareType from, SquareType to) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeLater(() -> {
            GameScreen screen = null;
            Timer monitor = null;
            try {
                Game game = new Game(new Player[]{new Player("A", "Green"),
                        new Player("B", "Blue")}, "Easy");
                GameController controller = TestPlayers.controllerFor(game, new MovementController(game));
                Piece piece = game.getPlayer(0).getPiece(0);
                int start = from == SquareType.QUESTION ? 8 : 12;
                int target = 9;
                piece.setOnBoard(true);
                piece.setSteps(start);
                game.selectPiece(0);
                game.setLastStepDie(2);
                game.setStage(Stage.BUSY);
                screen = new GameScreen(controller, "Easy");
                BoardPanel board = (BoardPanel) field(screen, "board");
                invoke(board, "setStepDelay", new Class<?>[]{int.class}, 20);
                Point origin = controller.getPieceBoardPosition(0, 0);
                piece.setSteps(target);
                Point destination = controller.getPieceBoardPosition(0, 0);
                piece.setSteps(start);
                board.syncFromModel();
                controller.removeSpecialSquares(SquareType.QUESTION, SquareType.SURPRISE);
                controller.addSpecialSquare(origin, from, null, 0, from == SquareType.QUESTION ? "easy" : null);
                controller.addSpecialSquare(destination, to, null, 0, to == SquareType.QUESTION ? "easy" : null);
                check(from.name().equals(board.getSquareEventAtStep(0, start)), "Incorrect origin fixture");
                check(to.name().equals(board.getSquareEventAtStep(0, target)), "Incorrect target fixture");
                if (from == SquareType.SURPRISE) forceBackThree(controller);

                GameScreen testedScreen = screen;
                Set<JDialog> dialogs = Collections.newSetFromMap(new IdentityHashMap<>());
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
                monitor = new Timer(30, null);
                Timer polling = monitor;
                polling.addActionListener(e -> {
                    try {
                        for (Window w : Window.getWindows()) {
                            if (!(w instanceof JDialog dialog) || !dialog.isShowing()) continue;
                            if (!dialogs.add(dialog)) continue;
                            check(dialogs.size() == 1, "A second event dialog was opened");
                            if (from == SquareType.QUESTION) {
                                check("Ludo - Question Challenge".equals(dialog.getTitle()), "Expected question dialog");
                                Object[] answers = (Object[]) field(dialog, "answerButtons");
                                ((JButton) answers[controller.getCorrectQuestionAnswerIndex()]).doClick(0);
                                button(dialog, "Check answer").doClick(0);
                                button(dialog, "Continue").doClick(0);
                            } else {
                                check("Ludo - Surprise".equals(dialog.getTitle()), "Expected surprise dialog");
                                button(dialog, "CONTINUE GAME").doClick(0);
                            }
                        }
                        if (game.getCurrentPlayer() == 1 && game.getStage() == Stage.ROLL) {
                            check(dialogs.size() == 1, "Expected exactly one event dialog");
                            check(piece.getSteps() == target, "Piece did not stop on the second special square");
                            System.out.println("PASS - " + from + " -> " + to + ": one event, correct landing, next turn");
                            polling.stop();
                            ((Timer) field(testedScreen, "gameTimer")).stop();
                            invoke(testedScreen, "cleanupObservers", new Class<?>[0]);
                            finished.countDown();
                        } else {
                            check(System.nanoTime() < deadline, "Turn did not finish");
                        }
                    } catch (Throwable t) {
                        failure.compareAndSet(null, t);
                        polling.stop();
                        for (Window w : Window.getWindows()) if (w instanceof JDialog) w.dispose();
                        try {
                            ((Timer) field(testedScreen, "gameTimer")).stop();
                            invoke(testedScreen, "cleanupObservers", new Class<?>[0]);
                        } catch (Exception ignored) { }
                        finished.countDown();
                    }
                });
                polling.start();
                // מתחילים בשלב הפעלת המשבצת לאחר נחיתה; משתמשים בזרימת התצוגה האמיתית.
                invoke(screen, "activateSquare", new Class<?>[]{int.class}, 0);
            } catch (Throwable t) {
                failure.compareAndSet(null, t);
                if (monitor != null) monitor.stop();
                if (screen != null) {
                    try {
                        ((Timer) field(screen, "gameTimer")).stop();
                        invoke(screen, "cleanupObservers", new Class<?>[0]);
                    } catch (Exception ignored) { }
                }
                finished.countDown();
            }
        });
        check(finished.await(12, TimeUnit.SECONDS), "Timed out waiting for Swing flow");
        if (failure.get() != null) throw new AssertionError(from + " -> " + to, failure.get());
    }

    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("SKIP - Swing display is not available");
            return;
        }
        for (SquareType from : new SquareType[]{SquareType.QUESTION, SquareType.SURPRISE}) {
            for (SquareType to : new SquareType[]{SquareType.QUESTION, SquareType.SURPRISE}) {
                scenario(from, to);
            }
        }
        System.out.println("All non-recursive special square checks passed.");
    }
}
