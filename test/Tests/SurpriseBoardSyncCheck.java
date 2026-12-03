package Tests;

import javax.swing.SwingUtilities;
import Controller.GameController;
import Controller.MovementController;
import Enums.Stage;
import Enums.SurpriseEventType;
import Model.Game;
import Model.Player;
import View.BoardPanel;

/** בדיקת סנכרון מודל-לוח להפתעות שלא דורשות משחק ידני. */
public final class SurpriseBoardSyncCheck {
    private static void check(boolean condition, String text) {
        if (!condition) throw new AssertionError(text);
    }

    private static final class Setup {
        final Game game = new Game(new Player[]{new Player("A", "Green"),
                new Player("B", "Red")}, "Medium");
        final MovementController movement = new MovementController(game);
        final GameController controller = TestPlayers.controllerFor(game, movement);
        final BoardPanel board = new BoardPanel(controller);

        Setup() {
            game.setStage(Stage.TAKE_OUT);
            check(board.placeActivePieceOnStart(0), "View failed to take out piece");
            check(movement.takeOutActivePiece(0), "Model failed to take out piece");
            game.setStage(Stage.BUSY);
        }
    }

    public static void main(String[] args) throws Exception {
        // Run Swing operations and synchronous Observer updates on the EDT.
        SwingUtilities.invokeAndWait(SurpriseBoardSyncCheck::checkBoardSynchronization);
    }

    private static void checkBoardSynchronization() {
        Setup castle = new Setup();
        try {
            castle.controller.getSurpriseController().apply(
                    castle.controller.getSurpriseController().resolveForPiece(
                            SurpriseEventType.BACK_TO_CASTLE, 0, 64), 0, 64, -1, 0);
            check(castle.board.showActivePieceReturnedToCastle(0),
                    "View could not return piece to castle");
            check(castle.board.hasPieceInCastle()
                    && castle.game.getPiecesInCastle() == 4,
                    "Castle state out of sync");
            System.out.println("PASS - castle model and board synchronization");
        } finally {
            castle.board.removeObservers();
        }

        Setup finish = new Setup();
        try {
            finish.controller.getSurpriseController().apply(
                    finish.controller.getSurpriseController().resolveForPiece(
                            SurpriseEventType.GO_TO_FINISH, 0, 64), 0, 64, -1, 0);
            check(finish.board.showActivePieceFinished(0),
                    "View could not finish piece");
            check(finish.board.isActivePieceFinished(0)
                    && finish.game.getPlayer(0).getPiece(0).isFinished(),
                    "Finish state out of sync");
            System.out.println("PASS - finish model and board synchronization");
        } finally {
            finish.board.removeObservers();
        }
        System.out.println("All surprise board synchronization checks passed.");
    }
}