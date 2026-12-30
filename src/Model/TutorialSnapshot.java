package Model;

import Enums.PieceState;
import Enums.TutorialLesson;
import java.util.List;

/** Read-only practice state for the tutorial view. No live Game escapes the controller. */
public record TutorialSnapshot(TutorialLesson lesson, int lessonIndex, int lessonCount,
        Action action, Outcome outcome, int stepDie, int currentPlayer,
        int consecutiveSixes, int eligiblePawn, int destinationStep, List<Pawn> pawns) {

    public TutorialSnapshot {
        pawns = List.copyOf(pawns);
    }

    public enum Action { ROLL, SELECT_PAWN, CONTINUE, FINISHED }

    public enum Outcome {
        NONE, NEED_SIX, SELECT_CASTLE_PAWN, SELECT_BOARD_PAWN,
        EXTRA_ROLL, MOVE_COMPLETE, THIRD_SIX_CANCELLED,
        CAPTURED, PROTECTED, BLOCK_STOP
    }

    /** Relative step on the pawn's own path, with CASTLE represented by its state. */
    public record Pawn(int player, int slot, PieceState state, int step) { }
}
