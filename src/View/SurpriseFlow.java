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
            if (message != null) {
                GameSound.playCapture();
                captureNote.accept(message);
            }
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

        // Render the already-resolved outcome: do not roll again or reapply the effect.
        String[] names = game.getPlayerNames();
        String[] colors = game.getPlayerColors();
        int affected = outcome.getAffectedPlayer();
        if (affected < 0 || affected >= names.length || affected >= colors.length) {
            affected = game.getCurrentPlayerIndex();
        }
        SurpriseVisual visual = SurpriseVisual.fromResolution(outcome,
                BoardPanel.colorOf(colors[affected]), names[affected], die);
        SurpriseDialog dialog = new SurpriseDialog(owner, visual);
        dialog.setVisible(true);
        status.accept(outcome.getDescription());
        if (outcome.shouldClearHighlight()) {
            board.clearHighlight();
            if (outcome.shouldPassTurn()) passTurn.run();
            else endTurn.run();
        } else if (outcome.hasAnimatedMovement()) {
            int movedPlayer = outcome.getAffectedPlayer();
            int movedPiece = outcome.getAffectedPiece();
            Runnable afterMove = endTurnAfterCapture(movedPlayer, movedPiece);
            if (outcome.getAfterStep() != outcome.getBeforeStep()) {
                GameSound.playSteps(Math.abs(outcome.getAfterStep() - outcome.getBeforeStep()), 180);
            }
            if (movedPlayer == game.getCurrentPlayerIndex()) {
                board.animatePiece(movedPiece, outcome.getBeforeStep(),
                        outcome.getAfterStep(), afterMove);
            } else {
                board.animateOtherPlayerPiece(movedPlayer, movedPiece,
                        outcome.getBeforeStep(), outcome.getAfterStep(), afterMove);
            }
        } else {
            endTurn.run();
        }
    }
}