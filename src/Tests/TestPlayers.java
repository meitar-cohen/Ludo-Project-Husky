package Tests;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import Controller.GameController;
import Controller.HistoryController;
import Controller.MovementController;
import Model.Game;
import Model.Player;

final class TestPlayers {
    private TestPlayers() {
    }

    static Player[] of(String[] names, String[] colors) {
        Player[] players = new Player[names.length];
        for (int i = 0; i < names.length; i++) {
            players[i] = new Player(names[i], colors[i]);
        }
        return players;
    }

    static GameController gameController(
            String[] names, String[] colors, String difficulty) {
        return GameController.createNewGame(names, colors, difficulty);
    }

    /**
     * A separate controller over a model the test built. The real controller is a Singleton with a
     * private constructor, so the tests reach the private constructor and the private start method
     * through reflection; the instance of the program (getInstance) is not touched.
     */
    static GameController controllerFor(Game game, MovementController movement) {
        try {
            Constructor<GameController> constructor = GameController.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            GameController controller = constructor.newInstance();
            Method start = GameController.class.getDeclaredMethod("startGame", Game.class, MovementController.class);
            start.setAccessible(true);
            start.invoke(controller, game, movement);
            return controller;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create a test controller", e);
        }
    }

    /**
     * A separate history manager over another file (a temporary file in the tests), so the tests
     * never touch the real history. The real one is a Singleton with a private constructor, so the
     * tests reach it through reflection; the instance of the program (getInstance) is not touched.
     */
    static HistoryController historyFor(File file) {
        try {
            Constructor<HistoryController> constructor = HistoryController.class.getDeclaredConstructor(File.class);
            constructor.setAccessible(true);
            return constructor.newInstance(file);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create a test history manager", e);
        }
    }

    static GameController gameControllerForBoard(
            String difficulty, String[] colors) {
        return gameController(colors, colors, difficulty);
    }
}
