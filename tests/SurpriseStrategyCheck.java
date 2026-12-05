import Enums.SurpriseEventType;
import Model.SurpriseActionHandler;
import Model.SurpriseContext;
import Model.SurpriseEngine;
import Model.SurpriseOutcome;
import Model.SurprisePlan;

/** בדיקות יחידה לכל שש אסטרטגיות ההפתעה (תכנון וביצוע בבידוד מהבקר). */
public final class SurpriseStrategyCheck {
    private SurpriseStrategyCheck() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expectInvalid(Runnable task, String message) {
        try {
            task.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    /** Stub של SurpriseActionHandler לבדיקת ביצוע האסטרטגיות ללא תלות ב-Controller. */
    private static final class StubActionHandler implements SurpriseActionHandler {
        boolean finished;
        boolean returnedToCastle;
        int movedBackTo = -1;
        int skippedActor = -1;
        boolean extraTurnRequested;
        boolean hasOpponent = true;
        int lastOpponentDistance = -1;

        @Override
        public boolean finishActivePiece(int pieceIndex) {
            finished = true;
            return true;
        }

        @Override
        public boolean returnActivePieceToCastle(int pieceIndex) {
            returnedToCastle = true;
            return true;
        }

        @Override
        public int moveActivePieceBackward(int pieceIndex, int targetStep, int routeSize) {
            movedBackTo = targetStep;
            return targetStep;
        }

        @Override
        public void markSkipNextTurn(int actor) {
            skippedActor = actor;
        }

        @Override
        public void requestSurpriseExtraTurn() {
            extraTurnRequested = true;
        }

        @Override
        public boolean hasEligibleOpponent() {
            return hasOpponent;
        }

        @Override
        public boolean isEligibleOpponent(int opponentIndex) {
            return hasOpponent && opponentIndex == 1;
        }

        @Override
        public OpponentMoveResult moveOpponentPieceBackward(
                int opponentIndex, int opponentPieceIndex, int distance) {
            lastOpponentDistance = distance;
            int piece = opponentPieceIndex >= 0 ? opponentPieceIndex : 2;
            return new OpponentMoveResult(piece, 10, 10 - distance, false);
        }
    }

    public static void main(String[] args) {
        SurpriseEngine engine = new SurpriseEngine();
        SurpriseContext context = new SurpriseContext(12, 52);
        for (SurpriseEventType type : SurpriseEventType.values()) {
            SurprisePlan plan = engine.resolve(type, context);
            check(plan.getType() == type, "Wrong strategy for " + type);
            if (type != SurpriseEventType.BACK_3_SQUARES) {
                check(plan.getTargetStep() == -1,
                        "Unexpected numeric target for " + type);
            }
            System.out.println("PASS - strategy: " + type);
        }

        // תנועה אחורה בקצה המסלול: אסור לקבל אינדקס שלילי.
        check(engine.resolve(SurpriseEventType.BACK_3_SQUARES,
                new SurpriseContext(12, 52)).getTargetStep() == 9,
                "Backward movement should use three steps");
        check(engine.resolve(SurpriseEventType.BACK_3_SQUARES,
                new SurpriseContext(1, 52)).getTargetStep() == 0,
                "Backward movement should stop at zero");
        check(engine.resolve(SurpriseEventType.BACK_3_SQUARES,
                new SurpriseContext(0, 52)).getTargetStep() == 0,
                "Backward movement should stay at zero");

        expectInvalid(() -> new SurpriseContext(-1, 52), "Negative step accepted");
        expectInvalid(() -> new SurpriseContext(52, 52), "Out-of-range step accepted");
        expectInvalid(() -> new SurpriseContext(0, 0), "Zero-sized route accepted");
        expectInvalid(() -> engine.resolve(null, context), "Null surprise type accepted");

        System.out.println("PASS - backward movement and invalid context");

        // בדיקת ביצוע (execute) ישיר של כל 6 האסטרטגיות דרך SurpriseActionHandler.
        StubActionHandler stub = new StubActionHandler();

        SurpriseOutcome finishOut = engine.execute(
                engine.resolve(SurpriseEventType.GO_TO_FINISH, context),
                0, 1, 12, 52, -1, 0, stub);
        check(stub.finished && finishOut.type() == SurpriseEventType.GO_TO_FINISH,
                "FinishPiece strategy did not execute");

        SurpriseOutcome castleOut = engine.execute(
                engine.resolve(SurpriseEventType.BACK_TO_CASTLE, context),
                0, 1, 12, 52, -1, 0, stub);
        check(stub.returnedToCastle && castleOut.type() == SurpriseEventType.BACK_TO_CASTLE,
                "ReturnToCastle strategy did not execute");

        SurpriseOutcome backOut = engine.execute(
                engine.resolve(SurpriseEventType.BACK_3_SQUARES, context),
                0, 1, 12, 52, -1, 0, stub);
        check(stub.movedBackTo == 9 && backOut.beforeStep() == 12 && backOut.afterStep() == 9,
                "MoveBackThree strategy did not execute properly");

        SurpriseOutcome skipOut = engine.execute(
                engine.resolve(SurpriseEventType.LOSE_NEXT_TURN, context),
                0, 1, 12, 52, -1, 0, stub);
        check(stub.skippedActor == 0 && skipOut.type() == SurpriseEventType.LOSE_NEXT_TURN,
                "SkipNextTurn strategy did not execute");

        SurpriseOutcome extraOut = engine.execute(
                engine.resolve(SurpriseEventType.EXTRA_ULTRABOOST_TURN, context),
                0, 1, 12, 52, -1, 0, stub);
        check(stub.extraTurnRequested && extraOut.type() == SurpriseEventType.EXTRA_ULTRABOOST_TURN,
                "ExtraTurnUltraBoost strategy did not execute");

        SurpriseOutcome oppOut = engine.execute(
                engine.resolve(SurpriseEventType.MOVE_OPPONENT_BACK, context),
                0, 1, 12, 52, 1, 5, stub);
        check(stub.lastOpponentDistance == 3 && oppOut.affectedPlayer() == 1
                && oppOut.beforeStep() == 10 && oppOut.afterStep() == 7,
                "MoveOpponent strategy did not calculate ceil(die/2)");

        stub.hasOpponent = false;
        SurpriseOutcome noOppOut = engine.execute(
                engine.resolve(SurpriseEventType.MOVE_OPPONENT_BACK, context),
                0, 1, 12, 52, -1, 0, stub);
        check("NO TARGET AVAILABLE".equals(noOppOut.title()),
                "MoveOpponent should handle missing eligible opponents");

        expectInvalid(() -> engine.execute(null, 0, 1, 12, 52, -1, 0, stub),
                "Null surprise plan accepted");

        stub.hasOpponent = true;
        SurpriseOutcome specificPieceOut = engine.execute(
                engine.resolve(SurpriseEventType.MOVE_OPPONENT_BACK, context),
                0, 1, 12, 52, 1, 3, 4, stub);
        check(specificPieceOut.affectedPiece() == 3 && stub.lastOpponentDistance == 2,
                "MoveOpponent strategy should forward chosen opponent piece index");
        
        System.out.println("PASS - direct strategy execution for all 6 strategies");
        System.out.println("All surprise strategy checks passed.");
    }
}