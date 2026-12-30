package Model;

import Enums.PieceState;
import Enums.SurpriseEventType;
import Enums.TutorialLesson;
import java.util.List;

/** Read-only practice state for the tutorial view. No live Game escapes the controller. */
public record TutorialSnapshot(TutorialLesson lesson, int lessonIndex, int lessonCount,
        Action action, Outcome outcome, int stepDie, int currentPlayer,
        int consecutiveSixes, int eligiblePawn, int destinationStep, int boostDie,
        int rolledSteps, int eventStep, PracticeQuestion question, String eventFeedback,
        SurpriseEventType revealedSurprise, List<Integer> opponentChoices, int opponentDie,
        boolean skipPending, boolean ultraBoostPending, boolean ultraBoostUsed, List<Pawn> pawns) {

    public TutorialSnapshot {
        pawns = List.copyOf(pawns);
        opponentChoices = List.copyOf(opponentChoices);
    }

    public enum Action { ROLL, SELECT_PAWN, ANSWER_QUESTION, REVEAL_SURPRISE, SELECT_OPPONENT, ROLL_OPPONENT_DIE, PLAY_PARTNER_TURN, CONTINUE, FINISHED }

    public enum Outcome {
        NONE, NEED_SIX, SELECT_CASTLE_PAWN, SELECT_BOARD_PAWN,
        EXTRA_ROLL, MOVE_COMPLETE, THIRD_SIX_CANCELLED,
        CAPTURED, PROTECTED, BLOCK_STOP, ZERO_BOOST, QUESTION_CORRECT, QUESTION_WRONG, SURPRISE_RESULT, ULTRABOOST_READY, ULTRABOOST_COMPLETE
    }

    public record PracticeQuestion(String text,String difficulty,List<String> options) {
        public PracticeQuestion { options=List.copyOf(options); }
    }

    /** Relative step on the pawn's own path, with CASTLE represented by its state. */
    public record Pawn(int player, int slot, PieceState state, int step) { }
}
