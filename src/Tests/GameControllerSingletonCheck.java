package Tests;

import java.awt.Point;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import Controller.CaptureListener;
import Controller.GameCommand;
import Controller.GameController;
import Controller.TurnController;
import Enums.SquareType;

/**
 * Singleton design pattern: there is exactly one central controller for the whole life of the
 * program. It is created once, never replaced, and nothing outside the class can create another.
 * A new game resets the one controller completely.
 */
public final class GameControllerSingletonCheck {
    private GameControllerSingletonCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final String[] TWO = {"Ann", "Bob"}, TWO_COLORS = {"Green", "Red"};
    private static final String[] THREE = {"Cy", "Dan", "Eve"}, THREE_COLORS = {"Green", "Blue", "Red"};

    public static void main(String[] args) throws Exception {
        // nobody can create a second controller: the only constructor is private
        Constructor<?>[] constructors = GameController.class.getDeclaredConstructors();
        check(constructors.length == 1 && Modifier.isPrivate(constructors[0].getModifiers()),
                "one private constructor");
        // and there is no other way to get a controller than getInstance and createNewGame
        Set<String> factories = new HashSet<>();
        for (Method method : GameController.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers())
                    && GameController.class.isAssignableFrom(method.getReturnType())) {
                factories.add(method.getName());
            }
        }
        check(factories.equals(Set.of("getInstance", "createNewGame")), "only these two give a controller: " + factories);
        System.out.println("PASS - private constructor, no other way to get a controller");

        // the instance is created by the first call and is always the same object
        GameController first = GameController.getInstance();
        check(first != null && first == GameController.getInstance(), "getInstance always returns the same object");
        check(!first.hasGame(), "no game has been started yet");
        System.out.println("PASS - getInstance creates the one instance");

        // starting a game does not make a new controller
        GameController viaNewGame = GameController.createNewGame(TWO, TWO_COLORS, "Easy");
        check(viaNewGame == first && GameController.getInstance() == first, "createNewGame returns the same controller");
        check(first.hasGame() && first.getPlayerCount() == 2 && "Easy".equals(first.getDifficulty()), "it holds the new game");
        GameController again = GameController.createNewGame(THREE, THREE_COLORS, "Medium");
        check(again == first, "a second game is the same controller");
        check(first.getPlayerCount() == 3 && "Medium".equals(first.getDifficulty()), "it holds the latest game");
        System.out.println("PASS - a new game does not replace the controller");

        // a bad setup does not touch the running game
        boolean rejected = false;
        try {
            GameController.createNewGame(new String[]{"Ann", "Ann"}, TWO_COLORS, "Easy");
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected && GameController.getInstance() == first && first.getPlayerCount() == 3,
                "a bad setup leaves the running game alone");
        System.out.println("PASS - a bad setup leaves the running game alone");

        // the new game starts clean: nothing of the old one is left
        TurnController oldTurns = first.getTurnController();
        first.startGameClock();
        Thread.sleep(1100);
        check(!"00:00:00".equals(first.getElapsedTime()), "the clock of the old game ran");
        first.addSpecialSquare(new Point(2, 2), SquareType.STAR, java.awt.Color.YELLOW, 0);
        check(first.hasSpecialSquare(new Point(2, 2)), "the old board has the square");
        first.getCommandInvoker().execute(new GameCommand() {
            @Override public boolean execute() { return true; }
            @Override public boolean undo() { return true; }
            @Override public String getDescription() { return "something happened"; }
        });
        check(first.getActionLog().size() == 1, "the old game has a log");
        AtomicInteger heard = new AtomicInteger();
        first.addObserver(event -> heard.incrementAndGet());
        first.addCaptureListener((CaptureListener) event -> heard.incrementAndGet());
        first.notifyObservers("check");
        check(heard.get() == 1, "the observer works in the old game");

        GameController fresh = GameController.createNewGame(TWO, TWO_COLORS, "Hard");
        check(fresh == first, "still the same controller");
        check("00:00:00".equals(first.getElapsedTime()), "the clock starts again from zero");
        check(!first.hasSpecialSquare(new Point(2, 2)) && first.getSpecialSquarePositions().isEmpty(),
                "the board of the new game has no squares of the old one");
        check(first.getActionLog().isEmpty(), "the log is empty");
        check(first.getTurnController() != oldTurns && first.getCurrentPlayerIndex() == 0, "new turn controller, first player");
        first.notifyObservers("check");
        Field listeners = GameController.class.getDeclaredField("captureListeners");
        listeners.setAccessible(true);
        check(heard.get() == 1 && ((List<?>) listeners.get(first)).isEmpty(), "the old observers were forgotten");
        check(first.getPlayerCount() == 2 && "Hard".equals(first.getDifficulty()), "the setup of the new game");
        System.out.println("PASS - a new game starts clean in the same controller");

        // many games in a row, always the same controller, always the latest game
        for (int i = 0; i < 200; i++) {
            boolean three = i % 2 == 0;
            GameController c = GameController.createNewGame(three ? THREE : TWO, three ? THREE_COLORS : TWO_COLORS,
                    i % 3 == 0 ? "Easy" : "Hard");
            check(c == first && c.getPlayerCount() == (three ? 3 : 2), "game " + i);
        }
        System.out.println("PASS - 200 games in a row, one controller");

        // many threads start games at once: never a second controller, never an error
        int threads = 8;
        List<GameController> seen = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        CountDownLatch go = new CountDownLatch(1), done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            new Thread(() -> {
                try {
                    go.await();
                    for (int i = 0; i < 25; i++) {
                        GameController c = GameController.createNewGame(TWO, TWO_COLORS, "Easy");
                        synchronized (seen) {
                            seen.add(c);
                        }
                        GameController.getInstance();
                    }
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                } finally {
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        check(errors.isEmpty(), "no thread failed: " + errors);
        check(seen.size() == threads * 25 && new HashSet<>(seen).size() == 1 && seen.get(0) == first,
                "all the threads got the same controller");
        System.out.println("PASS - threads starting games at once get one controller");
        System.out.println("All game controller singleton checks passed.");
    }
}
