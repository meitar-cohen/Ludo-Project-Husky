package Tests;

import java.util.List;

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

/** בדיקות מקרי קצה למנגנון ההפתעות, ללא פתיחת משחק. */
public final class SurpriseBoundaryCasesCheck {

    private SurpriseBoundaryCasesCheck() { }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void mustReject(Runnable action, String message) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    private static final class Setup {
        final Game game = new Game(new Player[]{
                new Player("A", "Green"), new Player("B", "Red")
        }, "Medium");
        final MovementController movement = new MovementController(game);
        final TurnController turns = new TurnController(game, movement);
        final SurpriseController controller = new SurpriseController(game, movement, turns);

        Setup(int startStep) {
            Piece actor = game.getPlayer(0).getPiece(0);
            actor.setOnBoard(true);
            actor.setSteps(startStep);
            game.setPiecesInCastle(3);
            game.setStage(Stage.BUSY);
        }

        SurprisePlan plan(SurpriseEventType type) {
            return controller.resolveForPiece(type, 0, 52);
        }

        SurpriseResolution apply(SurpriseEventType type, int opponent, int die) {
            return controller.apply(plan(type), 0, 52, opponent, die);
        }

        void putOpponentAt(int step) {
            Piece enemy = game.getPlayer(1).getPiece(0);
            enemy.setOnBoard(true);
            enemy.setSteps(step);
        }
    }

    public static void main(String[] args) {
        // גם ממש בתחילת המסלול אין תנועה לאינדקס שלילי.
        for (int start = 0; start <= 5; start++) {
            Setup setup = new Setup(start);
            SurpriseResolution result = setup.apply(SurpriseEventType.BACK_3_SQUARES, -1, 0);
            int expected = Math.max(0, start - 3);
            check(result.getAfterStep() == expected
                    && setup.game.getPlayer(0).getPiece(0).getSteps() == expected,
                    "Backward movement failed at step " + start);
        }
        System.out.println("PASS - backward movement remains within route boundaries");

        // לכל ערך קובייה מאמתים עיגול כלפי מעלה ותנועה של כלי היריב בלבד.
        for (int die = 1; die <= 6; die++) {
            Setup setup = new Setup(8);
            setup.putOpponentAt(10);
            SurpriseResolution result = setup.apply(SurpriseEventType.MOVE_OPPONENT_BACK, 1, die);
            int expected = 10 - ((die + 1) / 2);
            check(result.getAffectedPlayer() == 1
                    && result.getAffectedPiece() == 0
                    && result.getAfterStep() == expected
                    && setup.game.getPlayer(1).getPiece(0).getSteps() == expected
                    && setup.game.getPlayer(0).getPiece(0).getSteps() == 8
                    && setup.game.getCurrentPlayer() == 0,
                    "Opponent movement failed for die=" + die);
        }
        Setup nearStart = new Setup(8);
        nearStart.putOpponentAt(1);
        check(nearStart.apply(SurpriseEventType.MOVE_OPPONENT_BACK, 1, 6).getAfterStep() == 0,
                "Opponent movement passed the start of the route");
        System.out.println("PASS - all six die values and opponent route boundary");

        // ללא כלי יריב על הלוח אין בחירה שגויה ואין שינוי תור.
        Setup noOpponent = new Setup(8);
        SurpriseResolution noTarget = noOpponent.apply(SurpriseEventType.MOVE_OPPONENT_BACK, -1, 0);
        check(noTarget.getTitle().contains("NO TARGET")
                && noOpponent.game.getCurrentPlayer() == 0,
                "Missing opponent was not handled safely");
        System.out.println("PASS - no available opponent is handled safely");

        // קלטים שגויים נדחים בלי לשנות את מיקום הכלים.
        Setup invalid = new Setup(8);
        invalid.putOpponentAt(10);
        mustReject(() -> invalid.apply(SurpriseEventType.MOVE_OPPONENT_BACK, -1, 5),
                "Invalid opponent was accepted");
        mustReject(() -> invalid.apply(SurpriseEventType.MOVE_OPPONENT_BACK, 1, 0),
                "Die zero was accepted");
        mustReject(() -> invalid.apply(SurpriseEventType.MOVE_OPPONENT_BACK, 1, 7),
                "Die seven was accepted");
        mustReject(() -> invalid.controller.apply(
                        new SurprisePlan(SurpriseEventType.BACK_3_SQUARES, 7),
                        0, 52, -1, 0),
                "Incorrect backward movement target was accepted");
        check(invalid.game.getPlayer(0).getPiece(0).getSteps() == 8
                && invalid.game.getPlayer(1).getPiece(0).getSteps() == 10,
                "Invalid input unexpectedly changed game state");
        System.out.println("PASS - invalid inputs rejected without moving pieces");

        // ההפתעה מופעלת רק על כלי חוקי במהלך שלב התנועה.
        Setup wrongStage = new Setup(8);
        wrongStage.game.setStage(Stage.ROLL);
        mustReject(() -> wrongStage.controller.resolveForPiece(
                        SurpriseEventType.BACK_3_SQUARES, 0, 52),
                "Surprise was accepted outside BUSY stage");
        Setup invalidPiece = new Setup(8);
        mustReject(() -> invalidPiece.controller.resolveForPiece(
                        SurpriseEventType.BACK_TO_CASTLE, 4, 52),
                "Invalid piece index was accepted");
        System.out.println("PASS - surprise requires a legal active piece and stage");
        checkMultipleOpponents();
        System.out.println("All surprise boundary case checks passed.");
    }

    /** SRS 3.2.7.3.2: only eligible opponents may be chosen in multiplayer games. */
    private static void checkMultipleOpponents() {
        String[] colors = {"Green", "Red", "Blue", "Yellow"};
        for (int count = 3; count <= 4; count++) {
            Player[] players = new Player[count];
            for (int i = 0; i < count; i++) {
                players[i] = new Player("P" + i, colors[i]);
            }
            Game game = new Game(players, "Easy");
            MovementController movement = new MovementController(game);
            SurpriseController controller = new SurpriseController(game, movement,
                    new TurnController(game, movement));
            game.setCurrentPlayer(0);
            game.setStage(Stage.BUSY);
            players[0].getPiece(0).setOnBoard(true);
            players[0].getPiece(0).setSteps(8);
            game.setPiecesInCastle(0, 3);
            check(controller.eligibleOpponents().isEmpty(),
                    "Current player and castle-only opponents must be excluded");

            for (int i = 1; i < count; i++) {
                players[i].getPiece(0).setOnBoard(true);
                players[i].getPiece(0).setSteps(12 + i);
                game.setPiecesInCastle(i, 3);
            }
            List<Integer> expected = count == 3 ? List.of(1, 2) : List.of(1, 2, 3);
            check(controller.eligibleOpponents().equals(expected),
                    "Every eligible opponent must appear exactly once");

            int target = count - 1;
            SurpriseResolution result = controller.applyType(
                    SurpriseEventType.MOVE_OPPONENT_BACK, 0, 52, target, 5);
            check(result.getAffectedPlayer() == target && result.getAfterStep() == 12 + target - 3,
                    "The selected opponent must be moved back by ceil(5/2)");
            for (int i = 0; i < count; i++) {
                int step = i == 0 ? 8 : 12 + i - (i == target ? 3 : 0);
                check(players[i].getPiece(0).getSteps() == step,
                        "A non-selected piece moved or the target was not moved correctly");
            }

            // A player who finished all pieces is no longer eligible.
            for (int i = 0; i < Game.PIECES_PER_PLAYER; i++) players[1].getPiece(i).finish();
            game.setPiecesInCastle(1, 0);
            game.setPlayerFinished(1, true);
            expected = count == 3 ? List.of(2) : List.of(2, 3);
            check(controller.eligibleOpponents().equals(expected),
                    "Finished player must be excluded");
            mustReject(() -> controller.applyType(SurpriseEventType.MOVE_OPPONENT_BACK,
                    0, 52, 1, 4), "Finished opponent was accepted");
            check(players[target].getPiece(0).getSteps() == 12 + target - 3,
                    "Rejecting a finished opponent changed another piece");
            System.out.println("PASS - " + count + " players: eligible opponents and selected target");
        }
    }

}