import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import org.junit.Before;
import org.junit.Test;

import Controller.GameController;
import Controller.MovementController;
import Controller.TurnController;
import Enums.RollAction;
import Enums.SquareType;
import Enums.Stage;
import Model.Game;
import Model.Piece;

/**
 * JUnit tests of the move after a roll, of the backward move of an opponent piece,
 * and of capturing a piece and the protected squares.
 * Developer: Maor (SRS 3.2.3.3.2 - 3.2.3.3.4, 3.2.4.3.5, 3.2.5.3.1 - 3.2.5.3.2).
 */
public class MovementControllerTest {
    private static final int GREEN = 0;
    private static final int RED = 1;

    private Game game;
    private MovementController movement;
    private TurnController turns;

    @Before
    public void setUp() {
        newGame("Easy");
    }

    private void newGame(String difficulty) {
        game = new Game(TestPlayers.of(new String[]{"Dana", "Omer"},
                new String[]{"Green", "Red"}), difficulty);
        movement = new MovementController(game);
        turns = new TurnController(game, movement);
    }

    private void place(int player, int piece, int steps) {
        Piece model = game.getPlayer(player).getPiece(piece);
        model.setOnBoard(true);
        model.setSteps(steps);
        game.setPiecesInCastle(player, game.getPiecesInCastle(player) - 1);
    }

    /** Green moves now, and the Red piece 0 stands on the given step. */
    private void redPieceAt(int steps) {
        place(RED, 0, steps);
        game.setCurrentPlayer(GREEN);
        game.setStage(Stage.BUSY);
    }

    /** Easy board: Green step 10 is the same square as Red step 23. */
    private GameController piecesOnTheSameSquare() {
        GameController board = TestPlayers.controllerFor(game, movement);
        place(GREEN, 0, 10);
        place(RED, 0, 23);
        return board;
    }

    @Test
    public void sixWithAPieceInTheCastleOffersTakeOut() {
        assertEquals(RollAction.TAKE_OUT, turns.finishRoll(6, 0));
        assertEquals(Stage.TAKE_OUT, game.getStage());
        assertEquals(6, game.getPendingSteps());
    }

    @Test
    public void noSixAndNoPieceOnTheBoardNeedsASix() {
        assertEquals(RollAction.NEED_SIX, turns.finishRoll(4, 0));
        assertEquals(Stage.ROLL, game.getStage());
    }

    @Test
    public void pieceOnTheBoardCanMove() {
        place(GREEN, 0, 5);
        assertEquals(RollAction.MOVE, turns.finishRoll(4, 0));
        assertEquals(Stage.MOVE, game.getStage());
        assertEquals(4, game.getPendingSteps());
    }

    @Test
    public void boostOfOneGivesZeroStepsAndNoMove() {
        newGame("Medium");
        place(GREEN, 0, 5);
        assertEquals(RollAction.NEED_SIX, turns.finishRoll(3, 1));
        assertEquals(0, game.getPendingSteps());
    }

    @Test
    public void homePathPieceCanMoveEvenWithZeroSteps() {
        newGame("Medium");
        place(GREEN, 0, 3);
        game.getPlayer(GREEN).getPiece(0).setInHomePath(true);
        assertEquals(RollAction.MOVE, turns.finishRoll(2, 1));
    }

    @Test
    public void sixWithAnEmptyCastleIsAMove() {
        newGame("Hard");
        for (int piece = 0; piece < Game.PIECES_PER_PLAYER; piece++) {
            place(GREEN, piece, 5 + piece);
        }
        assertEquals(RollAction.MOVE, turns.finishRoll(6, 2));
        assertEquals(6, game.getPendingSteps());
    }

    @Test
    public void finishRollUsesUpTheUltraBoost() {
        turns.requestSurpriseExtraTurn();
        turns.grantExtraTurn();
        assertTrue(turns.isUltraBoostRollPending());
        turns.finishRoll(3, 0);
        assertFalse(turns.isUltraBoostRollPending());
    }

    @Test
    public void opponentPieceMovesBack() {
        redPieceAt(20);
        assertEquals(17, movement.moveOpponentPieceBack(RED, 0, 3));
        assertEquals(17, game.getPlayer(RED).getPiece(0).getSteps());
    }

    @Test
    public void backwardMoveStopsAtStepZeroAndStaysOnTheBoard() {
        redPieceAt(2);
        assertEquals(0, movement.moveOpponentPieceBack(RED, 0, 5));
        assertTrue(game.getPlayer(RED).getPiece(0).isOnBoard());
    }

    @Test
    public void backwardMoveOnlyWhileTheMoveIsActive() {
        redPieceAt(20);
        game.setStage(Stage.ROLL);
        assertEquals(-1, movement.moveOpponentPieceBack(RED, 0, 3));
        assertEquals(20, game.getPlayer(RED).getPiece(0).getSteps());
    }

    @Test
    public void currentPlayerIsNotAnOpponent() {
        redPieceAt(20);
        place(GREEN, 0, 8);
        assertEquals(-1, movement.moveOpponentPieceBack(GREEN, 0, 3));
    }

    @Test
    public void unknownOpponentIsRejected() {
        redPieceAt(20);
        assertEquals(-1, movement.moveOpponentPieceBack(5, 0, 3));
    }

    @Test
    public void negativeDistanceIsRejected() {
        redPieceAt(20);
        assertEquals(-1, movement.moveOpponentPieceBack(RED, 0, -1));
    }

    @Test
    public void pieceInTheCastleIsNotMoved() {
        redPieceAt(20);
        assertEquals(-1, movement.moveOpponentPieceBack(RED, 1, 3));
    }

    @Test
    public void singleOpponentPieceIsCaptured() {
        GameController board = piecesOnTheSameSquare();
        int[] captured = board.captureOpponentAt(GREEN, 0);
        assertNotNull(captured);
        assertEquals(RED, captured[0]);
        assertFalse(game.getPlayer(RED).getPiece(0).isOnBoard());
        assertEquals(Game.PIECES_PER_PLAYER, game.getPiecesInCastle(RED));
    }

    @Test
    public void pieceOnAStarSquareIsProtected() {
        GameController board = piecesOnTheSameSquare();
        board.addSpecialSquare(board.getPieceBoardPosition(GREEN, 0), SquareType.STAR, null, 0);
        assertNull(board.captureOpponentAt(GREEN, 0));
        assertTrue(game.getPlayer(RED).getPiece(0).isOnBoard());
    }

    @Test
    public void takeOutActivePieceMovesPieceOntoBoardAndUpdatesCastle() {
        turns.finishRoll(6, 0);
        assertTrue(movement.takeOutActivePiece(0));
        Piece piece = game.getPlayer(GREEN).getPiece(0);
        assertTrue(piece.isOnBoard());
        assertEquals(0, piece.getSteps());
        assertEquals(Game.PIECES_PER_PLAYER - 1, game.getPiecesInCastle(GREEN));
        assertEquals(Stage.ROLL, game.getStage());
    }

    @Test
    public void takeOutRejectsPieceAlreadyOnBoard() {
        place(GREEN, 0, 5);
        turns.finishRoll(6, 0);
        assertFalse(movement.canTakeOutActivePiece(0));
        assertFalse(movement.takeOutActivePiece(0));
        assertEquals(Stage.TAKE_OUT, game.getStage());
    }

    @Test
    public void chooseBoardMoveInsteadOfTakeOutSwitchesStageToMove() {
        place(GREEN, 0, 5);
        game.setLastStepDie(6);
        turns.finishRoll(6, 0);
        assertTrue(movement.canChooseBoardMoveInsteadOfTakeOut());
        assertTrue(movement.chooseBoardMoveInsteadOfTakeOut());
        assertEquals(Stage.MOVE, game.getStage());
    }

    @Test
    public void movePieceAdvancesPieceAndSetsStageBusy() {
        place(GREEN, 0, 10);
        turns.finishRoll(4, 0);
        assertEquals(14, movement.validatePieceMove(0, 52));
        assertTrue(movement.movePiece(0, 14, 52));
        assertEquals(14, game.getPlayer(GREEN).getPiece(0).getSteps());
        assertEquals(Stage.BUSY, game.getStage());
    }

    @Test
    public void tryEnterHomePathEntersHomeWithRemainingSteps() {
        place(GREEN, 0, 50);
        turns.finishRoll(4, 0);
        assertTrue(movement.tryEnterHomePath(0, 52));
        Piece piece = game.getPlayer(GREEN).getPiece(0);
        assertTrue(piece.isInHomePath());
        assertEquals(2, piece.getSteps());
        assertEquals(Stage.BUSY, game.getStage());
    }

    @Test
    public void tryFinishPieceRequiresExactRollInHomePath() {
        place(GREEN, 0, 4);
        Piece piece = game.getPlayer(GREEN).getPiece(0);
        piece.setInHomePath(true);
        game.setStage(Stage.MOVE);

        game.setLastStepDie(3);
        assertFalse(movement.tryFinishPiece(0, 6));
        assertFalse(piece.isFinished());

        game.setLastStepDie(2);
        assertTrue(movement.tryFinishPiece(0, 6));
        assertTrue(piece.isFinished());
        assertEquals(Stage.BUSY, game.getStage());
    }

    @Test
    public void sendPieceToCastleReturnsBoardPieceAndIgnoresHomePathPiece() {
        place(RED, 0, 15);
        place(RED, 1, 2);
        game.getPlayer(RED).getPiece(1).setInHomePath(true);
        int castleBefore = game.getPiecesInCastle(RED);

        assertTrue(movement.sendPieceToCastle(RED, 0));
        assertFalse(game.getPlayer(RED).getPiece(0).isOnBoard());
        assertEquals(0, game.getPlayer(RED).getPiece(0).getSteps());
        assertEquals(castleBefore + 1, game.getPiecesInCastle(RED));

        assertFalse(movement.sendPieceToCastle(RED, 1));
        assertTrue(game.getPlayer(RED).getPiece(1).isOnBoard());
    }

    @Test
    public void moveOpponentPieceBackStopsBeforeDoubleBlock() {
        redPieceAt(25);
        movement.setBlockResolver((player, piece, from, to) -> 24);
        assertEquals(24, movement.moveOpponentPieceBack(RED, 0, 5));
        assertEquals(24, game.getPlayer(RED).getPiece(0).getSteps());
    }

    @Test
    public void pieceOnOwnColorArrowIsProtectedFromCapture() {
        GameController board = piecesOnTheSameSquare();
        board.addSpecialSquare(board.getPieceBoardPosition(GREEN, 0), SquareType.ARROW, Color.RED, 3);
        assertNull(board.captureOpponentAt(GREEN, 0));
        assertTrue(game.getPlayer(RED).getPiece(0).isOnBoard());
    }

    @Test
    public void pieceOnOtherColorArrowCanBeCaptured() {
        GameController board = piecesOnTheSameSquare();
        board.addSpecialSquare(board.getPieceBoardPosition(GREEN, 0), SquareType.ARROW, Color.YELLOW, 1);
        int[] captured = board.captureOpponentAt(GREEN, 0);
        assertNotNull(captured);
        assertEquals(RED, captured[0]);
        assertFalse(game.getPlayer(RED).getPiece(0).isOnBoard());
    }
}
