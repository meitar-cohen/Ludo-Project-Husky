import java.awt.Point;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import Controller.GameController;
import Controller.MovementController;
import Enums.SquareType;
import Enums.Stage;
import Model.Game;
import Model.Piece;
import View.BoardPanel;
import View.GameScreen;

/**
 * Command pattern used in the game: the last plain move can be taken back (the "Undo move" button)
 * until the next roll starts, and the log of the actions is the one of the invoker. A move that
 * captured a piece, or any other action, cannot be taken back. The controller restores the pieces,
 * the turn and the roll (steps, last die, sixes in a row and the lost-turn penalties).
 */
public final class UndoMoveCheck {
    private UndoMoveCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Object field(Object source, String name) throws Exception {
        Field f = source.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(source);
    }

    private static Game newGame(int players) {
        String[] names = {"A", "B", "C"};
        String[] colors = {"Red", "Blue", "Green"};
        return new Game(TestPlayers.of(java.util.Arrays.copyOf(names, players),
                java.util.Arrays.copyOf(colors, players)), "Easy");
    }

    private static void place(Game game, int player, int piece, int steps) {
        game.getPlayer(player).getPiece(piece).setOnBoard(true);
        game.getPlayer(player).getPiece(piece).setSteps(steps);
        game.setPiecesInCastle(player, game.getPiecesInCastle(player) - 1);
    }

    // ------------------------------------------------------------------ the controller
    private static void controllerRules() throws Exception {
        // a plain move, the turn passes on, and the move is taken back
        Game game = newGame(3);
        GameController controller = TestPlayers.controllerFor(game, new MovementController(game));
        place(game, 0, 0, 3);
        game.setStage(Stage.MOVE);
        game.setPendingSteps(4);
        game.setLastStepDie(4);
        game.setConsecutiveSixes(1);
        game.markSkipNextTurn(1);                       // B loses the next turn
        check(!controller.canUndoLastMove(), "nothing to undo before a move");
        check(!controller.undoLastMove(), "undo does nothing before a move");
        controller.startGameClock();
        Thread.sleep(2100);                             // the action is written at about 2 s of the game
        check(controller.movePiece(0, 7, 52), "the move runs");
        controller.markLastMoveUndoable();
        check(!controller.canUndoLastMove(), "not while the move is still going on (stage is not ROLL)");
        controller.getTurnController().passTurn();      // B's penalty is used up, C plays
        check(game.getCurrentPlayer() == 2 && !game.isSkipNextTurnPending(1), "the turn went on to C");
        check(controller.canUndoLastMove(), "the move can be taken back before the next roll");
        check(controller.undoLastMove(), "undo runs");
        Piece piece = game.getPlayer(0).getPiece(0);
        check(piece.getSteps() == 3 && piece.isOnBoard(), "the piece is back");
        check(game.getCurrentPlayer() == 0 && game.getStage() == Stage.MOVE, "A is to choose a piece again");
        check(game.getPendingSteps() == 4 && game.getLastStepDie() == 4 && game.getConsecutiveSixes() == 1,
                "the roll is as it was");
        check(game.isSkipNextTurnPending(1), "B's lost turn is back");
        check(controller.getActionLog().size() == 2 && controller.getActionLog().get(1).startsWith("Undo: "),
                "the log shows the move and the undo");
        check(!controller.canUndoLastMove() && !controller.undoLastMove(), "only once");
        java.util.List<String> timed = controller.getTimedActionLog();
        check(timed.size() == 2 && timed.get(0).matches("00:00:0[2-4]  .+")
                && timed.get(1).matches("00:00:0[2-4]  Undo: .+"),
                "every line of the log has the time on the game clock: " + timed);
        System.out.println("PASS - a plain move is taken back with the whole turn state");

        // after a 6 the same player rolls again, and the sixes in a row come back too
        Game six = newGame(2);
        GameController sixController = TestPlayers.controllerFor(six, new MovementController(six));
        place(six, 0, 0, 10);
        six.setStage(Stage.MOVE);
        six.setPendingSteps(6);
        six.setLastStepDie(6);
        six.setConsecutiveSixes(2);
        check(sixController.movePiece(0, 16, 52), "the move runs");
        sixController.getTurnController().grantExtraTurn();
        sixController.markLastMoveUndoable();
        check(sixController.canUndoLastMove() && sixController.undoLastMove(), "undo after a 6");
        check(six.getConsecutiveSixes() == 2 && six.getLastStepDie() == 6 && six.getCurrentPlayer() == 0
                && six.getPlayer(0).getPiece(0).getSteps() == 10, "the sixes and the piece are back");
        System.out.println("PASS - undo after a 6");

        // the chance ends: a new roll, a new action, a move that was not marked
        Game ends = newGame(2);
        GameController endsController = TestPlayers.controllerFor(ends, new MovementController(ends));
        place(ends, 0, 0, 3);
        ends.setStage(Stage.MOVE);
        ends.setPendingSteps(2);
        check(endsController.movePiece(0, 5, 52), "move");
        endsController.getTurnController().passTurn();
        check(!endsController.canUndoLastMove(), "a move that the screen did not mark cannot be taken back");
        endsController.markLastMoveUndoable();
        endsController.forgetUndo();
        check(!endsController.canUndoLastMove(), "after forgetUndo (a new roll) there is nothing to undo");
        endsController.markLastMoveUndoable();
        ends.setStage(Stage.MOVE);
        endsController.movePiece(0, 6, 52);
        ends.setStage(Stage.ROLL);
        check(!endsController.canUndoLastMove(), "a new action ends the chance to undo the one before");
        System.out.println("PASS - when the undo is not possible");
    }

    // ------------------------------------------------------------------ the screen
    private static GameScreen screen(Game[] game, Object[] sidebar, int aSteps, Throwable[] error) throws Exception {
        GameScreen[] view = new GameScreen[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                view[0] = new GameScreen(TestPlayers.gameController(
                        new String[]{"A", "B"}, new String[]{"Red", "Blue"}, "Easy"), "Easy");
                game[0] = (Game) field(field(view[0], "turns"), "game");
                sidebar[0] = field(view[0], "sidebar");
                BoardPanel board = (BoardPanel) field(view[0], "board");
                board.setActivePlayerColor("Red");
                check(board.placeActivePieceOnStart(0), "setup piece");
                GameController turns = (GameController) field(board, "turns");
                turns.removeSpecialSquares(SquareType.QUESTION, SquareType.SURPRISE);
                game[0].selectPiece(0);
                game[0].getSelectedPiece().setOnBoard(true);
                game[0].setPiecesInCastle(3);
                game[0].getSelectedPiece().setSteps(aSteps);
                game[0].setLastStepDie(4);
                game[0].setPendingSteps(4);
                game[0].setStage(Stage.MOVE);
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("screen setup", error[0]);
        return view[0];
    }

    private static void click(GameScreen view, Throwable[] error) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                Method click = GameScreen.class.getDeclaredMethod("onBoardPieceClicked", int.class);
                click.setAccessible(true);
                click.invoke(view, 0);
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("click", error[0]);
    }

    private static void screenRules() throws Exception {
        Game[] game = new Game[1];
        Object[] sidebar = new Object[1];
        Throwable[] error = {null};
        GameScreen view = screen(game, sidebar, 3, error);
        click(view, error);
        Thread.sleep(220L * 4 + 900);
        SwingUtilities.invokeAndWait(() -> {
            try {
                JButton undo = (JButton) field(sidebar[0], "undoButton");
                check(game[0].getCurrentPlayer() == 1 && game[0].getStage() == Stage.ROLL,
                        "screen: the turn passed to B");
                check(undo.isEnabled(), "screen: the Undo move button is on after a plain move");
                check(game[0].getPlayer(0).getPiece(0).getSteps() == 7, "screen: the piece moved 4 squares");
                undo.doClick();
                JButton roll = (JButton) field(sidebar[0], "rollButton");
                check(game[0].getCurrentPlayer() == 0 && game[0].getStage() == Stage.MOVE
                        && game[0].getPlayer(0).getPiece(0).getSteps() == 3, "screen: the move was taken back");
                check(!undo.isEnabled() && !roll.isEnabled() && "Select Your Piece".equals(roll.getText()),
                        "screen: A selects a piece again, the Undo button is off");
                String status = ((JTextArea) field(sidebar[0], "statusArea")).getText();
                check(status.contains("taken back"), "screen: the message tells that the move was taken back");
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("undo on the screen", error[0]);

        // the same player moves again, and the next roll ends the chance to undo
        click(view, error);
        Thread.sleep(220L * 4 + 900);
        SwingUtilities.invokeAndWait(() -> {
            try {
                JButton undo = (JButton) field(sidebar[0], "undoButton");
                check(undo.isEnabled(), "screen: the button is on again after the new move");
                Method onRoll = GameScreen.class.getDeclaredMethod("onRoll");
                onRoll.setAccessible(true);
                onRoll.invoke(view);
                check(!undo.isEnabled(), "screen: a new roll ends the chance to undo");
                ((Timer) field(view, "gameTimer")).stop();
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("roll after the move", error[0]);
        System.out.println("PASS - the Undo move button on the screen");

        // a move that captures a piece cannot be taken back
        Game[] game2 = new Game[1];
        Object[] sidebar2 = new Object[1];
        GameScreen view2 = screen(game2, sidebar2, 3, error);
        SwingUtilities.invokeAndWait(() -> {
            try {
                GameController turns = (GameController) field(view2, "turns");
                // the star squares are placed at random: take them away, otherwise A can land on a
                // protected square, where no capture is possible, and the setup finds no target
                turns.removeSpecialSquares(SquareType.STAR);
                Piece victim = game2[0].getPlayer(1).getPiece(0);
                victim.setOnBoard(true);
                game2[0].setPiecesInCastle(1, 3);
                Point target = null;
                for (int s = 1; s < 52 && target == null; s++) {
                    victim.setSteps(s);
                    Point at = turns.getPieceBoardPosition(1, 0);
                    game2[0].getPlayer(0).getPiece(0).setSteps(7);
                    if (at != null && at.equals(turns.getPieceBoardPosition(0, 0)) && !turns.isProtectedSquare(at)) {
                        target = at;
                    }
                }
                game2[0].getPlayer(0).getPiece(0).setSteps(3);
                check(target != null, "setup: a square where B can be captured");
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("capture setup", error[0]);
        click(view2, error);
        Thread.sleep(220L * 4 + 3500);
        SwingUtilities.invokeAndWait(() -> {
            try {
                JButton undo = (JButton) field(sidebar2[0], "undoButton");
                check(game2[0].getPlayer(1).getPiece(0).getState() != Enums.PieceState.BOARD,
                        "screen: the piece of B was captured");
                check(!undo.isEnabled(), "screen: a move with a capture cannot be taken back");
                ((Timer) field(view2, "gameTimer")).stop();
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) throw new AssertionError("capture", error[0]);
        System.out.println("PASS - a move with a capture cannot be taken back");
    }

    public static void main(String[] args) throws Exception {
        controllerRules();
        screenRules();
        System.out.println("All undo move checks passed.");
        System.exit(0);
    }
}
