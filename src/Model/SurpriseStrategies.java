package Model;

import java.util.Objects;

import Enums.SurpriseEventType;

/**
 * המימושים הקונקרטיים של Strategy לכל אחד מסוגי ההפתעות.
 * כל אסטרטגיה אחראית הן על תכנון ההפתעה והן על ביצועה.
 */
public final class SurpriseStrategies {

    private SurpriseStrategies() {
    }

    // מאיץ את הכלי למשבצת הסיום.
    public static final class FinishPiece implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.GO_TO_FINISH;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            return new SurprisePlan(getType(), -1);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            if (!actions.finishActivePiece(pieceIndex)) {
                throw new IllegalStateException("Cannot finish surprise piece");
            }
            return new SurpriseOutcome(getType(), actor, pieceIndex, -1, -1,
                    "STRAIGHT TO HOME!", "Your piece reached the finish directly.");
        }
    }

    // מזיז כלי של יריב אחורה בחצי מתוצאת הקובייה (מעוגל כלפי מעלה).
    public static final class MoveOpponent implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.MOVE_OPPONENT_BACK;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            return new SurprisePlan(getType(), -1);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            if (!actions.hasEligibleOpponent()) {
                return new SurpriseOutcome(getType(), actor, pieceIndex, -1, -1,
                        "NO TARGET AVAILABLE", "No opponent has a piece on the board.");
            }
            if (!actions.isEligibleOpponent(opponentIndex)) {
                throw new IllegalArgumentException("Invalid surprise opponent");
            }
            if (normalDie < 1 || normalDie > 6) {
                throw new IllegalArgumentException("Normal die must be 1-6");
            }
            int distance = (normalDie + 1) / 2; // עיגול כלפי מעלה לפי ההוראות
            SurpriseActionHandler.OpponentMoveResult move =
                    actions.moveOpponentPieceBackward(opponentIndex, opponentPieceIndex, distance);
            String text = "Rolled " + normalDie + "; opponent moves back "
                    + (move.beforeStep() - move.afterStep()) + " squares."
                    + (move.stoppedByBlock() ? " A Double Block stops it." : "");
            return new SurpriseOutcome(getType(), opponentIndex, move.pieceIndex(),
                    move.beforeStep(), move.afterStep(), "OPPONENT DETOUR!", text);
        }
    }

    // מחזיר את הכלי הפעיל לטירה.
    public static final class ReturnToCastle implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.BACK_TO_CASTLE;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            return new SurprisePlan(getType(), -1);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            if (!actions.returnActivePieceToCastle(pieceIndex)) {
                throw new IllegalStateException("Cannot return piece to castle");
            }
            return new SurpriseOutcome(getType(), actor, pieceIndex, -1, -1,
                    "BACK TO THE CASTLE!", "Your piece returns to its castle.");
        }
    }

    // מחשב יעד לתנועה אחורה של 3 משבצות ומבצע אותה תוך כיבוד חסימה כפולה.
    public static final class MoveBackThree implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.BACK_3_SQUARES;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            int targetStep = Math.max(0, context.getCurrentStep() - 3);
            return new SurprisePlan(getType(), targetStep);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            int target = plan.getTargetStep();
            if (target != Math.max(0, startStep - 3)) {
                throw new IllegalArgumentException("Invalid movement plan");
            }
            int actualTarget = actions.moveActivePieceBackward(pieceIndex, target, routeSize);
            String text = actualTarget == target
                    ? "Your piece moves back " + (startStep - actualTarget) + " squares."
                    : actualTarget == startStep
                    ? "A Double Block stops your piece: it cannot move back."
                    : "A Double Block stops your piece after " + (startStep - actualTarget) + " squares.";
            return new SurpriseOutcome(getType(), actor, pieceIndex, startStep, actualTarget,
                    "A LITTLE DETOUR!", text);
        }
    }

    // מסמן הפסד התור הבא.
    public static final class SkipNextTurn implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.LOSE_NEXT_TURN;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            return new SurprisePlan(getType(), -1);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            actions.markSkipNextTurn(actor);
            return new SurpriseOutcome(getType(), actor, pieceIndex, -1, -1,
                    "MISS YOUR NEXT TURN!", "Your next turn will be skipped.");
        }
    }

    // מסמן תור נוסף מיידי עם קובייה רגילה ו-UltraBoost.
    public static final class ExtraTurnUltraBoost implements SurpriseStrategy {
        @Override
        public SurpriseEventType getType() {
            return SurpriseEventType.EXTRA_ULTRABOOST_TURN;
        }

        @Override
        public SurprisePlan createPlan(SurpriseContext context) {
            Objects.requireNonNull(context, "context");
            return new SurprisePlan(getType(), -1);
        }

        @Override
        public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
                int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
                int normalDie, SurpriseActionHandler actions) {
            actions.requestSurpriseExtraTurn();
            return new SurpriseOutcome(getType(), actor, pieceIndex, -1, -1,
                    "BONUS ULTRABOOST!", "Roll again immediately with UltraBoost (1-6).");
        }
    }
}