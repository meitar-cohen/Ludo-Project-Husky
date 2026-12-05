package Controller;

import java.util.ArrayList;
import java.util.List;
import Model.Game;
import Model.Piece;
import Model.SurpriseActionHandler;
import Model.SurpriseContext;
import Model.SurpriseEngine;
import Model.SurpriseOutcome;
import Model.SurprisePlan;
import Enums.Stage;
import Enums.SurpriseEventType;

/**
 * בקר הפתעות: מתאם בין המשחק לבין מנוע האסטרטגיות (SurpriseEngine).
 * אינו מכיל switch/if לפי סוג הפתעה — ההחלטה והביצוע מואצלים ל-Strategy המתאימה.
 */
public final class SurpriseController implements SurpriseActionHandler {
    private final Game game;
    private final MovementController movement;
    private final TurnController turns;
    private final SurpriseEngine engine;
    // the board rules (Double Block); null when the controller is used without a board
    private final GameController board;

    public SurpriseController(Game game, MovementController movement, TurnController turns) {
        this(game, movement, turns, new SurpriseEngine());
    }

    public SurpriseController(Game game, MovementController movement,
            TurnController turns, SurpriseEngine engine) {
        this(game, movement, turns, engine, null);
    }

    SurpriseController(Game game, MovementController movement,
            TurnController turns, SurpriseEngine engine, GameController board) {
        if (game == null || movement == null || turns == null || engine == null)
            throw new IllegalArgumentException("Surprise dependencies are required");
        this.game = game;
        this.movement = movement;
        this.turns = turns;
        this.engine = engine;
        this.board = board;
    }

    private int stopBeforeBlock(int playerIndex, int pieceIndex, int from, int to) {
        return board == null ? to : board.getStepsBeforeBlock(playerIndex, pieceIndex, from, to);
    }

    public SurprisePlan drawForPiece(int pieceIndex, int routeSize) {
        return engine.draw(context(pieceIndex, routeSize));
    }

    // נקודת כניסה דטרמיניסטית לצורכי בדיקות.
    public SurprisePlan resolveForPiece(SurpriseEventType type, int pieceIndex, int routeSize) {
        return engine.resolve(type, context(pieceIndex, routeSize));
    }

    public SurpriseEventType drawTypeForPiece(int pieceIndex, int routeSize) {
        return drawForPiece(pieceIndex, routeSize).getType();
    }

    public SurpriseResolution applyType(SurpriseEventType type, int pieceIndex,
            int routeSize, int opponentIndex, int normalDie) {
        return applyType(type, pieceIndex, routeSize, opponentIndex, -1, normalDie);
    }

    public SurpriseResolution applyType(SurpriseEventType type, int pieceIndex,
            int routeSize, int opponentIndex, int opponentPieceIndex, int normalDie) {
        if (type == null) {
            throw new IllegalArgumentException("Surprise type is required");
        }
        return apply(resolveForPiece(type, pieceIndex, routeSize),
                pieceIndex, routeSize, opponentIndex, opponentPieceIndex, normalDie);
    }

    private SurpriseContext context(int pieceIndex, int routeSize) {
        if (game.getStage() != Stage.BUSY || !game.selectPiece(pieceIndex))
            throw new IllegalStateException("Surprise requires an active moving piece");
        Piece piece = game.getSelectedPiece();
        if (!piece.isOnBoard() || piece.isFinished())
            throw new IllegalStateException("Surprise requires an on-board piece");
        return new SurpriseContext(piece.getSteps(), routeSize);
    }

    public List<Integer> eligibleOpponents() {
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < game.getPlayerCount(); i++) {
            if (i == game.getCurrentPlayer() || game.isPlayerFinished(i)) continue;
            for (int piece = 0; piece < Game.PIECES_PER_PLAYER; piece++) {
                if (game.getPlayer(i).getPiece(piece).isOnBoard()) {
                    result.add(i);
                    break;
                }
            }
        }
        return result;
    }

    /** מחזירה את אינדקסי הכלים של היריב הנמצאים על הלוח וניתנים להזזה בהפתעה. */
    public List<Integer> eligibleOpponentPieces(int opponentIndex) {
        List<Integer> result = new ArrayList<>();
        if (opponentIndex < 0 || opponentIndex >= game.getPlayerCount()
                || opponentIndex == game.getCurrentPlayer()
                || game.isPlayerFinished(opponentIndex)) {
            return result;
        }
        for (int piece = 0; piece < Game.PIECES_PER_PLAYER; piece++) {
            if (game.getPlayer(opponentIndex).getPiece(piece).isOnBoard()) {
                result.add(piece);
            }
        }
        return result;
    }

    /**
     * מפעילה את אסטרטגיית ההפתעה המתאימה ללא תנאים לפי סוג ההפתעה.
     */
    public SurpriseResolution apply(SurprisePlan plan, int pieceIndex,
            int routeSize, int opponentIndex, int normalDie) {
        return apply(plan, pieceIndex, routeSize, opponentIndex, -1, normalDie);
    }

    public SurpriseResolution apply(SurprisePlan plan, int pieceIndex,
            int routeSize, int opponentIndex, int opponentPieceIndex, int normalDie) {
        if (plan == null) throw new IllegalArgumentException("Missing surprise plan");
        SurpriseContext now = context(pieceIndex, routeSize);
        int actor = game.getCurrentPlayer();
        int start = now.getCurrentStep();

        SurpriseOutcome outcome = engine.execute(
                plan, actor, pieceIndex, start, routeSize,
                opponentIndex, opponentPieceIndex, normalDie, this);

        Piece activePiece = game.getPlayer(actor).getPiece(pieceIndex);
        boolean clearHighlight = !activePiece.isOnBoard() || activePiece.isFinished();
        boolean passTurn = clearHighlight && movement.isCurrentPlayerFinished();

        return new SurpriseResolution(
                outcome.type(),
                outcome.affectedPlayer(),
                outcome.affectedPiece(),
                outcome.beforeStep(),
                outcome.afterStep(),
                outcome.title(),
                outcome.description(),
                clearHighlight,
                passTurn);
    }

    // --- מימוש SurpriseActionHandler (פעולות המשחק עבור האסטרטגיות) ---

    @Override
    public boolean finishActivePiece(int pieceIndex) {
        return movement.finishPieceFromSurprise(pieceIndex);
    }

    @Override
    public boolean returnActivePieceToCastle(int pieceIndex) {
        return movement.returnPieceToCastleFromSurprise(pieceIndex);
    }

    @Override
    public int moveActivePieceBackward(int pieceIndex, int targetStep, int routeSize) {
        int actor = game.getCurrentPlayer();
        int start = game.getPlayer(actor).getPiece(pieceIndex).getSteps();
        int reached = stopBeforeBlock(actor, pieceIndex, start, targetStep);
        if (!movement.applyEventMovement(pieceIndex, reached, routeSize)) {
            throw new IllegalStateException("Cannot move backward");
        }
        return game.getPlayer(actor).getPiece(pieceIndex).getSteps();
    }

    @Override
    public void markSkipNextTurn(int actor) {
        turns.markSkipNextTurn(actor);
    }

    @Override
    public void requestSurpriseExtraTurn() {
        turns.requestSurpriseExtraTurn();
    }

    @Override
    public boolean hasEligibleOpponent() {
        return !eligibleOpponents().isEmpty();
    }

    @Override
    public boolean isEligibleOpponent(int opponentIndex) {
        return eligibleOpponents().contains(opponentIndex);
    }

    @Override
    public OpponentMoveResult moveOpponentPieceBackward(
            int opponentIndex, int opponentPieceIndex, int distance) {
        int chosen = -1;
        if (opponentPieceIndex >= 0) {
            if (opponentPieceIndex >= Game.PIECES_PER_PLAYER
                    || !game.getPlayer(opponentIndex).getPiece(opponentPieceIndex).isOnBoard()) {
                throw new IllegalArgumentException("Invalid surprise opponent piece");
            }
            chosen = opponentPieceIndex;
        } else {
            for (int i = 0; i < Game.PIECES_PER_PLAYER; i++) {
                if (game.getPlayer(opponentIndex).getPiece(i).isOnBoard()) {
                    chosen = i;
                    break;
                }
            }
        }
        if (chosen < 0) throw new IllegalStateException("Opponent target disappeared");
        Piece enemy = game.getPlayer(opponentIndex).getPiece(chosen);
        int before = enemy.getSteps();
        int wanted = Math.max(0, before - distance);
        int reached = stopBeforeBlock(opponentIndex, chosen, before, wanted);
        int after = movement.moveOpponentPieceBack(opponentIndex, chosen, before - reached);
        if (after < 0) throw new IllegalStateException("Cannot move opponent backward");
        return new OpponentMoveResult(chosen, before, after, reached != wanted);
    }
}