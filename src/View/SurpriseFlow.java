package View;

import java.awt.Window;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JOptionPane;
import Controller.GameController;
import Controller.SurpriseController;
import Controller.SurpriseResolution;
import Controller.TurnController;
import Enums.SurpriseEventType;

/** מתאם תצוגה להפעלת הפתעות; אינו קובע חוקי משחק בעצמו. */
final class SurpriseFlow {
    private final GameController game;
    private final TurnController turns;
    private final BoardPanel board;
    private final int pieceIndex;
    private final Window owner;
    private final Runnable endTurn;
    private final Runnable passTurn;
    private final Consumer<String> status;
    private final Consumer<String> captureNote;

    SurpriseFlow(GameController game, TurnController turns, BoardPanel board,
            int pieceIndex, Window owner, Runnable endTurn,
            Runnable passTurn, Consumer<String> status,
            Consumer<String> captureNote) {
        this.game = game;
        this.turns = turns;
        this.board = board;
        this.pieceIndex = pieceIndex;
        this.owner = owner;
        this.endTurn = endTurn;
        this.passTurn = passTurn;
        this.status = status;
        this.captureNote = captureNote;
    }

    // SRS 3.2.3.3.7 - תזוזה שנגרמה מהפתעה מפעילה גם את חוק האכילה
    private Runnable endTurnAfterCapture(int player, int piece) {
        return () -> {
            // the capture is shown as a kick, and the turn ends when it is over
            String message = board.resolveCapture(player, piece, endTurn);
            if (message != null) captureNote.accept(message);
            else endTurn.run();
        };
    }

    void run() {
        SurpriseController controller = game.getSurpriseController();
        SurpriseEventType type = controller.drawTypeForPiece(pieceIndex,
                board.getActiveRouteSize(pieceIndex));
        int opponent = -1;
        int opponentPiece = -1;
        int die = 0;
        if (type == SurpriseEventType.MOVE_OPPONENT_BACK) {
            List<Integer> players = controller.eligibleOpponents();
            if (!players.isEmpty()) {
                String[] names = game.getPlayerNames();
                String[] choices = players.stream().map(i -> names[i]).toArray(String[]::new);
                int choice = JOptionPane.showOptionDialog(owner,
                        "Choose an opponent to move backward:", "Surprise - Opponent",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                        null, choices, choices[0]);
                // גם בסגירת תיבת הבחירה ההפתעה חייבת להתבצע.
                opponent = players.get(choice < 0 ? 0 : choice);
                List<Integer> enemyPieces = controller.eligibleOpponentPieces(opponent);
                if (enemyPieces.size() == 1) {
                    opponentPiece = enemyPieces.get(0);
                } else if (enemyPieces.size() > 1) {
                    String[] pieceChoices = enemyPieces.stream()
                            .map(p -> "Piece " + (p + 1))
                            .toArray(String[]::new);
                    int pieceChoice = JOptionPane.showOptionDialog(owner,
                            "Choose which piece of " + names[opponent] + " to move backward:",
                            "Surprise - Opponent Piece",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                            null, pieceChoices, pieceChoices[0]);
                    opponentPiece = enemyPieces.get(pieceChoice < 0 ? 0 : pieceChoice);
                }
                die = turns.rollStepDie();
            }
        }
        SurpriseResolution outcome = controller.applyType(type, pieceIndex,
                board.getActiveRouteSize(pieceIndex), opponent, opponentPiece, die);

        SurpriseDialog dialog = new SurpriseDialog(owner,
                outcome.getTitle(), heading(type), outcome.getDescription());
        dialog.setVisible(true);
        status.accept(outcome.getDescription());
        switch (type) {
            case GO_TO_FINISH:
                board.clearHighlight();
                if (game.getMovementController().isCurrentPlayerFinished()) passTurn.run();
                else endTurn.run();
                break;
            case BACK_TO_CASTLE:
                board.clearHighlight();
                endTurn.run();
                break;
            case BACK_3_SQUARES:
                board.animatePiece(pieceIndex, outcome.getBeforeStep(),
                        outcome.getAfterStep(),
                        endTurnAfterCapture(game.getCurrentPlayerIndex(), pieceIndex));
                break;
            case MOVE_OPPONENT_BACK:
                if (outcome.hasAnimatedMovement()) {
                    board.animateOtherPlayerPiece(outcome.getAffectedPlayer(),
                            outcome.getAffectedPiece(), outcome.getBeforeStep(),
                            outcome.getAfterStep(),
                            endTurnAfterCapture(outcome.getAffectedPlayer(),
                                    outcome.getAffectedPiece()));
                } else {
                    endTurn.run();
                }
                break;
            case LOSE_NEXT_TURN:
            case EXTRA_ULTRABOOST_TURN:
                endTurn.run();
                break;
            default:
                throw new IllegalStateException("Unknown surprise effect");
        }
    }

    private static String heading(SurpriseEventType type) {
        return switch (type) {
            case GO_TO_FINISH -> "INSTANT FINISH";
            case MOVE_OPPONENT_BACK -> "OPPONENT MOVEMENT";
            case BACK_TO_CASTLE -> "RETURN TO CASTLE";
            case BACK_3_SQUARES -> "BACK 3 SQUARES";
            case LOSE_NEXT_TURN -> "SKIP NEXT TURN";
            case EXTRA_ULTRABOOST_TURN -> "ULTRA BOOST ROLL";
        };
    }
}