package Controller;

import Enums.RollAction;
import Enums.Stage;
import Enums.TutorialLesson;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.TutorialSnapshot;
import Model.TutorialSnapshot.Action;
import Model.TutorialSnapshot.Outcome;
import Model.TutorialSnapshot.Pawn;

import java.util.ArrayList;
import java.util.List;

/**
 * Guides scripted, hands-on practice using the production turn and movement rules.
 * Practice owns its model in memory; it never starts or resets the GameController
 * singleton, draws from the real question CSV, or writes game history.
 */
public final class TutorialController {
    private static final int INNER_ROUTE_SIZE = 52;
    private static final int STUDENT = 0;
    private static final TutorialLesson[] LESSONS = TutorialLesson.values();

    private int index;
    private Game game;
    private MovementController movement;
    private TurnController turns;
    private Action action;
    private Outcome outcome;
    private int stepDie;
    private int eligiblePawn;

    public TutorialController() {
        loadLesson(0);
    }

    /** Every lesson starts in its own repeatable position. */
    private void loadLesson(int lessonIndex) {
        index = lessonIndex;
        game = new Game(new Player[] {
            new Player("You", "Red"), new Player("Practice partner", "Blue")
        }, "Easy");
        movement = new MovementController(game);
        turns = new TurnController(game, movement);
        action = Action.ROLL;
        outcome = Outcome.NONE;
        stepDie = 0;
        eligiblePawn = -1;

        switch (LESSONS[index]) {
            case MOVE_PAWN, THREE_SIXES -> {
                Piece pawn = game.getPlayer(STUDENT).getPiece(0);
                pawn.setOnBoard(true);
                pawn.setSteps(0);
                game.setPiecesInCastle(3);
            }
            default -> { /* starting with all pawns in the castle */ }
        }
    }

    /** Rolls the fixed exercise die only when the instruction calls for it. */
    public boolean roll() {
        if (action != Action.ROLL) return false;

        stepDie = switch (LESSONS[index]) {
            case ROLL_DICE, MOVE_PAWN -> 4;
            case LEAVE_CASTLE, THREE_SIXES -> 6;
        };

        if (turns.registerRollAndCheckThirdSix(stepDie)) {
            turns.passTurn(); // just as in GameScreen, do not apply the cancelled roll
            complete(Outcome.THIRD_SIX_CANCELLED);
            return true;
        }
        RollAction result = turns.finishRoll(stepDie, 0);
        if (result == RollAction.NEED_SIX) {
            turns.passTurn();
            complete(Outcome.NEED_SIX);
            return true;
        }

        // In the three-sixes exercise the learner explicitly practises moving
        // the highlighted on-board pawn instead of bringing another pawn out.
        if (LESSONS[index] == TutorialLesson.THREE_SIXES && result == RollAction.TAKE_OUT) {
            if (!movement.chooseBoardMoveInsteadOfTakeOut()) {
                throw new IllegalStateException("Practice pawn cannot move");
            }
            result = RollAction.MOVE;
        }
        action = Action.SELECT_PAWN;
        eligiblePawn = 0;
        outcome = result == RollAction.TAKE_OUT
                ? Outcome.SELECT_CASTLE_PAWN : Outcome.SELECT_BOARD_PAWN;
        return true;
    }

    /** Rejects wrong players, pawns and out-of-order input without changing the model. */
    public boolean selectPawn(int player, int slot) {
        if (action != Action.SELECT_PAWN || player != STUDENT || slot != eligiblePawn) {
            return false;
        }
        if (game.getStage() == Stage.TAKE_OUT) {
            if (!movement.takeOutActivePiece(slot)) return false;
        } else if (game.getStage() == Stage.MOVE) {
            int target = movement.validatePieceMove(slot, INNER_ROUTE_SIZE);
            if (target < 0 || !movement.movePiece(slot, target, INNER_ROUTE_SIZE)) return false;
        } else {
            return false;
        }

        eligiblePawn = -1;
        if (turns.hasExtraTurn()) {
            turns.grantExtraTurn();
            if (LESSONS[index] == TutorialLesson.THREE_SIXES) {
                action = Action.ROLL;
                outcome = Outcome.EXTRA_ROLL;
            } else {
                complete(Outcome.EXTRA_ROLL);
            }
        } else {
            turns.passTurn();
            complete(Outcome.MOVE_COMPLETE);
        }
        return true;
    }

    private void complete(Outcome result) {
        outcome = result;
        action = Action.CONTINUE;
        eligiblePawn = -1;
    }

    /** The learner cannot skip an exercise using Next. */
    public boolean next() {
        if (action != Action.CONTINUE) return false;
        if (index + 1 == LESSONS.length) {
            action = Action.FINISHED;
        } else {
            loadLesson(index + 1);
        }
        return true;
    }

    /** Revisiting an exercise resets its scenario rather than restoring partial moves. */
    public boolean previous() {
        if (index == 0) return false;
        loadLesson(index - 1);
        return true;
    }

    public void retry() {
        loadLesson(index);
    }

    public TutorialSnapshot snapshot() {
        List<Pawn> pawns = new ArrayList<>();
        for (int player = 0; player < game.getPlayerCount(); player++) {
            for (int slot = 0; slot < Game.PIECES_PER_PLAYER; slot++) {
                Piece piece = game.getPlayer(player).getPiece(slot);
                pawns.add(new Pawn(player, slot, piece.getState(), piece.getSteps()));
            }
        }
        return new TutorialSnapshot(LESSONS[index], index, LESSONS.length,
                action, outcome, stepDie, game.getCurrentPlayer(),
                game.getConsecutiveSixes(), eligiblePawn, pawns);
    }
}
