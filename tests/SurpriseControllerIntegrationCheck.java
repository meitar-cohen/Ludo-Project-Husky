import java.util.EnumSet;
import java.util.Random;

import Controller.MovementController;
import Controller.SurpriseController;
import Controller.SurpriseResolution;
import Controller.TurnController;
import Enums.Stage;
import Enums.SurpriseEventType;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.SurprisePlan;
import Model.SurpriseEngine;

/** בדיקות אינטגרציה של שש ההפתעות ללא הפעלת משחק גרפי. */
public final class SurpriseControllerIntegrationCheck {
    private static void assertThat(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static final class Setup {
        Game game = new Game(new Player[]{new Player("A", "Green"),
                new Player("B", "Red")}, "Medium");
        MovementController move = new MovementController(game);
        TurnController turns = new TurnController(game, move);
        SurpriseController surprises = new SurpriseController(game, move, turns);
        Setup() {
            game.getPlayer(0).getPiece(0).setOnBoard(true);
            game.getPlayer(0).getPiece(0).setSteps(8);
            game.setPiecesInCastle(3);
            game.setStage(Stage.BUSY);
        }
        SurprisePlan plan(SurpriseEventType type) {
            return surprises.resolveForPiece(type, 0, 52);
        }
        SurpriseResolution apply(SurpriseEventType type) {
            return surprises.apply(plan(type), 0, 52, -1, 0);
        }
    }

    public static void main(String[] args) {
        Setup back = new Setup();
        SurpriseResolution backResult = back.apply(SurpriseEventType.BACK_3_SQUARES);
        assertThat(back.game.getPlayer(0).getPiece(0).getSteps() == 5,
                "Move-back strategy was not applied");
        assertThat(backResult.getAfterStep() == 5, "Wrong view position");
        System.out.println("PASS - move back 3 squares and view target");

        Setup castle = new Setup();
        castle.apply(SurpriseEventType.BACK_TO_CASTLE);
        Piece returned = castle.game.getPlayer(0).getPiece(0);
        assertThat(!returned.isOnBoard() && castle.game.getPiecesInCastle() == 4,
                "Castle count/state is out of sync");
        System.out.println("PASS - return to castle and piece count");

        Setup finish = new Setup();
        finish.apply(SurpriseEventType.GO_TO_FINISH);
        assertThat(finish.game.getPlayer(0).getPiece(0).isFinished(),
                "Direct finish was not applied");
        System.out.println("PASS - direct finish");

        Setup skip = new Setup();
        skip.apply(SurpriseEventType.LOSE_NEXT_TURN);
        assertThat(skip.game.isSkipNextTurnPending(0), "Skip was not recorded");
        skip.turns.passTurn(); // שחקן B מקבל תור
        assertThat(skip.game.getCurrentPlayer() == 1, "Expected player B");
        skip.turns.passTurn(); // שחקן A מדולג, B שוב
        assertThat(skip.game.getCurrentPlayer() == 1
                && !skip.game.isSkipNextTurnPending(0), "Next turn was not skipped once");
        System.out.println("PASS - skip next turn exactly once");

        Setup bonus = new Setup();
        bonus.apply(SurpriseEventType.EXTRA_ULTRABOOST_TURN);
        assertThat(bonus.turns.hasExtraTurn(), "Bonus turn was not requested");
        bonus.turns.grantExtraTurn();
        assertThat(bonus.turns.isUltraBoostRollPending()
                && bonus.turns.getBoostDieFaces() == 6, "UltraBoost is not active");
        assertThat(!bonus.turns.registerRollAndCheckThirdSix(6),
                "Bonus roll was wrongly rejected");
        bonus.turns.finishRoll(6, 3);
        assertThat(!bonus.turns.isUltraBoostRollPending(), "Bonus did not expire");
        System.out.println("PASS - immediate UltraBoost roll bypasses third-six penalty");

        Setup enemy = new Setup();
        enemy.game.getPlayer(1).getPiece(1).setOnBoard(true);
        enemy.game.getPlayer(1).getPiece(1).setSteps(10);
        assertThat(enemy.surprises.eligibleOpponents().contains(1),
                "Eligible opponent was not found");
        SurpriseResolution enemyResult = enemy.surprises.apply(
                enemy.plan(SurpriseEventType.MOVE_OPPONENT_BACK), 0, 52, 1, 5);
        assertThat(enemy.game.getPlayer(1).getPiece(1).getSteps() == 7
                && enemyResult.getAfterStep() == 7,
                "Opponent should move back ceil(5/2)=3 squares");
        assertThat(enemy.game.getCurrentPlayer() == 0, "Opponent changed active player");
        System.out.println("PASS - opponent moves ceil(die/2) backward");

        // SRS 3.2.4.3.5 - תנועה אחורה של יריב נעצרת בצעד 0 ולא מחזירה לטירה
        Setup nearStart = new Setup();
        Piece nearStartPiece = nearStart.game.getPlayer(1).getPiece(1);
        nearStartPiece.setOnBoard(true);
        nearStartPiece.setSteps(2);
        SurpriseResolution nearStartResult = nearStart.surprises.apply(
                nearStart.plan(SurpriseEventType.MOVE_OPPONENT_BACK), 0, 52, 1, 6);
        assertThat(nearStartPiece.getSteps() == 0 && nearStartPiece.isOnBoard()
                && nearStartResult.getAfterStep() == 0,
                "Opponent must stop at the start square, not return to the castle");

        Setup atStart = new Setup();
        Piece atStartPiece = atStart.game.getPlayer(1).getPiece(1);
        atStartPiece.setOnBoard(true);
        atStartPiece.setSteps(0);
        atStart.surprises.apply(atStart.plan(SurpriseEventType.MOVE_OPPONENT_BACK), 0, 52, 1, 6);
        assertThat(atStartPiece.getSteps() == 0 && atStartPiece.isOnBoard(),
                "Opponent on the start square must stay there");

        Setup homePath = new Setup();
        Piece homePathPiece = homePath.game.getPlayer(1).getPiece(1);
        homePathPiece.setInHomePath(true);
        homePathPiece.setSteps(1);
        homePath.surprises.apply(homePath.plan(SurpriseEventType.MOVE_OPPONENT_BACK), 0, 52, 1, 6);
        assertThat(homePathPiece.getSteps() == 0 && homePathPiece.isInHomePath()
                && !homePathPiece.isFinished(),
                "Opponent in the home path must move back inside it and stop at step 0");
        System.out.println("PASS - opponent backward move stops at step 0");

        // הזזת יריב שולחת התראת pieceMoved אחת בדיוק, כדי שהתצוגה תתעדכן
        Setup notify = new Setup();
        Piece notifyPiece = notify.game.getPlayer(1).getPiece(1);
        notifyPiece.setOnBoard(true);
        notifyPiece.setSteps(10);
        int[] pieceMovedCount = {0};
        notify.game.addObserver(event -> {
            if ("pieceMoved".equals(event.getPropertyName())) pieceMovedCount[0]++;
        });
        notify.surprises.apply(notify.plan(SurpriseEventType.MOVE_OPPONENT_BACK), 0, 52, 1, 4);
        assertThat(pieceMovedCount[0] == 1,
                "Opponent move must fire exactly one pieceMoved notification");
        System.out.println("PASS - opponent move notifies observers once");

        Setup noEnemy = new Setup();
        SurpriseResolution noTarget = noEnemy.apply(SurpriseEventType.MOVE_OPPONENT_BACK);
        assertThat(noTarget.getTitle().contains("NO TARGET"),
                "No-opponent edge case not handled");
        System.out.println("PASS - no opponent on the board");
        
        // SRS 3.2.7.3.1 - בחירת כלי ספציפי של היריב כשיש לו יותר מכלי אחד על הלוח
        Setup multiPiece = new Setup();
        multiPiece.game.getPlayer(1).getPiece(0).setOnBoard(true);
        multiPiece.game.getPlayer(1).getPiece(0).setSteps(12);
        multiPiece.game.getPlayer(1).getPiece(2).setOnBoard(true);
        multiPiece.game.getPlayer(1).getPiece(2).setSteps(15);
        assertThat(multiPiece.surprises.eligibleOpponentPieces(1).equals(java.util.List.of(0, 2)),
                "Eligible opponent pieces should list all on-board pieces");
        SurpriseResolution chosenResult = multiPiece.surprises.applyType(
                SurpriseEventType.MOVE_OPPONENT_BACK, 0, 52, 1, 2, 4);
        assertThat(multiPiece.game.getPlayer(1).getPiece(0).getSteps() == 12
                && multiPiece.game.getPlayer(1).getPiece(2).getSteps() == 13
                && chosenResult.getAffectedPiece() == 2,
                "Chosen opponent piece (index 2) should move back while piece 0 stays");
        boolean rejectedInvalidPiece = false;
        try {
            multiPiece.surprises.applyType(SurpriseEventType.MOVE_OPPONENT_BACK, 0, 52, 1, 1, 4);
        } catch (IllegalArgumentException expected) {
            rejectedInvalidPiece = true;
        }
        assertThat(rejectedInvalidPiece, "Off-board opponent piece must be rejected");
        System.out.println("PASS - specific opponent piece selection");
        checkViewFacingApi();
        System.out.println("All surprise controller integration checks passed.");
    }

    // Compare the enum-based View API with the existing plan-based API for every effect.
    private static void checkViewFacingApi() {
        EnumSet<SurpriseEventType> covered = EnumSet.noneOf(SurpriseEventType.class);
        Random seeds = new Random(42);
        for (int i = 0; i < 100 && covered.size() < SurpriseEventType.values().length; i++) {
            long seed = seeds.nextLong();
            Setup legacy = new Setup();
            Setup current = new Setup();
            for (Setup setup : new Setup[]{legacy, current}) {
                Piece opponent = setup.game.getPlayer(1).getPiece(1);
                opponent.setOnBoard(true);
                opponent.setSteps(10);
            }
            SurpriseController oldApi = new SurpriseController(legacy.game, legacy.move,
                    legacy.turns, new SurpriseEngine(new Random(seed)));
            SurpriseController viewApi = new SurpriseController(current.game, current.move,
                    current.turns, new SurpriseEngine(new Random(seed)));
            SurprisePlan plan = oldApi.drawForPiece(0, 52);
            SurpriseEventType type = viewApi.drawTypeForPiece(0, 52);
            assertThat(type == plan.getType(), "View API changed the drawn type");
            SurpriseResolution expected = oldApi.apply(plan, 0, 52, 1, 5);
            SurpriseResolution actual = viewApi.applyType(type, 0, 52, 1, 5);
            assertThat(expected.getType() == actual.getType()
                    && expected.getAffectedPlayer() == actual.getAffectedPlayer()
                    && expected.getAffectedPiece() == actual.getAffectedPiece()
                    && expected.getBeforeStep() == actual.getBeforeStep()
                    && expected.getAfterStep() == actual.getAfterStep()
                    && expected.getTitle().equals(actual.getTitle())
                    && expected.getDescription().equals(actual.getDescription()),
                    "View API changed the surprise result: " + type);
            covered.add(type);
        }
        assertThat(covered.size() == SurpriseEventType.values().length,
                "View API check must cover all surprise types");
        System.out.println("PASS - enum-based View API preserves all six surprise effects");
    }
}