import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;
import javax.swing.JButton;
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
 * SRS 3.2.4.3.2 - a piece moves to the next path when it passes over OR stops on an arrow
 * of its own colour. The arrows are 7 squares before the colour's corner:
 * Medium: outer ring (arrow at step 57) -> inner path (52).
 * Hard:   outer ring (arrow at step 65) -> middle ring (64, arrow at step 63) -> inner path (52).
 * Stopping on the arrow puts the piece on the first square of the next path;
 * each step that is left is then taken on the next path.
 * SRS 3.2.5.3.3: when an opponent's Double Block stands on that first square, the piece cannot enter:
 * it stops on its arrow, and goes through it with its next move once the block is gone.
 */
public class ArrowPassThroughCheck {

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static Object field(Object source, String name) throws Exception {
        Field f = source.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(source);
    }

    private static Game gameAt(String level, int step, int pendingSteps) {
        Game game = new Game(TestPlayers.of(new String[]{"A", "B"},
                new String[]{"Green", "Red"}), level);
        game.selectPiece(0);
        game.getSelectedPiece().setOnBoard(true);
        game.getSelectedPiece().setSteps(step);
        game.setPendingSteps(pendingSteps);
        game.setLastStepDie(5);
        game.setStage(Stage.MOVE);
        return game;
    }

    // 1. החוק בבקר: מעבר דרך החץ, עצירה עליו, ומקרים שבהם החץ לא חל
    private static void testControllerRule() {
        Game passing = gameAt("Medium", 54, 6);
        check(new MovementController(passing).findArrowOnMove(0, 57) == 57,
                "Medium: passing over the arrow is detected");
        Game landing = gameAt("Medium", 54, 3);
        check(new MovementController(landing).findArrowOnMove(0, 57) == 57,
                "Medium: stopping on the arrow is detected");
        Game shortMove = gameAt("Medium", 50, 4);
        check(new MovementController(shortMove).findArrowOnMove(0, 57) == -1,
                "Medium: a move that does not reach the arrow ignores it");
        Game easy = gameAt("Easy", 50, 12);
        check(new MovementController(easy).findArrowOnMove(0, 57) == -1,
                "Easy: there are no arrows between paths");
        Game inner = gameAt("Medium", 45, 6);
        inner.getSelectedPiece().setInInnerPath(true);
        check(new MovementController(inner).findArrowOnMove(0, 51) == -1,
                "Medium: the arrow on the inner path does not move the piece again");

        // Hard: outer arrow (65) -> middle path, middle arrow (63) -> inner path
        Game hard = gameAt("Hard", 63, 5);
        MovementController hardPieces = new MovementController(hard);
        check(hardPieces.findArrowOnMove(0, 65) == 65, "Hard: outer arrow detected");
        check(hardPieces.movePiece(0, 65, 72), "Hard: move to the outer arrow");
        check(hardPieces.enterNextPathFromArrow(0, BoardPanel.GREEN, BoardPanel.GREEN)
                && hard.getSelectedPiece().isInMiddlePath() && !hard.getSelectedPiece().isInInnerPath(),
                "Hard: the outer arrow leads to the middle path, not to the inner path");
        check(hardPieces.continueMoveAfterArrow(0, 3, 64) && hard.getSelectedPiece().getSteps() == 3,
                "Hard: the 3 steps that are left are taken on the middle path");

        Game middle = gameAt("Hard", 60, 5);
        middle.getSelectedPiece().setInMiddlePath(true);
        MovementController middlePieces = new MovementController(middle);
        check(middlePieces.findArrowOnMove(0, 63) == 63, "Hard: middle arrow detected");
        check(middlePieces.movePiece(0, 63, 64), "Hard: move to the middle arrow");
        check(middlePieces.enterNextPathFromArrow(0, BoardPanel.GREEN, BoardPanel.GREEN)
                && middle.getSelectedPiece().isInInnerPath() && !middle.getSelectedPiece().isInMiddlePath(),
                "Hard: the middle arrow leads to the inner path");
        check(middlePieces.continueMoveAfterArrow(0, 2, 52) && middle.getSelectedPiece().getSteps() == 2,
                "Hard: the 2 steps that are left are taken on the inner path");
        check(!middlePieces.enterNextPathFromArrow(0, BoardPanel.GREEN, BoardPanel.GREEN),
                "Hard: an arrow on the inner path does nothing");

        System.out.println("PASS - arrow rule in the controller");
    }

    // 2. חוק המהלך החוקי: מהלך שמגיע לחץ חוקי גם כשמספר הצעדים חורג מסוף הטבעת
    private static void testLegalMoveReachesArrow() {
        // 10 steps from step 55 would pass the end of the 64-square ring, but the arrow is reached
        Game game = gameAt("Medium", 55, 10);
        MovementController pieces = new MovementController(game);
        int[] sizes = {64, 64, 64, 64};
        int[] arrows = {57, -1, -1, -1};
        check(!pieces.hasAnyLegalMove(sizes),
                "without arrow information the move looks like it leaves the ring");
        check(pieces.hasAnyLegalMove(sizes, arrows),
                "a move that reaches the arrow is legal");
        // a move that stops short of the arrow, but is still on the ring, is legal too
        Game normal = gameAt("Medium", 30, 10);
        check(new MovementController(normal).hasAnyLegalMove(sizes, arrows),
                "a normal move on the ring is legal");
        System.out.println("PASS - a move that reaches the arrow is legal");
    }

    // 3. מיקום החצים והמסלולים על הלוח
    private static void testBoardArrowSteps() {
        BoardPanel medium = new BoardPanel(
                TestPlayers.gameControllerForBoard(
                        "Medium", new String[]{"Green", "Red"}));
        medium.setActivePlayerColor("Green");
        check(medium.placeActivePieceOnStart(0), "Medium: place piece");
        check(medium.getActiveRouteSize(0) == 64 && medium.getOwnArrowStep(0) == 57,
                "Medium: own arrow at step 57 of the 64 ring");
        check(medium.showActivePieceInInnerPath(0, 0)
                && medium.getActiveRouteSize(0) == 52 && medium.getOwnArrowStep(0) == -1,
                "Medium: inner path has 52 squares and no arrow to use");

        BoardPanel hard = new BoardPanel(
                TestPlayers.gameControllerForBoard(
                        "Hard", new String[]{"Green", "Red"}));
        hard.setActivePlayerColor("Green");
        check(hard.placeActivePieceOnStart(0), "Hard: place piece");
        check(hard.getActiveRouteSize(0) == 72 && hard.getOwnArrowStep(0) == 65,
                "Hard: own arrow at step 65 of the 72 ring");
        check(hard.showActivePieceInMiddlePath(0, 0)
                && hard.getActiveRouteSize(0) == 64 && hard.getOwnArrowStep(0) == 63,
                "Hard: middle path has 64 squares and its own arrow at step 63");
        check(hard.showActivePieceInInnerPath(0, 0)
                && !hard.isActivePieceInMiddlePath(0)
                && hard.getActiveRouteSize(0) == 52 && hard.getOwnArrowStep(0) == -1,
                "Hard: inner path has 52 squares and no arrow to use");

        BoardPanel easy = new BoardPanel(
                TestPlayers.gameControllerForBoard(
                        "Easy", new String[]{"Green", "Red"}));
        easy.setActivePlayerColor("Green");
        easy.placeActivePieceOnStart(0);
        check(!easy.showActivePieceInMiddlePath(0, 0), "Easy: there is no middle path");
        System.out.println("PASS - arrow positions on the board");
    }

    // 4. מסך המשחק: לחיצה על כלי שעובר את החץ או עוצר עליו
    private static void testScreen(String level, boolean startOnMiddle, int startStep,
                                   int pendingSteps, String expectedPath,
                                   int expectedStep) throws Exception {
        final GameScreen[] view = new GameScreen[1];
        final Game[] game = new Game[1];
        final BoardPanel[] board = new BoardPanel[1];
        final Throwable[] error = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                view[0] = new GameScreen(TestPlayers.gameController(
                        new String[]{"A", "B"}, new String[]{"Green", "Red"}, level), level);
                game[0] = (Game) field(field(view[0], "turns"), "game");
                board[0] = (BoardPanel) field(view[0], "board");
                board[0].setActivePlayerColor("Green");
                check(board[0].placeActivePieceOnStart(0), level + ": setup piece");
                removeEventSquares(board[0]);
                game[0].selectPiece(0);
                game[0].getSelectedPiece().setOnBoard(true);
                if (startOnMiddle) {
                    check(board[0].showActivePieceInMiddlePath(0, startStep),
                            level + ": setup middle path");
                    game[0].getSelectedPiece().setInMiddlePath(true);
                } else {
                    board[0].animatePiece(0, startStep, startStep, null);
                }
                game[0].getSelectedPiece().setSteps(startStep);
                game[0].setStage(Stage.MOVE);
                game[0].setLastStepDie(5);
                game[0].setPendingSteps(pendingSteps);
                Method click = GameScreen.class.getDeclaredMethod("onBoardPieceClicked", int.class);
                click.setAccessible(true);
                click.invoke(view[0], 0);
                check(game[0].getStage() == Stage.BUSY, level + ": move in progress");
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) {
            throw new AssertionError(level, error[0]);
        }
        Thread.sleep(220L * (pendingSteps + 4) + 800);
        SwingUtilities.invokeAndWait(() -> {
            try {
                String where = level + " " + (startOnMiddle ? "middle " : "outer ") + startStep
                        + " + " + pendingSteps;
                boolean inner = "inner".equals(expectedPath);
                boolean middle = "middle".equals(expectedPath);
                check(game[0].getPlayer(0).getPiece(0).isInInnerPath() == inner
                        && game[0].getPlayer(0).getPiece(0).isInMiddlePath() == middle,
                        where + ": the piece must be on the " + expectedPath + " path");
                check(game[0].getPlayer(0).getPiece(0).getSteps() == expectedStep,
                        where + ": model step " + game[0].getPlayer(0).getPiece(0).getSteps()
                                + " expected " + expectedStep);
                check(game[0].getCurrentPlayer() == 1, where + ": turn passed");
                board[0].setActivePlayerColor("Green");
                check(board[0].isActivePieceInInnerPath(0) == inner
                        && board[0].isActivePieceInMiddlePath(0) == middle
                        && board[0].getActivePieceStep() == expectedStep,
                        where + ": board shows the same position as the model");
                ((Timer) field(view[0], "gameTimer")).stop();
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) {
            throw new AssertionError(level, error[0]);
        }
        System.out.println("PASS - " + level + " screen: " + (startOnMiddle ? "middle " : "outer ")
                + startStep + " + " + pendingSteps + " steps -> " + expectedPath + " step " + expectedStep);
    }

    /** Question and surprise squares open dialogs; remove them so the move is deterministic. */
    private static void removeEventSquares(BoardPanel board) throws Exception {
        GameController turns = (GameController) field(board, "turns");
        turns.removeSpecialSquares(
                SquareType.QUESTION, SquareType.SURPRISE);
    }

    // ------------------------------------------------------------------ Double Block behind the arrow

    /** Runs the task on the event thread; whatever it throws comes back as an AssertionError. */
    private static void onEventThread(Callable<Object> task) throws Exception {
        final Throwable[] error = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                task.call();
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        if (error[0] != null) {
            Throwable cause = error[0] instanceof InvocationTargetException && error[0].getCause() != null
                    ? error[0].getCause() : error[0];
            throw new AssertionError(cause.getMessage(), cause);
        }
    }

    private static void click(GameScreen view, int pieceIndex) throws Exception {
        Method click = GameScreen.class.getDeclaredMethod("onBoardPieceClicked", int.class);
        click.setAccessible(true);
        click.invoke(view, pieceIndex);
    }

    private static boolean hasLegalMove(GameScreen view) throws Exception {
        Method method = GameScreen.class.getDeclaredMethod("hasLegalMove");
        method.setAccessible(true);
        return (Boolean) method.invoke(view);
    }

    private static void stopClock(GameScreen view) throws Exception {
        ((Timer) field(view, "gameTimer")).stop();
    }

    /**
     * A screen with Green's piece 0 on the given step of its outer ring (or of its middle ring) and
     * {@code pendingSteps} rolled. When {@code blockedPath} is "middle" or "inner", Red has a Double Block
     * on the first square of that path. Returns {screen, game, board}.
     */
    private static Object[] arrowScene(String level, boolean startOnMiddle, int startStep,
                                       int pendingSteps, String blockedPath) throws Exception {
        final Object[] scene = new Object[3];
        onEventThread(() -> {
            GameScreen view = new GameScreen(TestPlayers.gameController(
                    new String[]{"A", "B"}, new String[]{"Green", "Red"}, level), level);
            GameController turns = (GameController) field(view, "turns");
            Game game = (Game) field(turns, "game");
            BoardPanel board = (BoardPanel) field(view, "board");
            board.setActivePlayerColor("Green");
            check(board.placeActivePieceOnStart(0), level + ": setup piece");
            removeEventSquares(board);
            game.selectPiece(0);
            game.getSelectedPiece().setOnBoard(true);
            if (startOnMiddle) {
                check(board.showActivePieceInMiddlePath(0, startStep), level + ": setup middle path");
                game.getSelectedPiece().setInMiddlePath(true);
            } else {
                board.animatePiece(0, startStep, startStep, null);
            }
            game.getSelectedPiece().setSteps(startStep);
            if (blockedPath != null) {
                TestPlayers.placeBlockAfterArrow(turns, game, 0, 1, 0, blockedPath);
            }
            game.setStage(Stage.MOVE);
            game.setLastStepDie(5);
            game.setPendingSteps(pendingSteps);
            scene[0] = view;
            scene[1] = game;
            scene[2] = board;
            return null;
        });
        return scene;
    }

    /** The path that Green's arrow leads to from the given path. */
    private static String pathAfterArrow(String level, boolean startOnMiddle) {
        return "Hard".equals(level) && !startOnMiddle ? "middle" : "inner";
    }

    // 5. Red's Double Block on the first square of the next path: the piece stops on its arrow
    private static void testStopsOnArrow(String level, boolean startOnMiddle, int startStep,
                                         int pendingSteps, int expectedStep) throws Exception {
        String nextPath = pathAfterArrow(level, startOnMiddle);
        String where = level + " " + (startOnMiddle ? "middle " : "outer ") + startStep + " + "
                + pendingSteps + " with a block on the " + nextPath + " path";
        Object[] scene = arrowScene(level, startOnMiddle, startStep, pendingSteps, nextPath);
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        BoardPanel board = (BoardPanel) scene[2];
        onEventThread(() -> {
            click(view, 0);
            check(game.getStage() == Stage.BUSY, where + ": move in progress");
            return null;
        });
        Thread.sleep(220L * (pendingSteps + 4) + 800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(!piece.isInInnerPath() && piece.isInMiddlePath() == startOnMiddle,
                    where + ": the piece must stay on its path");
            check(piece.getSteps() == expectedStep,
                    where + ": model step " + piece.getSteps() + " expected " + expectedStep);
            check(game.getCurrentPlayer() == 1, where + ": turn passed");
            board.setActivePlayerColor("Green");
            check(!board.isActivePieceInInnerPath(0) && board.isActivePieceInMiddlePath(0) == startOnMiddle
                    && board.getActivePieceStep() == expectedStep,
                    where + ": board shows the same position as the model");
            check(((String) field(view, "captureNote")).contains("stops on its arrow"),
                    where + ": the player is told why the piece stopped");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> stops on the arrow, step " + expectedStep);
    }

    // 6. a piece that waits on its arrow cannot move while the block stands
    private static void testWaitingPieceIsStuck(String level, boolean startOnMiddle, int arrowStep)
            throws Exception {
        String where = level + " " + (startOnMiddle ? "middle " : "outer ") + arrowStep
                + " (on the arrow) with a block on the " + pathAfterArrow(level, startOnMiddle) + " path";
        Object[] scene = arrowScene(level, startOnMiddle, arrowStep, 3,
                pathAfterArrow(level, startOnMiddle));
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        onEventThread(() -> {
            check(!hasLegalMove(view), where + ": the roll has no legal move");
            click(view, 0);
            return null;
        });
        Thread.sleep(500);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(piece.getSteps() == arrowStep && !piece.isInInnerPath()
                    && piece.isInMiddlePath() == startOnMiddle, where + ": the piece must not move");
            check(game.getStage() == Stage.MOVE && game.getCurrentPlayer() == 0,
                    where + ": the click is refused, the turn does not pass");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> the piece cannot move");
    }

    // 7. another piece can make the whole move: the piece that would only reach its arrow may not move
    private static void testOtherPieceMustMove() throws Exception {
        Object[] scene = arrowScene("Medium", false, 54, 3, "inner");
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        BoardPanel board = (BoardPanel) scene[2];
        onEventThread(() -> {
            // a second piece of Green on the ring: 20 steps from its start
            board.setActivePlayerColor("Green");
            check(board.placeActivePieceOnStart(1), "setup second piece");
            board.animatePiece(1, 20, 20, null);
            Piece other = game.getPlayer(0).getPiece(1);
            other.setOnBoard(true);
            other.setSteps(20);
            check(hasLegalMove(view), "the roll has a legal move");

            click(view, 0);
            check(game.getStage() == Stage.MOVE && game.getPlayer(0).getPiece(0).getSteps() == 54,
                    "the piece that would stop on its arrow stays while another piece can move");
            click(view, 1);
            check(game.getStage() == Stage.BUSY, "the other piece moves");
            return null;
        });
        Thread.sleep(220L * 7 + 800);
        onEventThread(() -> {
            check(game.getPlayer(0).getPiece(1).getSteps() == 23, "the other piece made the whole move");
            check(game.getPlayer(0).getPiece(0).getSteps() == 54, "the first piece did not move");
            check(game.getCurrentPlayer() == 1, "turn passed");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - Medium: another piece with a free move has to move instead");
    }

    // 8. a question answer leaves the piece exactly on its arrow
    private static void testQuestionLandsOnArrow(boolean blockOnEntry) throws Exception {
        String where = "Medium: a question leaves the piece on its arrow"
                + (blockOnEntry ? ", Red's block on the inner path" : ", the inner path is free");
        Object[] scene = arrowScene("Medium", false, 57, 0, blockOnEntry ? "inner" : null);
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        onEventThread(() -> {
            game.setStage(Stage.BUSY);
            Method finish = GameScreen.class.getDeclaredMethod("finishEventMovement", int.class, int.class);
            finish.setAccessible(true);
            finish.invoke(view, 0, 0);
            return null;
        });
        Thread.sleep(800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(piece.isInInnerPath() == !blockOnEntry && piece.getSteps() == (blockOnEntry ? 57 : 0),
                    where + ": the piece is on " + (piece.isInInnerPath() ? "the inner path" : "its arrow")
                            + ", step " + piece.getSteps());
            check(game.getCurrentPlayer() == 1, where + ": turn passed");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where);
    }

    // 8b. the move after a question answer goes over the piece's arrow, like a normal move:
    //     a correct answer that passes the arrow takes the piece to the next path with the steps
    //     that are left; a wrong answer moves back and never uses an arrow
    private static void testQuestionPassesArrow(String level, int startStep, String questionLevel,
                                                boolean correct, String blockedPath,
                                                String expectedPath, int expectedStep) throws Exception {
        String where = level + " outer " + startStep + ", " + questionLevel + " question answered "
                + (correct ? "correctly" : "wrongly")
                + (blockedPath != null ? ", Red's block on the " + blockedPath + " path" : "");
        Object[] scene = arrowScene(level, false, startStep, 0, blockedPath);
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        BoardPanel board = (BoardPanel) scene[2];
        onEventThread(() -> {
            game.setStage(Stage.BUSY);
            ((GameController) field(view, "turns")).selectQuestion(questionLevel);
            Method move = GameScreen.class.getDeclaredMethod("moveAfterAnswer", int.class, boolean.class);
            move.setAccessible(true);
            move.invoke(view, 0, correct);
            return null;
        });
        Thread.sleep(220L * (3 + 4) + 800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            boolean inner = "inner".equals(expectedPath);
            boolean middle = "middle".equals(expectedPath);
            check(piece.isInInnerPath() == inner && piece.isInMiddlePath() == middle
                            && piece.getSteps() == expectedStep,
                    where + ": expected step " + expectedStep + " of the " + expectedPath + " path, the piece is on step "
                            + piece.getSteps() + " of the " + (piece.isInInnerPath() ? "inner"
                            : piece.isInMiddlePath() ? "middle" : "outer") + " path");
            check(game.getCurrentPlayer() == 1, where + ": turn passed");
            board.setActivePlayerColor("Green");
            check(board.isActivePieceInInnerPath(0) == inner && board.isActivePieceInMiddlePath(0) == middle
                            && board.getActivePieceStep() == expectedStep,
                    where + ": board shows the same position as the model");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> " + expectedPath + " step " + expectedStep);
    }

    // 9. Hard: a long move goes through the outer arrow and reaches the middle arrow, where Red's block
    //    on the inner path keeps the piece
    private static void testChainStopsOnMiddleArrow() throws Exception {
        String where = "Hard outer 62 + 66 (outer arrow, then the middle arrow) with a block on the inner path";
        Object[] scene = arrowScene("Hard", false, 62, 66, "inner");
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        BoardPanel board = (BoardPanel) scene[2];
        onEventThread(() -> {
            Method delay = BoardPanel.class.getDeclaredMethod("setStepDelay", int.class);
            delay.setAccessible(true);
            delay.invoke(board, 60);                  // 69 steps are walked, keep the test short
            click(view, 0);
            check(game.getStage() == Stage.BUSY, where + ": move in progress");
            return null;
        });
        Thread.sleep(60L * (66 + 4) + 1800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(piece.isInMiddlePath() && !piece.isInInnerPath() && piece.getSteps() == 63,
                    where + ": the piece must stand on the middle arrow, it is on step " + piece.getSteps()
                            + (piece.isInInnerPath() ? " of the inner path" : ""));
            check(game.getCurrentPlayer() == 1, where + ": turn passed");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> stops on the middle arrow");
    }

    // 10. a piece that waited on its arrow goes through it with no command of its own. The Undo move
    //     button must stay off: the last command of the game is a move of an earlier turn (of the
    //     other player), and taking it back would throw away the turn that was just played
    private static void testWaitingPieceCrossingCannotBeUndone() throws Exception {
        String where = "Medium outer 57 (on the arrow) + 3, Red's block is gone";
        Object[] scene = arrowScene("Medium", false, 57, 3, "inner");
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        GameController turns = (GameController) field(view, "turns");
        onEventThread(() -> {
            // Red's turn before: Red moves a piece of its block away (a real command, so the log has a
            // move of the other player), and the block is gone
            game.setCurrentPlayer(1);
            game.setLastStepDie(2);
            game.setPendingSteps(2);
            game.setStage(Stage.MOVE);
            int from = game.getPlayer(1).getPiece(1).getSteps();
            check(turns.movePiece(1, from + 2, 52), where + ": Red's move runs");
            check(turns.getActionLog().size() == 1, where + ": the log holds Red's move");
            // Green's turn: the roll starts (the chance to undo ends), the waiting piece is chosen
            game.setCurrentPlayer(0);
            game.setLastStepDie(5);
            game.setPendingSteps(3);
            game.setStage(Stage.MOVE);
            turns.forgetUndo();
            click(view, 0);
            check(game.getStage() == Stage.BUSY, where + ": move in progress");
            return null;
        });
        Thread.sleep(220L * (3 + 4) + 800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(piece.isInInnerPath() && piece.getSteps() == 3,
                    where + ": the piece must be on the inner path, step 3");
            check(game.getCurrentPlayer() == 1 && game.getStage() == Stage.ROLL, where + ": turn passed");
            JButton undo = (JButton) field(field(view, "sidebar"), "undoButton");
            boolean buttonOn = undo.isEnabled();
            undo.doClick();                                        // what a player would do
            boolean redTakenBack = game.getPlayer(1).getPiece(1).getSteps() != 15;
            check(!buttonOn && !redTakenBack,
                    where + ": a move with no command of its own cannot be taken back (Undo button on: "
                            + buttonOn + ", the move of Red was taken back: " + redTakenBack + ")");
            check(piece.isInInnerPath() && piece.getSteps() == 3 && game.getCurrentPlayer() == 1,
                    where + ": nothing changed");
            check(turns.getActionLog().size() == 1, where + ": the log has no Undo line");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> the move cannot be taken back");
    }

    // 11. a normal move through an arrow cannot be taken back either: only the move up to the arrow is
    //     a command, the part on the new path is not (SCRUM H64: no undo after a move through an arrow)
    private static void testCrossingCannotBeUndone() throws Exception {
        String where = "Medium outer 54 + 6 (through the arrow, 3 steps on the inner path)";
        Object[] scene = arrowScene("Medium", false, 54, 6, null);
        GameScreen view = (GameScreen) scene[0];
        Game game = (Game) scene[1];
        GameController turns = (GameController) field(view, "turns");
        onEventThread(() -> {
            click(view, 0);
            check(game.getStage() == Stage.BUSY, where + ": move in progress");
            return null;
        });
        Thread.sleep(220L * (6 + 4) + 800);
        onEventThread(() -> {
            Piece piece = game.getPlayer(0).getPiece(0);
            check(piece.isInInnerPath() && piece.getSteps() == 3,
                    where + ": the piece must be on the inner path, step 3");
            check(game.getCurrentPlayer() == 1 && game.getStage() == Stage.ROLL, where + ": turn passed");
            JButton undo = (JButton) field(field(view, "sidebar"), "undoButton");
            check(!undo.isEnabled() && !turns.canUndoLastMove(),
                    where + ": the Undo move button must stay off");
            undo.doClick();
            check(piece.isInInnerPath() && piece.getSteps() == 3 && game.getCurrentPlayer() == 1,
                    where + ": nothing changed");
            check(turns.getActionLog().size() == 1, where + ": the log has no Undo line");
            stopClock(view);
            return null;
        });
        System.out.println("PASS - " + where + " -> the move cannot be taken back");
    }

    public static void main(String[] args) throws Exception {
        testControllerRule();
        testLegalMoveReachesArrow();
        testBoardArrowSteps();
        // Medium: from step 55, 4 steps -> arrow at 57 (2 steps), 2 left -> inner step 2
        testScreen("Medium", false, 55, 4, "inner", 2);
        // Medium: stopping exactly on the arrow -> first square of the inner path
        testScreen("Medium", false, 54, 3, "inner", 0);
        // Medium: a move that does not reach the arrow stays on the ring
        testScreen("Medium", false, 50, 4, "outer", 54);
        // Hard: from step 63, 5 steps -> outer arrow at 65 (2 steps), 3 left -> middle step 3
        testScreen("Hard", false, 63, 5, "middle", 3);
        // Hard: a long move: 30 steps from step 62 -> arrow at 65 (3 steps), 27 left on the middle ring
        testScreen("Hard", false, 62, 30, "middle", 27);
        // Hard: from the middle ring, step 60, 5 steps -> middle arrow at 63, 2 left -> inner step 2
        testScreen("Hard", true, 60, 5, "inner", 2);

        // a piece that stands on its arrow (it waited there) uses the arrow with its next move
        testScreen("Medium", false, 57, 3, "inner", 3);
        testScreen("Hard", false, 65, 3, "middle", 3);
        testScreen("Hard", true, 63, 2, "inner", 2);

        // SRS 3.2.5.3.3: an opponent's Double Block on the first square of the next path cannot be
        // entered, so the piece stops on its arrow (the square before the block) and waits there
        testStopsOnArrow("Medium", false, 54, 3, 57);     // lands on the arrow
        testStopsOnArrow("Medium", false, 54, 6, 57);     // would pass the arrow
        testStopsOnArrow("Hard", false, 63, 5, 65);       // outer arrow, block on the middle path
        testStopsOnArrow("Hard", true, 60, 5, 63);        // middle arrow, block on the inner path
        testWaitingPieceIsStuck("Medium", false, 57);
        testWaitingPieceIsStuck("Hard", false, 65);
        testWaitingPieceIsStuck("Hard", true, 63);
        testOtherPieceMustMove();
        testQuestionLandsOnArrow(true);
        testQuestionLandsOnArrow(false);
        // Medium arrow at outer step 57: from 55 a Hard question (3 squares) passes it, 1 step is left
        testQuestionPassesArrow("Medium", 55, "Hard", true, null, "inner", 1);
        // from 56 a Medium question (2 squares) passes it, 1 step is left
        testQuestionPassesArrow("Medium", 56, "Medium", true, null, "inner", 1);
        // from 54 a Hard question stops exactly on the arrow -> first square of the inner path
        testQuestionPassesArrow("Medium", 54, "Hard", true, null, "inner", 0);
        // Red's block on the first square of the inner path: the piece stops on its arrow and waits
        testQuestionPassesArrow("Medium", 55, "Hard", true, "inner", "outer", 57);
        // a wrong answer moves back and does not use the arrow
        testQuestionPassesArrow("Medium", 58, "Hard", false, null, "outer", 55);
        // Hard outer arrow at step 65: from 63 a Hard question passes it -> middle path step 1
        testQuestionPassesArrow("Hard", 63, "Hard", true, null, "middle", 1);
        // a question that does not reach the arrow stays on the outer path
        testQuestionPassesArrow("Medium", 50, "Hard", true, null, "outer", 53);
        testChainStopsOnMiddleArrow();
        testWaitingPieceCrossingCannotBeUndone();
        testCrossingCannotBeUndone();
        System.out.println("All arrow pass-through checks passed.");
    }
}
