package Controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/**
 * Command design pattern - the Invoker. It runs the commands and keeps the ones that really
 * changed the game, so there is a log of the game and the last action can be taken back.
 * It does not know what a command does, only that it can execute and undo.
 */
public final class CommandInvoker {
    private final Deque<GameCommand> done = new ArrayDeque<>();
    private final List<String> log = new ArrayList<>();
    private final List<String> times = new ArrayList<>();      // game clock at each line of the log
    private Supplier<String> clock = () -> "00:00:00";         // the game clock, set by the controller

    /** Runs the command; a command that is refused is not kept. */
    public boolean execute(GameCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Command is required");
        }
        if (!command.execute()) {
            return false;
        }
        done.push(command);
        record(command.getDescription());
        return true;
    }

    public boolean canUndo() {
        return !done.isEmpty();
    }

    /** Takes back the last executed command. */
    public boolean undoLast() {
        if (done.isEmpty()) {
            return false;
        }
        GameCommand last = done.pop();
        boolean undone = last.undo();
        if (undone) {
            record("Undo: " + last.getDescription());
        }
        return undone;
    }

    /** Number of commands that can still be undone. */
    public int size() {
        return done.size();
    }

    /** Text lines of everything that was done and undone, oldest first. */
    public List<String> getLog() {
        return new ArrayList<>(log);
    }

    /** The clock that gives the time written next to every action of the log. */
    public void setClock(Supplier<String> clock) {
        this.clock = clock;
    }

    /** The lines of the log with the game-clock time of each one ("HH:mm:ss  text"), oldest first. */
    public List<String> getTimedLog() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < log.size(); i++) {
            lines.add(times.get(i) + "  " + log.get(i));
        }
        return lines;
    }

    private void record(String line) {
        log.add(line);
        times.add(clock.get());
    }

    public void clear() {
        done.clear();
        log.clear();
        times.clear();
    }
}
