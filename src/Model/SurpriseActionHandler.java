package Model;

/**
 * ממשק פעולות משחק עבור אסטרטגיות ההפתעה.
 * שומר על הפרדת MVC כך שה-Model אינו תלוי ב-Controller.
 */
public interface SurpriseActionHandler {

    record OpponentMoveResult(int pieceIndex, int beforeStep, int afterStep, boolean stoppedByBlock) {
    }

    boolean finishActivePiece(int pieceIndex);

    boolean returnActivePieceToCastle(int pieceIndex);

    int moveActivePieceBackward(int pieceIndex, int targetStep, int routeSize);

    void markSkipNextTurn(int actor);

    void requestSurpriseExtraTurn();

    boolean hasEligibleOpponent();

    boolean isEligibleOpponent(int opponentIndex);

    OpponentMoveResult moveOpponentPieceBackward(int opponentIndex, int opponentPieceIndex, int distance);
}