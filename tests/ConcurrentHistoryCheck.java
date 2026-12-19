import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;

import Controller.GameController;
import Controller.HistoryController;
import Controller.MovementController;
import Model.Game;
import Model.GameRecord;
import Model.Player;

/**
 * Several copies of the game may finish games at the same moment (the JAR can be started many
 * times, and the checker may try to break the game with race conditions). This check hammers one
 * history file from many threads and from many separate Java processes at once, and from a process
 * that holds the file: no game may get the same id as another, no row may be lost or torn, the
 * header must be written once, and a file that stays busy must give an error message, not a hang.
 *
 * <p>The same class is also the child process: {@code child <file> <games> <tag>} saves games,
 * {@code hold <file> <millis>} holds the lock of the history file.
 */
public final class ConcurrentHistoryCheck {
    private ConcurrentHistoryCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** Finishes one small game and saves it; returns the error message or null. */
    private static String saveGame(HistoryController history, String first, String second) {
        Game game = new Game(new Player[]{new Player(first, "Green"), new Player(second, "Red")}, "Easy");
        GameController controller = TestPlayers.controllerFor(game, new MovementController(game));
        controller.startGameClock();
        return history.saveFinishedGame(game, controller);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) {
            runChild(new File(args[1]), Integer.parseInt(args[2]), args[3]);
            return;
        }
        if (args.length > 0 && args[0].equals("hold")) {
            runHolder(new File(args[1]), Long.parseLong(args[2]));
            return;
        }

        File folder = Files.createTempDirectory("ludo-concurrent-history-").toFile();
        try {
            threads(new File(folder, "threads.csv"));
            processes(new File(folder, "processes.csv"));
            busyFile(new File(folder, "busy.csv"));
        } finally {
            for (File file : folder.listFiles()) file.delete();
            folder.delete();
        }
        System.out.println("All concurrent history checks passed.");
        System.exit(0);
    }

    // ------------------------------------------------------------------ threads of one program

    private static void threads(File file) throws Exception {
        // two managers over the same file, and four threads on each, all saving at once
        HistoryController one = TestPlayers.historyFor(file), two = TestPlayers.historyFor(file);
        int threads = 8, games = 10;
        List<String> errors = new ArrayList<>();
        CountDownLatch go = new CountDownLatch(1), done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            int id = t;
            HistoryController history = t % 2 == 0 ? one : two;
            new Thread(() -> {
                try {
                    go.await();
                    for (int g = 0; g < games; g++) {
                        String error = saveGame(history, "T" + id + "-" + g, "x");
                        if (error != null) {
                            synchronized (errors) {
                                errors.add(error);
                            }
                        }
                    }
                } catch (Exception e) {
                    synchronized (errors) {
                        errors.add(e.toString());
                    }
                } finally {
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        check(errors.isEmpty(), "no thread got an error: " + errors);
        verify(file, threads * games, "T");
        System.out.println("PASS - " + threads + " threads, two managers, one file: " + threads * games
                + " games, unique ids, no lost or torn row");
    }

    // ------------------------------------------------------------------ separate copies of the game

    private static void processes(File file) throws Exception {
        int copies = 5, games = 8;
        List<Process> running = new ArrayList<>();
        // all the copies start at the same time on a history file that does not exist yet
        for (int c = 0; c < copies; c++) {
            running.add(new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
                    "ConcurrentHistoryCheck", "child", file.getPath(), String.valueOf(games), "P" + c)
                    .redirectErrorStream(true).start());
        }
        for (Process process : running) {
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            check(process.waitFor() == 0, "a copy of the game failed: " + output);
        }
        verify(file, copies * games, "P");
        System.out.println("PASS - " + copies + " copies of the game at once: " + copies * games
                + " games, unique ids, header once, no lost or torn row");
    }

    // ------------------------------------------------------------------ a file that stays busy

    private static void busyFile(File file) throws Exception {
        HistoryController history = TestPlayers.historyFor(file);
        check(saveGame(history, "Before", "x") == null, "the first game is saved");
        Process holder = new ProcessBuilder(java(), "-cp", System.getProperty("java.class.path"),
                "ConcurrentHistoryCheck", "hold", file.getPath(), "9000").redirectErrorStream(true).start();
        BufferedReader out = new BufferedReader(new InputStreamReader(holder.getInputStream(), StandardCharsets.UTF_8));
        check(waitForLocked(out), "another copy holds the history file");
        long start = System.nanoTime();
        String error = saveGame(history, "Busy", "x");
        double seconds = (System.nanoTime() - start) / 1e9;
        check(error != null && error.contains("could not be saved"), "a busy file gives an error message: " + error);
        check(seconds < 12, "the wait is limited, not a hang: " + seconds);
        check(history.readGames().size() == 1, "nothing was written while the file was busy");
        holder.destroy();
        holder.waitFor();
        check(saveGame(history, "After", "x") == null, "the next game is saved as soon as the file is free");
        check(history.readGames().size() == 2, "two games in the file");
        System.out.println("PASS - a busy file gives an error message after a short wait, and works again when free");
    }

    // ------------------------------------------------------------------ the file after the storm

    private static void verify(File file, int expected, String prefix) throws Exception {
        HistoryController history = TestPlayers.historyFor(file);
        List<GameRecord> games = history.readGames();
        check(history.getSkippedRows() == 0, "no torn or broken row (" + history.getSkippedRows() + " skipped)");
        check(games.size() == expected, "every game is in the file: " + games.size() + " of " + expected);
        Set<Integer> ids = new HashSet<>();
        Set<String> winners = new HashSet<>();
        for (GameRecord game : games) {
            ids.add(game.getGameId());
            winners.add(game.getWinner());
        }
        check(ids.size() == expected, "no two games share an id");
        for (int id = 1; id <= expected; id++) {
            check(ids.contains(id), "the ids are 1.." + expected + ", missing " + id);
        }
        check(winners.size() == expected, "every game is there once");
        int headers = 0;
        for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            if (line.replace("﻿", "").toLowerCase().startsWith("gameid")) headers++;
        }
        check(headers == 1, "the header is written once, not " + headers);
    }

    // ------------------------------------------------------------------ the child processes

    private static void runChild(File file, int games, String tag) {
        HistoryController history = TestPlayers.historyFor(file);
        for (int g = 0; g < games; g++) {
            String error = saveGame(history, tag + "-" + g, "x");
            if (error != null) {
                System.out.println(error);
                System.exit(1);
            }
        }
        System.exit(0);
    }

    private static void runHolder(File file, long millis) throws Exception {
        // holds the file with the real locking code of the program (a private method: reflection)
        HistoryController history = TestPlayers.historyFor(file);
        java.lang.reflect.Method lock = HistoryController.class.getDeclaredMethod("withFileLock", boolean.class, Callable.class);
        lock.setAccessible(true);
        lock.invoke(history, true, (Callable<Object>) () -> {
            System.out.println("LOCKED");
            System.out.flush();
            Thread.sleep(millis);
            return null;
        });
        System.exit(0);
    }

    private static String java() {
        return System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
    }

    /**
     * Waits for the "LOCKED" line of the holding copy. The JVM can print notes before it (for
     * example "Picked up JAVA_TOOL_OPTIONS" when that variable is set on the computer), and the
     * holder's error output is merged into its output, so those lines are skipped.
     */
    private static boolean waitForLocked(BufferedReader out) throws IOException {
        String line;
        while ((line = out.readLine()) != null) {
            if (line.trim().equals("LOCKED")) {
                return true;
            }
        }
        return false;
    }
}
