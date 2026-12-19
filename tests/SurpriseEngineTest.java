import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import Controller.MovementController;
import Controller.SurpriseController;
import Controller.TurnController;
import Enums.PieceState;
import Enums.Stage;
import Enums.SurpriseEventType;
import Model.Game;
import Model.Piece;
import Model.SurpriseContext;
import Model.SurpriseEngine;
import Model.SurpriseOutcome;
import Model.SurprisePlan;

/**
 * JUnit tests of the surprise square: the draw of the surprise type by its probability ranges,
 * and the surprise that moves an opponent piece back by half of the normal die.
 * Developer: Noa (SRS 3.2.7.3.1, 3.2.7.3.2).
 */
public class SurpriseEngineTest {
    private static final int ROUTE_SIZE = 52;
    private static final int ACTOR = 0;
    private static final int OPPONENT = 1;
    private static final int NO_PIECE_PLAYER = 2;

    private Game game;
    private SurpriseEngine engine;
    private SurpriseController actions;
    private SurprisePlan opponentPlan;

    @Before
    public void setUp() {
        game = new Game(TestPlayers.of(new String[]{"Dana", "Omer", "Lior"},
                new String[]{"Green", "Red", "Blue"}), "Easy");
        place(ACTOR, 0, 10);
        place(OPPONENT, 0, 20);
        game.setCurrentPlayer(ACTOR);
        game.selectPiece(0);
        game.setStage(Stage.BUSY);
        MovementController movement = new MovementController(game);
        engine = new SurpriseEngine();
        actions = new SurpriseController(game, movement,
                new TurnController(game, movement), engine);
        opponentPlan = new SurprisePlan(SurpriseEventType.MOVE_OPPONENT_BACK, -1);
    }

    private void place(int player, int piece, int steps) {
        Piece model = game.getPlayer(player).getPiece(piece);
        model.setOnBoard(true);
        model.setSteps(steps);
        game.setPiecesInCastle(player, game.getPiecesInCastle(player) - 1);
    }

    /** An engine whose first draw (a number 0..99) is the given roll. */
    private static SurpriseEngine engineRolling(int roll) {
        for (long seed = 0; seed < 1_000_000; seed++) {
            if (new Random(seed).nextInt(100) == roll) {
                return new SurpriseEngine(new Random(seed));
            }
        }
        throw new IllegalStateException("No seed gives the roll " + roll);
    }

    private static SurpriseEventType drawnType(int roll) {
        return engineRolling(roll).draw(new SurpriseContext(10, ROUTE_SIZE)).getType();
    }

    private SurpriseOutcome moveOpponent(int opponent, int normalDie) {
        return engine.execute(opponentPlan, ACTOR, 0, 10, ROUTE_SIZE,
                opponent, -1, normalDie, actions);
    }

    @Test
    public void lowestRollGivesInstantFinish() {
        assertEquals(SurpriseEventType.GO_TO_FINISH, drawnType(0));
    }

    @Test
    public void rollNineIsStillInstantFinish() {
        assertEquals(SurpriseEventType.GO_TO_FINISH, drawnType(9));
    }

    @Test
    public void rollTenStartsOpponentMovement() {
        assertEquals(SurpriseEventType.MOVE_OPPONENT_BACK, drawnType(10));
    }

    @Test
    public void rollNineteenIsStillOpponentMovement() {
        assertEquals(SurpriseEventType.MOVE_OPPONENT_BACK, drawnType(19));
    }

    @Test
    public void rollThirtyGivesBackThreeSquaresWithItsTarget() {
        SurprisePlan plan = engineRolling(30).draw(new SurpriseContext(10, ROUTE_SIZE));
        assertEquals(SurpriseEventType.BACK_3_SQUARES, plan.getType());
        assertEquals(7, plan.getTargetStep());
    }

    @Test
    public void rollEightyNineIsSkipNextTurn() {
        assertEquals(SurpriseEventType.LOSE_NEXT_TURN, drawnType(89));
    }

    @Test
    public void highestRollGivesUltraBoostTurn() {
        assertEquals(SurpriseEventType.EXTRA_ULTRABOOST_TURN, drawnType(99));
    }

    @Test(expected = NullPointerException.class)
    public void drawWithoutContextIsRejected() {
        engine.draw(null);
    }

    @Test
    public void probabilitiesTotalOneHundred() {
        int total = 0;
        for (SurpriseEventType type : SurpriseEventType.values()) {
            total += type.getProbabilityPercent();
        }
        assertEquals(100, total);
    }

    @Test
    public void backThreeNearTheStartStopsAtStepZero() {
        SurprisePlan plan = engine.resolve(SurpriseEventType.BACK_3_SQUARES,
                new SurpriseContext(2, ROUTE_SIZE));
        assertEquals(0, plan.getTargetStep());
    }

    @Test
    public void dieFiveMovesTheOpponentBackThree() {
        SurpriseOutcome outcome = moveOpponent(OPPONENT, 5);
        assertEquals("OPPONENT DETOUR!", outcome.title());
        assertEquals(17, game.getPlayer(OPPONENT).getPiece(0).getSteps());
    }

    @Test
    public void dieOneMovesTheOpponentBackOne() {
        moveOpponent(OPPONENT, 1);
        assertEquals(19, game.getPlayer(OPPONENT).getPiece(0).getSteps());
    }

    @Test
    public void dieSixMovesTheOpponentBackThree() {
        moveOpponent(OPPONENT, 6);
        assertEquals(17, game.getPlayer(OPPONENT).getPiece(0).getSteps());
    }

    @Test
    public void opponentNearItsStartStopsAtStepZero() {
        game.getPlayer(OPPONENT).getPiece(0).setSteps(1);
        moveOpponent(OPPONENT, 6);
        Piece piece = game.getPlayer(OPPONENT).getPiece(0);
        assertEquals(0, piece.getSteps());
        assertTrue(piece.isOnBoard());
    }

    @Test(expected = IllegalArgumentException.class)
    public void dieZeroIsRejected() {
        moveOpponent(OPPONENT, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void dieSevenIsRejected() {
        moveOpponent(OPPONENT, 7);
    }

    @Test(expected = IllegalArgumentException.class)
    public void opponentWithoutBoardPieceIsRejected() {
        moveOpponent(NO_PIECE_PLAYER, 4);
    }

    @Test(expected = IllegalArgumentException.class)
    public void actorCannotChooseItself() {
        moveOpponent(ACTOR, 4);
    }

    @Test
    public void noOpponentOnTheBoardGivesNoTarget() {
        Piece opponentPiece = game.getPlayer(OPPONENT).getPiece(0);
        opponentPiece.setOnBoard(false);
        opponentPiece.setSteps(0);
        SurpriseOutcome outcome = moveOpponent(OPPONENT, 4);
        assertEquals("NO TARGET AVAILABLE", outcome.title());
        assertEquals(0, opponentPiece.getSteps());
    }
    @Test
    public void rollTwentyGivesReturnToCastle() {
        assertEquals(SurpriseEventType.BACK_TO_CASTLE, drawnType(20));
    }

    @Test
    public void rollTwentyNineIsStillReturnToCastle() {
        assertEquals(SurpriseEventType.BACK_TO_CASTLE, drawnType(29));
    }

    @Test
    public void specificOpponentPieceIsMovedBackward() {
        place(OPPONENT, 1, 15);
        SurpriseOutcome outcome = engine.execute(opponentPlan, ACTOR, 0, 10, ROUTE_SIZE,
                OPPONENT, 1, 4, actions);
        assertEquals(1, outcome.affectedPiece());
        assertEquals(13, outcome.afterStep());
        assertEquals(13, game.getPlayer(OPPONENT).getPiece(1).getSteps());
        assertEquals(20, game.getPlayer(OPPONENT).getPiece(0).getSteps());
    }

    @Test(expected = IllegalArgumentException.class)
    public void opponentPieceStillInCastleIsRejected() {
        engine.execute(opponentPlan, ACTOR, 0, 10, ROUTE_SIZE,
                OPPONENT, 2, 4, actions);
    }

    @Test
    public void instantFinishCompletesActivePiece() {
        SurprisePlan plan = engine.resolve(SurpriseEventType.GO_TO_FINISH,
                new SurpriseContext(10, ROUTE_SIZE));
        SurpriseOutcome outcome = engine.execute(plan, ACTOR, 0, 10, ROUTE_SIZE,
                -1, -1, actions);

        assertEquals(SurpriseEventType.GO_TO_FINISH, outcome.type());
        assertEquals(PieceState.FINISHED, game.getPlayer(ACTOR).getPiece(0).getState());
        assertEquals(1, game.getPlayer(ACTOR).getFinishedPieceCount());
    }

    @Test
    public void returnToCastleUpdatesPieceAndCastleCount() {
        SurprisePlan plan = engine.resolve(SurpriseEventType.BACK_TO_CASTLE,
                new SurpriseContext(10, ROUTE_SIZE));
        SurpriseOutcome outcome = engine.execute(plan, ACTOR, 0, 10, ROUTE_SIZE,
                -1, -1, actions);

        Piece piece = game.getPlayer(ACTOR).getPiece(0);
        assertEquals(SurpriseEventType.BACK_TO_CASTLE, outcome.type());
        assertEquals(PieceState.CASTLE, piece.getState());
        assertEquals(0, piece.getSteps());
        assertEquals(4, game.getPiecesInCastle(ACTOR));
    }

    @Test
    public void backThreeMovesActivePieceToExpectedStep() {
        SurprisePlan plan = engine.resolve(SurpriseEventType.BACK_3_SQUARES,
                new SurpriseContext(10, ROUTE_SIZE));
        SurpriseOutcome outcome = engine.execute(plan, ACTOR, 0, 10, ROUTE_SIZE,
                -1, -1, actions);

        assertEquals(SurpriseEventType.BACK_3_SQUARES, outcome.type());
        assertEquals(10, outcome.beforeStep());
        assertEquals(7, outcome.afterStep());
        assertEquals(7, game.getPlayer(ACTOR).getPiece(0).getSteps());
    }

    @Test
    public void skipNextTurnMarksActivePlayer() {
        SurprisePlan plan = engine.resolve(SurpriseEventType.LOSE_NEXT_TURN,
                new SurpriseContext(10, ROUTE_SIZE));
        SurpriseOutcome outcome = engine.execute(plan, ACTOR, 0, 10, ROUTE_SIZE,
                -1, -1, actions);

        assertEquals(SurpriseEventType.LOSE_NEXT_TURN, outcome.type());
        assertTrue(game.isSkipNextTurnPending(ACTOR));
        assertFalse(game.isSkipNextTurnPending(OPPONENT));
        assertFalse(game.isSkipNextTurnPending(NO_PIECE_PLAYER));
    }

    @Test
    public void extraTurnEnablesUltraBoostRoll() {
        MovementController movement = new MovementController(game);
        TurnController turns = new TurnController(game, movement);
        SurpriseController extraTurnActions =
                new SurpriseController(game, movement, turns, engine);
        SurprisePlan plan = engine.resolve(SurpriseEventType.EXTRA_ULTRABOOST_TURN,
                new SurpriseContext(10, ROUTE_SIZE));

        assertFalse(turns.hasExtraTurn());
        SurpriseOutcome outcome = engine.execute(plan, ACTOR, 0, 10, ROUTE_SIZE,
                -1, -1, extraTurnActions);

        assertEquals(SurpriseEventType.EXTRA_ULTRABOOST_TURN, outcome.type());
        assertTrue(turns.hasExtraTurn());
        turns.grantExtraTurn();
        assertEquals(ACTOR, game.getCurrentPlayer());
        assertEquals(Stage.ROLL, game.getStage());
        assertTrue(turns.isUltraBoostRollPending());
    }

    @Test
    public void invalidBackwardMovementPlanIsRejected() {
        SurprisePlan invalidPlan = new SurprisePlan(SurpriseEventType.BACK_3_SQUARES, 8);
        assertThrows(IllegalArgumentException.class, () ->
                engine.execute(invalidPlan, ACTOR, 0, 10, ROUTE_SIZE, -1, -1, actions));

        assertEquals(10, game.getPlayer(ACTOR).getPiece(0).getSteps());
    }
}
