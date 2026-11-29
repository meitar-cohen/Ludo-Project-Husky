package Tests;

public class SurpriseDoubleBlockIntegrationCheck {

}
package Tests;

import Controller.GameController;
import Controller.MovementController;
import Controller.SurpriseController;
import Controller.SurpriseResolution;
import Enums.Stage;
import Enums.SurpriseEventType;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.SurprisePlan;

/** Verifies SRS 3.2.3.3.7 / 3.2.5.3.3-4 for backward surprise movement. */
public final class SurpriseDoubleBlockIntegrationCheck {
    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }

    private static final class Setup {
        final Game game = new Game(new Player[]{
                new Player("A", "Green"), new Player("B", "Red")}, "Easy");
        final MovementController movement = new MovementController(game);
        final GameController controller = GameController.forTesting(game, movement);
        final SurpriseController surprises = controller.getSurpriseController();

        void place(int player, int piece, int step) {
            Piece p = game.getPlayer(player).getPiece(piece);
            p.setOnBoard(true);
            p.setSteps(step);
        }
        void greenBlock() {
            // Green step 10 is Red step 23 on the shared 52-cell route.
            place(0, 0, 10);
            place(0, 1, 10);
        }
    }

    public static void main(String[] args) {
        // A Red piece retreats from step 25 toward step 22, but step 23 is blocked.
        Setup ownBack = new Setup();
        ownBack.greenBlock();
        ownBack.place(1, 0, 25);
        ownBack.game.setCurrentPlayer(1);
        ownBack.game.setStage(Stage.BUSY);
        SurprisePlan plan = ownBack.surprises.resolveForPiece(
                SurpriseEventType.BACK_3_SQUARES, 0, 52);
        SurpriseResolution result = ownBack.surprises.apply(plan, 0, 52, -1, 0);
        check(ownBack.game.getPlayer(1).getPiece(0).getSteps() == 24,
                "BACK_3_SQUARES crossed opponent's Double Block");
        check(result.getAfterStep() == 24,
                "BACK_3_SQUARES result must report actual position for animation");
        System.out.println("PASS - backward surprise stops before a Double Block");

        // The player who owns the block triggers the surprise on an opponent piece.
        Setup opponentBack = new Setup();
        opponentBack.greenBlock();
        opponentBack.place(0, 2, 8);
        opponentBack.place(1, 0, 26);
        opponentBack.game.setCurrentPlayer(0);
        opponentBack.game.setStage(Stage.BUSY);
        SurprisePlan opponentPlan = opponentBack.surprises.resolveForPiece(
                SurpriseEventType.MOVE_OPPONENT_BACK, 2, 52);
        SurpriseResolution opponentResult = opponentBack.surprises.apply(
                opponentPlan, 2, 52, 1, 6);
        check(opponentBack.game.getPlayer(1).getPiece(0).getSteps() == 24,
                "MOVE_OPPONENT_BACK crossed the actor's Double Block");
        check(opponentResult.getAfterStep() == 24,
                "MOVE_OPPONENT_BACK result must report actual position");
        System.out.println("PASS - opponent backward surprise stops before a Double Block");

        // An incorrect answer also moves the active piece backward and must respect a block.
        Setup questionBack = new Setup();
        questionBack.greenBlock();
        questionBack.place(1, 0, 25);
        questionBack.game.setCurrentPlayer(1);
        questionBack.game.setStage(Stage.BUSY);
        check(questionBack.movement.applyEventMovement(0, 22, 52),
                "Question backward movement was not applied");
        check(questionBack.game.getPlayer(1).getPiece(0).getSteps() == 24,
                "Backward question movement crossed an opponent Double Block");
        System.out.println("PASS - incorrect-answer backward move respects Double Block");

        // Single piece is not a block; no premature stopping.
        Setup noBlock = new Setup();
        noBlock.place(0, 0, 10);
        noBlock.place(1, 0, 25);
        noBlock.game.setCurrentPlayer(1);
        noBlock.game.setStage(Stage.BUSY);
        SurprisePlan plainPlan = noBlock.surprises.resolveForPiece(
                SurpriseEventType.BACK_3_SQUARES, 0, 52);
        SurpriseResolution plainResult = noBlock.surprises.apply(plainPlan, 0, 52, -1, 0);
        check(plainResult.getAfterStep() == 22,
                "Single opponent piece incorrectly blocks a backward surprise");
        System.out.println("PASS - backward surprise remains unchanged without a block");
        System.out.println("All surprise Double Block integration checks passed.");
    }
}
