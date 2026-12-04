package Controller;

import java.awt.Color;
import Enums.Stage;
import Model.Game;
import Model.Piece;
import Model.Player;

/**
 * בקר פעולות וחוקי תנועה של כלים.
 */
public class MovementController {
    private final Game game;

    /**
     * Resolves Double Block collisions using the board geometry owned by GameController.
     * Injecting this resolver keeps MovementController independent of the View and of
     * the GameController singleton (including in isolated tests).
     */
    @FunctionalInterface
    public interface BlockResolver {
        int lastFreeStep(int playerIndex, int pieceIndex, int fromStep, int toStep);
    }

    private BlockResolver blockResolver;

    public void setBlockResolver(BlockResolver resolver) {
        this.blockResolver = resolver;
    }

    private int resolveBlock(int playerIndex, int pieceIndex, int fromStep, int toStep) {
        return blockResolver == null ? toStep
                : blockResolver.lastFreeStep(playerIndex, pieceIndex, fromStep, toStep);
    }

    public MovementController(Game game) {
        this.game = game;
    }

    public boolean canTakeOutActivePiece(int slot) {
        return game.getStage() == Stage.TAKE_OUT
                && slot >= 0
                && slot < Game.PIECES_PER_PLAYER
                && game.hasPieceInCastle()
                && !game.getPlayer(game.getCurrentPlayer()).getPiece(slot).isOnBoard()
                // a piece that already reached the finish is not in the castle
                && !game.getPlayer(game.getCurrentPlayer()).getPiece(slot).isFinished();
    }

    public boolean takeOutActivePiece(int slot) {
        if (!canTakeOutActivePiece(slot) || !game.selectPiece(slot)) {
            return false;
        }
        game.getSelectedPiece().setOnBoard(true);
        game.getSelectedPiece().setSteps(0);
        game.getSelectedPiece().setInInnerPath(false);
        game.getSelectedPiece().setInMiddlePath(false);
        game.getSelectedPiece().setInHomePath(false);
        game.setPiecesInCastle(game.getPiecesInCastle() - 1);
        game.setStage(Stage.ROLL);
        return true;
    }

    public boolean canChooseBoardMoveInsteadOfTakeOut() {
        return game.getStage() == Stage.TAKE_OUT
                && game.getLastStepDie() == 6
                && game.getPlayer(game.getCurrentPlayer()).hasPieceOnBoard()
                && (game.getPendingSteps() > 0
                    || hasAvailableHomePathMove(game.getLastStepDie()));
    }

    public boolean chooseBoardMoveInsteadOfTakeOut() {
        if (!canChooseBoardMoveInsteadOfTakeOut()) {
            return false;
        }
        game.setStage(Stage.MOVE);
        return true;
    }

    public boolean hasPieceInCastle() {
        return game.hasPieceInCastle();
    }

    public boolean hasPieceOnBoard() {
        return game.getPlayer(game.getCurrentPlayer()).hasPieceOnBoard();
    }

    public int getActivePieceStep() {
        return game.getSelectedPiece().getSteps();
    }

    public int getPieceStep(int pieceIndex) {
        if (!game.selectPiece(pieceIndex)) {
            return -1;
        }
        return game.getSelectedPiece().getSteps();
    }


	 // שמירת התאימות למתודה הישנה של תנועה בצעד אחד
	 public int getAnswerMoveTarget(boolean correct, int routeSize) {
	     return getAnswerMoveTarget(correct, 1, routeSize);
	 }
	
	 // חישוב יעד התנועה לפי מספר צעדי השאלה
	 public int getAnswerMoveTarget(
	         boolean correct, int questionSteps, int routeSize) {
	
	     // אימות טווח הצעדים החוקי של שאלות
	     if (questionSteps < 1 || questionSteps > 3) {
	         throw new IllegalArgumentException(
	                 "Question movement must be 1-3 steps");
	     }
	
	     // מיקום הכלי הנוכחי
	     int current = game.getSelectedPiece().getSteps();
	
	     // תשובה נכונה מקדמת ותשובה שגויה מחזירה אחורה
	     int change = correct ? questionSteps : -questionSteps;
	
	     // תנועה אחורה נעצרת במשבצת ההתחלה, ולא מחזירה את הכלי לטירה
	     int target = correct
	             ? getClockwiseTarget(current, change)
	             : Math.max(0, getClockwiseTarget(current, change));
	
	     // שמירת ההתנהגות הקיימת בגבולות המסלול
	     return target >= 0 && target < routeSize
	             ? target : current;
	 }


    // SRS 3.2.4.3.5 - תנועה אחורה של כלי יריב נעצרת בצעד 0 ולא מחזירה לטירה
    public int moveOpponentPieceBack(int opponentIndex, int pieceIndex, int distance) {
        if (game.getStage() != Stage.BUSY
                || opponentIndex < 0 || opponentIndex >= game.getPlayerCount()
                || opponentIndex == game.getCurrentPlayer()
                || pieceIndex < 0 || pieceIndex >= Game.PIECES_PER_PLAYER
                || distance < 0) {
            return -1;
        }
        Piece piece = game.getPlayer(opponentIndex).getPiece(pieceIndex);
        if (!piece.isOnBoard() || piece.isFinished()) {
            return -1;
        }
        int start = piece.getSteps();
        int target = Math.max(0, start - distance);
        target = resolveBlock(opponentIndex, pieceIndex, start, target);
        piece.setSteps(target);
        game.notifyObservers("pieceMoved");
        return target;
    }

    public int getMoveStepsForSelectedPiece() {
        return game.getSelectedPiece().isInHomePath()
                ? game.getLastStepDie() : game.getPendingSteps();
    }

    public boolean isPieceSelectionLegal(int pieceIndex) {
        if (game.getStage() != Stage.MOVE
                || !game.selectPiece(pieceIndex)
                || !game.getSelectedPiece().isOnBoard()
                || game.getSelectedPiece().isFinished()) {
            return false;
        }
        return getMoveStepsForSelectedPiece() > 0;
    }

    public int validatePieceMove(int pieceIndex, int routeSize) {
        if (!isPieceSelectionLegal(pieceIndex)) {
            return -1;
        }
        int currentStep = game.getSelectedPiece().getSteps();
        int steps = getMoveStepsForSelectedPiece();
        return isClockwiseMoveAllowed(currentStep, steps, routeSize)
                ? getClockwiseTarget(currentStep, steps) : -1;
    }

    public boolean movePiece(int pieceIndex, int targetStep, int routeSize) {
        if (!isPieceSelectionLegal(pieceIndex)
                || targetStep < 0 || targetStep >= routeSize) {
            return false;
        }
        game.getSelectedPiece().setSteps(targetStep);
        game.setStage(Stage.BUSY);
        return true;
    }

    public boolean applyEventMovement(int pieceIndex, int targetStep,
                                      int routeSize) {
        if (game.getStage() != Stage.BUSY
                || !game.selectPiece(pieceIndex)
                || !game.getSelectedPiece().isOnBoard()
                || targetStep < 0 || targetStep >= routeSize) {
            return false;
        }
        int start = game.getSelectedPiece().getSteps();
        // Forward movement is already checked by GameScreen; resolve backward event movement here.
        int actualTarget = targetStep < start
                ? resolveBlock(game.getCurrentPlayer(), pieceIndex, start, targetStep)
                : targetStep;
        game.getSelectedPiece().setSteps(actualTarget);
        game.notifyObservers("pieceMoved");
        return true;
    }

    // סיום כלי בעקבות הפתעה
    public boolean finishPieceFromSurprise(int pieceIndex) {
        if (game.getStage() != Stage.BUSY
                || !game.selectPiece(pieceIndex)) {
            return false;
        }
        return finishSelectedPiece();
    }

    // החזרת כלי לטירה בעקבות הפתעה
    public boolean returnPieceToCastleFromSurprise(int pieceIndex) {
        if (game.getStage() != Stage.BUSY
                || !game.selectPiece(pieceIndex)) {
            return false;
        }

        Piece piece = game.getSelectedPiece();

        if (!piece.isOnBoard() || piece.isFinished()) {
            return false;
        }

        piece.setOnBoard(false);
        piece.setSteps(0);
        piece.setInInnerPath(false);
        piece.setInMiddlePath(false);

        game.setPiecesInCastle(game.getPiecesInCastle() + 1);
        return true;
    }

    /**
     * SRS 3.2.5.3.1 - a captured piece of any player goes back to its owner's castle.
     * Pieces on the private home path or at the finish cannot be captured.
     */
    public boolean sendPieceToCastle(int playerIndex, int pieceIndex) {
        if (playerIndex < 0 || playerIndex >= game.getPlayerCount()
                || pieceIndex < 0 || pieceIndex >= Game.PIECES_PER_PLAYER) {
            return false;
        }

        Piece piece = game.getPlayer(playerIndex).getPiece(pieceIndex);
        if (!piece.isOnBoard() || piece.isFinished() || piece.isInHomePath()) {
            return false;
        }

        piece.setOnBoard(false);
        piece.setSteps(0);
        piece.setInInnerPath(false);
        piece.setInMiddlePath(false);
        game.setPiecesInCastle(playerIndex, game.getPiecesInCastle(playerIndex) + 1);
        return true;
    }

    public boolean tryFinishPiece(int pieceIndex, int routeSize) {
        if (game.getStage() != Stage.MOVE
                || !game.selectPiece(pieceIndex)
                || !game.getSelectedPiece().isOnBoard()
                || game.getSelectedPiece().isFinished()) {
            return false;
        }

        boolean inHome = game.getSelectedPiece().isInHomePath();
        int steps = inHome ? game.getLastStepDie() : game.getPendingSteps();
        int current = game.getSelectedPiece().getSteps();
        if (steps <= 0 || current < 0) {
            return false;
        }

        if (inHome) {
            if (routeSize != 6 || current >= 6 || current + steps != 6) {
                return false;
            }
        } else if (routeSize != 52 || current >= routeSize
                || (!isEasyGame() && !game.getSelectedPiece().isInInnerPath())
                || current + steps != routeSize + 6) {
            return false;
        }

        if (!finishSelectedPiece()) {
            return false;
        }
        game.setStage(Stage.BUSY);
        return true;
    }

    private boolean finishSelectedPiece() {
        Player player = game.getPlayer(game.getCurrentPlayer());
        Piece piece = player.getPiece(game.getSelectedPieceIndex());
        if (!piece.isOnBoard() || piece.isFinished()) {
            return false;
        }

        piece.finish();
        if (player.getFinishedPieceCount() == Game.PIECES_PER_PLAYER) {
            game.setPlayerFinished(game.getCurrentPlayer(), true);
        }
        game.notifyObservers("pieceFinished");
        return true;
    }

    public boolean isCurrentPlayerFinished() {
        return game.isPlayerFinished(game.getCurrentPlayer());
    }

    private boolean isClockwiseMoveAllowed(int currentStep, int steps, int routeSize) {
        return currentStep >= 0 && steps >= 0
                && currentStep + steps < routeSize;
    }

    public int getClockwiseTarget(int currentStep, int steps) {
        return currentStep + steps;
    }

    private boolean isMatchingArrow(Color arrowColor, Color pieceColor) {
        return arrowColor != null && pieceColor != null
                && arrowColor.equals(pieceColor);
    }

    /**
     * SRS 3.2.4.3.2 - a piece on an arrow of its own colour moves to the next inner path:
     * Medium: outer path (64) -> inner path (52).
     * Hard:   outer path (72) -> middle path (64) -> inner path (52).
     * On the inner path the arrow does nothing (the piece continues to its home path).
     */
    public boolean enterInnerPathFromArrow(Color arrowColor, Color pieceColor,
                                           int innerPathStartStep) {
        if (isEasyGame() || !isMatchingArrow(arrowColor, pieceColor)
                || !game.getSelectedPiece().isOnBoard() || game.getSelectedPiece().isInHomePath()
                || game.getSelectedPiece().isInInnerPath() || innerPathStartStep < 0) {
            return false;
        }
        if (leadsToMiddlePath(game.getSelectedPiece())) {
            game.getSelectedPiece().setInMiddlePath(true);
        } else {
            game.getSelectedPiece().setInInnerPath(true);
        }
        game.getSelectedPiece().setInHomePath(false);
        game.getSelectedPiece().setSteps(innerPathStartStep);
        game.notifyObservers("pieceMoved");
        return true;
    }

    /** SRS 3.2.4.3.2 - the same rule for a given piece of the current player. */
    public boolean enterNextPathFromArrow(int pieceIndex, Color arrowColor,
                                          Color pieceColor) {
        return game.selectPiece(pieceIndex)
                && enterInnerPathFromArrow(arrowColor, pieceColor, 0);
    }

    /**
     * SRS 3.2.4.3.2 - true when the arrow of the given piece leads to the middle path (Hard, from the
     * outer path). Otherwise the arrow leads to the inner path.
     */
    public boolean leadsToMiddlePath(Piece piece) {
        return isHardGame() && !piece.isInMiddlePath();
    }

    /** True when the piece is on a path that still has an arrow to the next path. */
    public boolean canUseArrows(int pieceIndex) {
        return !isEasyGame()
                && game.selectPiece(pieceIndex)
                && game.getSelectedPiece().isOnBoard()
                && !game.getSelectedPiece().isInHomePath()
                && !game.getSelectedPiece().isInInnerPath();
    }

    public boolean isPieceInMiddlePath(int pieceIndex) {
        return game.selectPiece(pieceIndex) && game.getSelectedPiece().isInMiddlePath();
    }

    public boolean isPieceInInnerPath(int pieceIndex) {
        return game.selectPiece(pieceIndex) && game.getSelectedPiece().isInInnerPath();
    }

    /**
     * SRS 3.2.4.3.2 - the arrow is used when the piece passes over it OR stops on it.
     * Returns the step of the piece's own arrow if this move reaches it, otherwise -1.
     *
     * @param ownArrowStep step of the piece's own-colour arrow on its current path (-1 if none)
     */
    public int findArrowOnMove(int pieceIndex, int ownArrowStep) {
        if (game.getStage() != Stage.MOVE || !canUseArrows(pieceIndex)) {
            return -1;
        }
        return arrowWithinReach(game.getSelectedPiece().getSteps(),
                getMoveStepsForSelectedPiece(), ownArrowStep);
    }

    /**
     * Like {@link #findArrowOnMove}, but for any piece of the current player and without selecting it,
     * so the Double Block rules can ask it for every piece (the rolled steps are the pending steps).
     */
    public int findArrowOnRolledMove(int pieceIndex, int ownArrowStep) {
        Piece piece = game.getPlayer(game.getCurrentPlayer()).getPiece(pieceIndex);
        if (isEasyGame() || !piece.isOnBoard() || piece.isInHomePath() || piece.isInInnerPath()) {
            return -1;
        }
        return arrowWithinReach(piece.getSteps(), game.getPendingSteps(), ownArrowStep);
    }

    /**
     * SRS 3.2.4.3.2 - after moving to a new path the piece continues with the steps
     * that are left. Returns the step of the next own arrow if these steps reach it
     * (Hard: the arrow of the middle path), otherwise -1.
     */
    public int findArrowOnRemainingSteps(int pieceIndex, int remainingSteps,
                                         int ownArrowStep) {
        if (!canUseArrows(pieceIndex)) {
            return -1;
        }
        return arrowWithinReach(game.getSelectedPiece().getSteps(), remainingSteps, ownArrowStep);
    }

    /**
     * The arrow is reached when it is ahead of the piece within the steps, or when the piece stands on
     * it: a piece that a Double Block on the next path keeps on its arrow uses the arrow with its next move.
     */
    private static int arrowWithinReach(int currentStep, int steps, int arrowStep) {
        if (steps <= 0 || arrowStep < 0 || currentStep < 0) {
            return -1;
        }
        return arrowStep >= currentStep && arrowStep <= currentStep + steps
                ? arrowStep : -1;
    }

    /**
     * SRS 3.2.4.3.2 - continues the current move on the new path after an arrow
     * (the turn is still in progress).
     */
    public boolean continueMoveAfterArrow(int pieceIndex, int targetStep,
                                          int routeSize) {
        return applyEventMovement(pieceIndex, targetStep, routeSize);
    }

    public boolean hasAnyLegalMove(int[] routeSizes) {
        return hasAnyLegalMove(routeSizes, null);
    }

    /**
     * SRS 3.2.4.3.2 - a move that reaches the piece's own arrow is legal even if the full
     * number of steps would pass the end of the current ring, because the piece continues
     * on the next path with the steps that are left.
     *
     * @param ownArrowSteps for every piece, the step of its own arrow on its current path,
     *                      or -1 when there is none (may be null)
     */
    public boolean hasAnyLegalMove(int[] routeSizes, int[] ownArrowSteps) {
        return hasAnyLegalMove(routeSizes, ownArrowSteps, null);
    }

    /**
     * Same as {@link #hasAnyLegalMove(int[], int[])}, but a piece that stands right behind an
     * opponent's Double Block cannot move at all (SRS 3.2.5.3.4).
     *
     * @param stuckBehindBlock for every piece, true when a block stops it on the spot (may be null)
     */
    public boolean hasAnyLegalMove(int[] routeSizes, int[] ownArrowSteps,
                                   boolean[] stuckBehindBlock) {
        if ((game.getStage() != Stage.MOVE
                && game.getStage() != Stage.TAKE_OUT)
                || routeSizes == null
                || routeSizes.length != Game.PIECES_PER_PLAYER) {
            return false;
        }

        for (int piece = 0; piece < Game.PIECES_PER_PLAYER; piece++) {
            if (stuckBehindBlock != null && stuckBehindBlock.length == Game.PIECES_PER_PLAYER
                    && stuckBehindBlock[piece]) {
                continue;
            }
            int arrowStep = ownArrowSteps != null
                    && ownArrowSteps.length == Game.PIECES_PER_PLAYER
                    ? ownArrowSteps[piece] : -1;
            if (isPieceMoveLegal(piece, routeSizes[piece], arrowStep)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when the given piece of the current player can make the rolled move
     * (the rule of one piece, extracted from {@link #hasAnyLegalMove(int[], int[])}).
     *
     * @param ownArrowStep step of the piece's own arrow on its current path, or -1
     */
    public boolean isPieceMoveLegal(int piece, int routeSize, int ownArrowStep) {
        if (piece < 0 || piece >= Game.PIECES_PER_PLAYER) {
            return false;
        }
        Piece currentPiece = game.getPlayer(game.getCurrentPlayer()).getPiece(piece);
        if (!currentPiece.isOnBoard() || currentPiece.isFinished()) {
            return false;
        }
        boolean inHome = currentPiece.isInHomePath();
        int steps = inHome ? game.getLastStepDie() : game.getPendingSteps();
        int current = currentPiece.getSteps();
        if (steps <= 0 || current < 0 || routeSize <= 0 || current >= routeSize) {
            return false;
        }
        int destination = current + steps;
        if (inHome && destination <= 6) {
            return true;
        }
        if (!inHome && destination < routeSize) {
            return true;
        }
        if (!inHome && routeSize == 52
                && (isEasyGame() || currentPiece.isInInnerPath())
                && destination <= routeSize + 6) {
            return true;
        }
        return !inHome && !isEasyGame() && !currentPiece.isInInnerPath()
                && arrowWithinReach(current, steps, ownArrowStep) >= 0;
    }

    public boolean tryEnterHomePath(int pieceIndex, int sharedRouteSize) {
        if (game.getStage() != Stage.MOVE || sharedRouteSize <= 0
                || !game.selectPiece(pieceIndex) || !game.getSelectedPiece().isOnBoard()
                || game.getSelectedPiece().isInHomePath()) {
            return false;
        }
        if (!isEasyGame() && !game.getSelectedPiece().isInInnerPath()) {
            return false;
        }
        int steps = game.getPendingSteps();
        int destination = game.getSelectedPiece().getSteps() + steps;
        if (steps <= 0 || destination < sharedRouteSize
                || destination >= sharedRouteSize + 6) {
            return false;
        }
        game.getSelectedPiece().setInHomePath(true);
        game.getSelectedPiece().setSteps(destination - sharedRouteSize);
        game.setStage(Stage.BUSY);
        return true;
    }

    public boolean hasAvailableHomePathMove(int stepDie) {
        int player = game.getCurrentPlayer();
        for (int pieceIndex = 0; pieceIndex < Game.PIECES_PER_PLAYER;
                pieceIndex++) {
            Piece piece = game.getPlayer(player).getPiece(pieceIndex);
            if (piece.isOnBoard()
                    && piece.isInHomePath()
                    && !piece.isFinished()
                    && piece.getSteps() + stepDie <= 6) {
                return true;
            }
        }
        return false;
    }

    private boolean isEasyGame() {
        return "Easy".equals(game.getDifficulty());
    }

    private boolean isHardGame() {
        return "Hard".equals(game.getDifficulty());
    }
}
