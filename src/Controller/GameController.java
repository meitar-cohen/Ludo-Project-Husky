package Controller;

import java.awt.Color;

import java.awt.Point;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import Enums.PieceState;
import Enums.Stage;
import Enums.SquareType;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.Question;
import Model.QuestionEvent;
import Model.Square;
import Model.SurpriseEngine;
import java.io.IOException;
import Model.QuestionBank;
import Model.QuestionRepository;

/**
 * Coordinates game setup, board state, questions, and game results.
 *
 * <p>Singleton design pattern: this is the central controller of the program, so there is exactly
 * one of it for the whole life of the program. The constructor is private and nothing outside this
 * class can create a second one; {@link #getInstance()} creates it on the first call and always
 * returns the same object. A new game does not make a new controller: {@link #createNewGame}
 * resets this one with a new game, so no two parts can ever work with different copies.
 */
public class GameController {
    public static final int PIECES_PER_PLAYER = Game.PIECES_PER_PLAYER;
    // name of the observer event fired when a piece is captured; its new value is an int[]
    public static final String CAPTURE_EVENT = "capture";
    // board corner of each colour; the same order is used by the board view
    private static final String[] CORNER_COLOR_NAMES = {"Green", "Yellow", "Blue", "Red"};
    // on the outer and middle rings the colour's arrow is 7 squares before its corner
    private static final int ARROW_DISTANCE_FROM_CORNER = 7;

    // the game of the running round; replaced by every new game, the controller itself never is
    private Game game;
    private MovementController pieces;
    private SurpriseController surpriseController;
    private TurnController turnController;
    // Command pattern: every move of a piece goes through the invoker, which logs it
    private final CommandInvoker commands = new CommandInvoker();
    // true while the last move may be taken back: it was a plain move (no capture, question,
    // surprise or arrow) and the next roll has not started yet
    private boolean lastMoveUndoable;
    // Observer pattern: forwards model changes (and captures) to View observers without exposing Model to View
    private final PropertyChangeSupport stateObservers = new PropertyChangeSupport(this);
    // SRS 2.5: מספר השאלות התקינות הנדרש למשחק עם משבצות שאלה (בינונית וקשה)
    public static final int MIN_QUESTIONS_FOR_QUESTION_SQUARES = 30;
    // מאגר השאלות שנטען מקובץ ה-CSV (null במשחק קל בלי שאלות)
    private QuestionBank questionBank;
    private List<String> questionLoadWarnings = List.of();
    private QuestionController questionController;

    // אירוע השאלה הנוכחי שנוצר באמצעות Factory Method
    private QuestionEvent currentQuestionEvent;
    private long startTimeMillis = -1;
    private long endTimeMillis = -1;

    // Singleton: the one controller of the program; created once and never replaced
    private static GameController instance;

    /** The one controller of the program (created on the first call). */
    public static synchronized GameController getInstance() {
        if (instance == null) {
            instance = new GameController();
        }
        return instance;
    }

    /** True when a game has been started in this controller. */
    public boolean hasGame() {
        return game != null;
    }

    // private: nothing outside this class can create a controller; no game runs until createNewGame
    private GameController() {
    }

    /**
     * Starts a new game: the one controller of the program is reset with it (the controller itself
     * is not replaced) and returned.
     */
    public static synchronized GameController createNewGame(
            String[] names, String[] colors, String difficulty) {
        String validationError = validatePlayers(names, colors);
        if (validationError != null) {
            throw new IllegalArgumentException(validationError);
        }
        Game newGame = new Game(createPlayers(names, colors), difficulty);
        GameController controller = getInstance();
        controller.startGame(newGame, new MovementController(newGame));
        return controller;
    }

    /** Sets up the given game in this controller and forgets everything of the previous game. */
    private synchronized void startGame(Game game, MovementController pieces) {
        // בודקים את המאגר לפני איפוס מצב המשחק הקודם ב-Singleton.
        // ברמה הקלה אין משבצות שאלה (SRS 3.2.2.3.2), ולכן מאגר חסר, ריק או קטן לא חוסם אותה.
        // ברמה הבינונית והקשה יש משבצות מכל שלוש הרמות, ולכן נדרשות לפחות 30 שאלות
        // תקינות ולפחות שאלה אחת מכל רמה (SRS 2.5).
        boolean questionsRequired = !"Easy".equalsIgnoreCase(game.getDifficulty());
        List<String> warnings = new ArrayList<>();
        List<Question> questions = List.of();
        String problem = null;
        IOException cause = null;
        try {
            QuestionRepository.ensureProjectCsvExists();   // קובץ חסר נוצר עם שורת הכותרת בלבד
        } catch (IOException exception) {
            problem = "the file cannot be created or opened";
            cause = exception;
        }
        if (cause == null) {
            try {
                questions = QuestionRepository.loadProjectQuestions(warnings);
            } catch (IOException exception) {
                problem = "the file is damaged";
                cause = exception;
            }
        }
        if (cause != null) {
            if (questionsRequired) {
                throw new IllegalStateException("Unable to load the question CSV: " + problem
                        + " (" + cause.getMessage() + ").\nFix the file in a text editor, or play Easy.", cause);
            }
            warnings.clear();   // משחק קל מתחיל גם כשאי אפשר לקרוא או ליצור את הקובץ
        }
        QuestionBank loadedBank = questions.isEmpty() ? null : new QuestionBank(questions);
        if (questionsRequired) {
            if (questions.size() < MIN_QUESTIONS_FOR_QUESTION_SQUARES) {
                throw new IllegalStateException("Medium and Hard games need at least "
                        + MIN_QUESTIONS_FOR_QUESTION_SQUARES + " valid questions. Found: "
                        + questions.size() + ". Invalid records skipped: " + warnings.size()
                        + ".\nAdd questions in Question Management, or play Easy.");
            }
            for (String level : List.of("easy", "medium", "hard")) {
                if (loadedBank.getCountForDifficulty(level) == 0) {
                    throw new IllegalStateException("The question bank has no valid " + level
                            + " questions.\nMedium and Hard games need at least one question at each level.");
                }
            }
        }

        this.game = game;
        this.pieces = pieces;
        commands.clear();
        commands.setClock(this::getElapsedTime);    // the log shows the time on the game clock
        lastMoveUndoable = false;
        for (PropertyChangeListener listener : stateObservers.getPropertyChangeListeners()) {
            stateObservers.removePropertyChangeListener(listener);
        }
        currentQuestionEvent = null;
        startTimeMillis = -1;
        endTimeMillis = -1;
        // Ensure question/surprise movement also respects Double Blocks in either direction.
        this.pieces.setBlockResolver(this::getStepsBeforeBlock);
        this.turnController = new TurnController(game, pieces);
        // the surprise controller asks this controller about Double Blocks (SRS 3.2.5.3.4)
        this.surpriseController = new SurpriseController(
                game, pieces, this.turnController, new SurpriseEngine(), this);

        // מחליפים את המאגר והאזהרות רק לאחר טעינה תקינה.
        this.questionBank = loadedBank;
        this.questionLoadWarnings = List.copyOf(warnings);

        // הבקר המרכזי משתמש במאגר השאלות וב-Factory Method הקיימים.
        // במשחק קל בלי שאלות אין מאגר, ואין משבצת שתבקש שאלה.
        this.questionController = questionBank == null ? null : new QuestionController(questionBank);

        // אתחול אירוע שאלה קלה באמצעות Factory Method
        if (questionBank != null && questionBank.getCountForDifficulty("easy") > 0) {
            selectQuestion("easy");
        }

        initializeBoard();
        this.game.addObserver(this::forwardGameObserverEvent);
    }

	

    /** דיווחים על רשומות פגומות שדולגו בעת אתחול המשחק האחרון. */
    public List<String> getQuestionLoadWarnings() {
        return questionLoadWarnings;
    }

    // הבקר המרכזי יוצר את האירוע באמצעות ה-Factory Method הקיים.
    public void selectQuestion(String difficulty) {
        if (questionController == null) {
            throw new IllegalStateException("No questions are loaded for this game.");
        }
        currentQuestionEvent = questionController.createQuestionEvent(difficulty);
    }

    // בדיקת נכונות התשובה באמצעות האירוע הנוכחי
    public boolean isCorrectQuestionAnswer(int selectedIndex) {
        return currentQuestionEvent.isCorrectAnswer(selectedIndex);
    }

    // החזרת נוסח השאלה מתוך האירוע הנוכחי
    public String getQuestionText() {
        return currentQuestionEvent.getQuestion().getText();
    }

    // החזרת אפשרויות התשובה
    public String[] getQuestionOptions() {
        return currentQuestionEvent.getQuestion().getOptions();
    }

    // החזרת רמת הקושי של השאלה
    public String getQuestionDifficulty() {
        return currentQuestionEvent.getQuestion().getDifficulty();
    }

    // מספר הצעדים נקבע לפי סוג האירוע שנוצר
    public int getCurrentQuestionMoveSteps() {
        return currentQuestionEvent.getMoveSteps();
    }

    // החזרת האינדקס של התשובה הנכונה
    public int getCorrectQuestionAnswerIndex() {
        return currentQuestionEvent.getQuestion().getCorrectIndex();
    }



    public SurpriseController getSurpriseController() {
        return surpriseController;
    }

    public MovementController getMovementController() {
        return pieces;
    }

    public TurnController getTurnController() {
        return turnController;
    }

    // ------------------------------------------------------------------ Command pattern (Client)

    /** The invoker that runs and logs the game actions. */
    public CommandInvoker getCommandInvoker() {
        return commands;
    }

    /** Text lines of all the actions done in this game, oldest first. */
    public List<String> getActionLog() {
        return commands.getLog();
    }

    /** Runs a game action through the invoker; a new action ends the chance to undo the one before. */
    private boolean runCommand(GameCommand command) {
        lastMoveUndoable = false;
        return commands.execute(command);
    }

    /** The screen reports that the move just finished was a plain one, so it may be taken back. */
    public void markLastMoveUndoable() {
        lastMoveUndoable = true;
    }

    /** The chance to undo ends (a new roll starts, or something other than a plain move happened). */
    public void forgetUndo() {
        lastMoveUndoable = false;
    }

    /** True when the last move can be taken back: the next roll has not started yet. */
    public boolean canUndoLastMove() {
        return lastMoveUndoable && game.getStage() == Stage.ROLL && commands.canUndo();
    }

    /**
     * Takes back the last move (the Command pattern's undo): the pieces, the turn and the roll
     * are as they were when the player had rolled and not yet chosen a piece.
     */
    public boolean undoLastMove() {
        if (!canUndoLastMove()) {
            return false;
        }
        lastMoveUndoable = false;
        return commands.undoLast();
    }

    /** The same lines with the game-clock time of each action (HH:mm:ss), oldest first. */
    public List<String> getTimedActionLog() {
        return commands.getTimedLog();
    }

    /** Takes the given piece of the current player out of the castle (as a command). */
    public boolean takeOutPiece(int slot) {
        return runCommand(new TakeOutPieceCommand(game, pieces, slot));
    }

    /** Moves a piece of the current player along its path (as a command). */
    public boolean movePiece(int pieceIndex, int targetStep, int routeSize) {
        return runCommand(new MovePieceCommand(game, pieces, pieceIndex, targetStep, routeSize));
    }

    /** Finishes a piece that reaches the goal (as a command). */
    public boolean finishPiece(int pieceIndex, int routeSize) {
        return runCommand(new FinishPieceCommand(game, pieces, pieceIndex, routeSize));
    }

    /** Moves a piece into the private home path (as a command). */
    public boolean enterHomePath(int pieceIndex, int sharedRouteSize) {
        return runCommand(new EnterHomePathCommand(game, pieces, pieceIndex, sharedRouteSize));
    }

    public int getBoardRings() {
        return game.getBoard().getRings();
    }

    public int getBoardSize() {
        return game.getBoard().getSize();
    }

    public Point getInnerBoardPoint(int column, int row) {
        return new Point(column + getBoardRings(), row + getBoardRings());
    }

    public List<Point> getInnerBoardPath() {
        return game.getBoard().getSharedRoutes().get(0);
    }

    public List<Point> getBoardRingPath(int ring) {
        if (ring < 0 || ring > getBoardRings()) {
            throw new IllegalArgumentException("Invalid board ring index");
        }
        int n = getBoardSize() - 2 * ring;
        List<Point> path = new ArrayList<>();
        for (int c = 0; c < n; c++) path.add(new Point(ring + c, ring));
        for (int r = 1; r < n; r++) path.add(new Point(ring + n - 1, ring + r));
        for (int c = n - 2; c >= 0; c--) path.add(new Point(ring + c, ring + n - 1));
        for (int r = n - 2; r >= 1; r--) path.add(new Point(ring, ring + r));
        return path;
    }

    public List<List<Point>> getBoardSharedRoutes() {
        return game.getBoard().getSharedRoutes();
    }

    private static int cornerOf(String colorName) {
        for (int i = 0; i < CORNER_COLOR_NAMES.length; i++) {
            if (CORNER_COLOR_NAMES[i].equalsIgnoreCase(colorName)) {
                return i;
            }
        }
        return 0;
    }

    /**
     * The board square a piece stands on in the shared paths, or null when the piece is
     * in the castle, on its private home path, or finished.
     */
    public Point getPieceBoardPosition(int playerIndex, int pieceIndex) {
        Piece piece = game.getPlayer(playerIndex).getPiece(pieceIndex);
        if (!piece.isOnBoard() || piece.isFinished() || piece.isInHomePath()) {
            return null;
        }
        List<Point> route = routeOf(playerIndex, piece);
        int step = Math.max(0, Math.min(piece.getSteps(), route.size() - 1));
        return route.get(Math.floorMod(firstIndexOf(playerIndex, piece) + step, route.size()));
    }

    /** The shared route the piece is walking on (outer, middle or inner path). */
    private List<Point> routeOf(int playerIndex, Piece piece) {
        if (piece.isInInnerPath()) {
            return getInnerBoardPath();
        }
        if (piece.isInMiddlePath()) {
            return getBoardRingPath(1);
        }
        return getBoardRings() == 0 ? getInnerBoardPath() : getBoardRingPath(0);
    }

    /** Index in {@link #routeOf} of the piece's step 0. */
    private int firstIndexOf(int playerIndex, Piece piece) {
        int corner = cornerOf(game.getPlayer(playerIndex).getColor());
        if (piece.isInInnerPath()) {
            return corner * 13 - 1;
        }
        List<Point> route = routeOf(playerIndex, piece);
        if (piece.isInMiddlePath()) {
            return corner * (route.size() / 4) + route.size() - ARROW_DISTANCE_FROM_CORNER + 1;
        }
        return getBoardRings() == 0 ? corner * 13 : corner * (route.size() / 4);
    }

    /**
     * The shared square the piece would stand on after {@code step} steps of its current
     * path, or null when that step is outside the shared route (home path, finish).
     */
    private Point squareAtStep(int playerIndex, Piece piece, int step) {
        List<Point> route = routeOf(playerIndex, piece);
        if (step < 0 || step >= route.size()) {
            return null;
        }
        return route.get(Math.floorMod(firstIndexOf(playerIndex, piece) + step, route.size()));
    }

    // ------------------------------------------------------------------ Double Block

    /**
     * SRS 3.2.5.3.3 - a Double Block is two (or more) pieces of one player on the same square
     * of the shared route. The block is not stored anywhere: it exists exactly as long as the
     * pieces stand there, so it is cancelled when one of them moves (SRS 3.2.5.3.4).
     *
     * @return the index of the player who owns the block on this square, or -1 when there is none
     */
    public int getDoubleBlockOwnerAt(Point position) {
        return blockOwner(allBoardPositions(), position);
    }

    /** The shared square of every piece ({@code [player][piece]}, null when not on a shared path). */
    private Point[][] allBoardPositions() {
        Point[][] positions = new Point[game.getPlayerCount()][PIECES_PER_PLAYER];
        for (int player = 0; player < positions.length; player++) {
            for (int piece = 0; piece < PIECES_PER_PLAYER; piece++) {
                positions[player][piece] = getPieceBoardPosition(player, piece);
            }
        }
        return positions;
    }

    private static int blockOwner(Point[][] positions, Point square) {
        if (square == null) {
            return -1;
        }
        for (int player = 0; player < positions.length; player++) {
            int count = 0;
            for (Point position : positions[player]) {
                if (square.equals(position)) {
                    count++;
                }
            }
            if (count >= 2) {
                return player;
            }
        }
        return -1;
    }

    public boolean isDoubleBlock(Point position) {
        return getDoubleBlockOwnerAt(position) >= 0;
    }

    /** All the squares that hold a Double Block now (used by the view to mark them). */
    public List<Point> getDoubleBlockPositions() {
        Point[][] positions = allBoardPositions();
        List<Point> blocks = new ArrayList<>();
        for (Point[] player : positions) {
            for (Point position : player) {
                if (position != null && !blocks.contains(position)
                        && blockOwner(positions, position) >= 0) {
                    blocks.add(position);
                }
            }
        }
        return blocks;
    }

    /**
     * SRS 3.2.5.3.3 - 3.2.5.3.4 - how far a piece really gets. An opponent's Double Block can
     * neither be passed nor be stood on, in both directions, so the piece stops on the square
     * before it. The pieces of the block's owner are not stopped by their own block.
     *
     * @param fromStep the current step of the piece on its path
     * @param toStep   the step it wants to reach (bigger = forward, smaller = backward)
     * @return {@code toStep} when the way is free, otherwise the last free step
     *         (equal to {@code fromStep} when the very next square is blocked)
     */
    public int getStepsBeforeBlock(int playerIndex, int pieceIndex, int fromStep, int toStep) {
        Piece piece = game.getPlayer(playerIndex).getPiece(pieceIndex);
        if (!piece.isOnBoard() || piece.isFinished() || piece.isInHomePath()
                || fromStep == toStep) {
            return toStep;
        }
        int direction = toStep > fromStep ? 1 : -1;
        Point[][] positions = allBoardPositions();
        for (int step = fromStep + direction; step != toStep + direction; step += direction) {
            Point square = squareAtStep(playerIndex, piece, step);
            if (square == null) {
                break; // the private home path cannot hold a block
            }
            int owner = blockOwner(positions, square);
            if (owner >= 0 && owner != playerIndex) {
                return step - direction;
            }
        }
        return toStep;
    }

    /** The owner of the block that stops the move, or -1 (used for the message to the player). */
    public int getBlockingPlayer(int playerIndex, int pieceIndex, int fromStep, int toStep) {
        int reach = getStepsBeforeBlock(playerIndex, pieceIndex, fromStep, toStep);
        if (reach == toStep) {
            return -1;
        }
        Piece piece = game.getPlayer(playerIndex).getPiece(pieceIndex);
        Point square = squareAtStep(playerIndex, piece, reach + (toStep > fromStep ? 1 : -1));
        return getDoubleBlockOwnerAt(square);
    }

    /**
     * SRS 3.2.4.3.2, 3.2.5.3.3 - the arrow of a piece leads onto the first square of the next path.
     * An opponent's Double Block on that square can neither be stood on nor passed, so the piece
     * cannot go through the arrow: it stops on the arrow (the square before the block) and waits.
     *
     * @return the index of the player whose Double Block stands on that square, or -1 when the piece
     *         may enter (no block, a block of the piece's own player, or the piece has no arrow to use)
     */
    public int getArrowEntryBlockOwner(int playerIndex, int pieceIndex) {
        Piece piece = game.getPlayer(playerIndex).getPiece(pieceIndex);
        if (!piece.isOnBoard() || piece.isInHomePath() || piece.isInInnerPath()
                || "Easy".equals(game.getDifficulty())) {
            return -1;
        }
        Piece afterArrow = new Piece();
        afterArrow.setOnBoard(true);
        if (pieces.leadsToMiddlePath(piece)) {
            afterArrow.setInMiddlePath(true);
        } else {
            afterArrow.setInInnerPath(true);
        }
        int owner = getDoubleBlockOwnerAt(squareAtStep(playerIndex, afterArrow, 0));
        return owner == playerIndex ? -1 : owner;
    }

    /**
     * SRS 3.2.5.3.4 - for every piece of the current player: true when a Double Block stands
     * on the very next square of the rolled move, so the piece cannot move at all.
     * Arrows are not taken into account, see {@link #getPiecesStuckBehindBlock(int[])}.
     */
    public boolean[] getPiecesStuckBehindBlock() {
        return getPiecesStuckBehindBlock(null);
    }

    /**
     * Same as {@link #getPiecesStuckBehindBlock()}, for moves that go through the piece's own arrow:
     * such a piece is stuck when a Double Block stands on the next square on the way to the arrow, or
     * when it waits on the arrow and a Double Block stands on the first square of the next path.
     *
     * @param ownArrowSteps step of the own arrow of every piece (-1 when none), may be null
     */
    public boolean[] getPiecesStuckBehindBlock(int[] ownArrowSteps) {
        int player = game.getCurrentPlayer();
        boolean[] stuck = new boolean[PIECES_PER_PLAYER];
        int steps = game.getPendingSteps();
        for (int piece = 0; piece < PIECES_PER_PLAYER; piece++) {
            Piece model = game.getPlayer(player).getPiece(piece);
            if (steps > 0 && model.isOnBoard() && !model.isFinished()
                    && !model.isInHomePath()) {
                int from = model.getSteps();
                int arrow = pieces.findArrowOnRolledMove(piece, arrowStepOf(ownArrowSteps, piece));
                if (arrow == from) {
                    stuck[piece] = getArrowEntryBlockOwner(player, piece) >= 0;
                } else if (arrow > from) {
                    stuck[piece] = getStepsBeforeBlock(player, piece, from, arrow) == from;
                } else {
                    stuck[piece] = getStepsBeforeBlock(player, piece, from, from + steps) == from;
                }
            }
        }
        return stuck;
    }

    private static int arrowStepOf(int[] ownArrowSteps, int piece) {
        return ownArrowSteps != null && ownArrowSteps.length == PIECES_PER_PLAYER
                ? ownArrowSteps[piece] : -1;
    }

    /**
     * SRS 3.2.5.3.4 - moving forward up to a block is allowed only when the player has no other
     * piece that can make the whole move. True when another piece has a free, complete move.
     *
     * @param routeSizes    size of the path of every piece of the current player
     * @param ownArrowSteps step of the own arrow of every piece (-1 when none), may be null
     */
    public boolean hasOtherPieceWithFreeMove(int exceptPiece, int[] routeSizes, int[] ownArrowSteps) {
        int player = game.getCurrentPlayer();
        int steps = game.getPendingSteps();
        for (int piece = 0; piece < PIECES_PER_PLAYER; piece++) {
            if (piece == exceptPiece) {
                continue;
            }
            int arrow = arrowStepOf(ownArrowSteps, piece);
            if (!pieces.isPieceMoveLegal(piece, routeSizes[piece], arrow)) {
                continue;
            }
            Piece model = game.getPlayer(player).getPiece(piece);
            int from = model.getSteps();
            if (model.isInHomePath() || isWholeMoveFree(player, piece, from, steps, arrow)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when no opponent's Double Block stops the whole rolled move of the piece. A move that goes
     * through the piece's own arrow is free when the way to the arrow and the first square of the next
     * path are free (the squares of the old path behind the arrow are not walked).
     */
    private boolean isWholeMoveFree(int player, int piece, int from, int steps, int ownArrowStep) {
        int arrow = pieces.findArrowOnRolledMove(piece, ownArrowStep);
        if (arrow >= 0) {
            return getStepsBeforeBlock(player, piece, from, arrow) == arrow
                    && getArrowEntryBlockOwner(player, piece) < 0;
        }
        return getStepsBeforeBlock(player, piece, from, from + steps) == from + steps;
    }

    /**
     * SRS 3.2.5.3.2 - a start square is protected, but a Double Block still keeps the other
     * players off it: a piece cannot be taken out onto a start square that holds a block of
     * another player.
     */
    public boolean isTakeOutBlocked(int slot) {
        int player = game.getCurrentPlayer();
        Piece piece = game.getPlayer(player).getPiece(slot);
        int owner = getDoubleBlockOwnerAt(startSquareOf(player));
        return piece != null && !piece.isOnBoard() && owner >= 0 && owner != player;
    }

    private Point startSquareOf(int playerIndex) {
        Piece fresh = new Piece();
        fresh.setOnBoard(true);
        return squareAtStep(playerIndex, fresh, 0);
    }

    /**
     * SRS 3.2.5.3.2 - star, start and surprise squares are protected. The home path is
     * private to its owner, so an opponent can never stop on it.
     */
    public boolean isProtectedSquare(Point position) {
        SquareType type = getSpecialSquareType(position);
        return type == SquareType.STAR
                || type == SquareType.START
                || type == SquareType.ARROW
                || type == SquareType.SURPRISE;
    }

    /**
     * SRS 3.2.4.3.2, 3.2.5.3.2 - an arrow is protected only when it matches the player's
     * own colour; an arrow of another colour behaves as a regular square.
     */
    public boolean isProtectedSquareForPlayer(Point position, int playerIndex) {
        SquareType type = getSpecialSquareType(position);
        if (type == SquareType.STAR
                || type == SquareType.START
                || type == SquareType.SURPRISE) {
            return true;
        }
        if (type == SquareType.ARROW) {
            int arrowCorner = arrowOwnerCorner(position);
            int playerCorner = cornerOf(game.getPlayer(playerIndex).getColor());
            return arrowCorner >= 0 && arrowCorner == playerCorner;
        }
        return false;
    }

    private int arrowOwnerCorner(Point position) {
        Color arrowColor = getSpecialSquareColor(position);
        if (arrowColor != null) {
            if (arrowColor.equals(new Color(40, 160, 75)) || arrowColor.equals(Color.GREEN)) {
                return 0;
            }
            if (arrowColor.equals(new Color(235, 185, 20)) || arrowColor.equals(Color.YELLOW)) {
                return 1;
            }
            if (arrowColor.equals(new Color(45, 95, 215)) || arrowColor.equals(Color.BLUE)) {
                return 2;
            }
            if (arrowColor.equals(new Color(220, 55, 55)) || arrowColor.equals(Color.RED)) {
                return 3;
            }
        }
        int dir = getSpecialSquareDirection(position);
        return (dir >= 0 && dir < CORNER_COLOR_NAMES.length) ? dir : -1;
    }

    /**
     * SRS 3.2.5.3.1 - the given piece has stopped on its square. A single piece of another
     * player on that square returns to its castle, unless the square is protected.
     *
     * @return {playerIndex, pieceIndex} of the captured piece, or null when nothing was captured
     */
    public int[] captureOpponentAt(int movingPlayer, int movingPiece) {
        Point position = getPieceBoardPosition(movingPlayer, movingPiece);
        if (position == null || isProtectedSquareForPlayer(position, movingPlayer)) {
            return null;
        }

        for (int player = 0; player < game.getPlayerCount(); player++) {
            if (player == movingPlayer || isProtectedSquareForPlayer(position, player)) {
                continue;
            }
            int found = -1;
            int count = 0;
            for (int piece = 0; piece < PIECES_PER_PLAYER; piece++) {
                if (position.equals(getPieceBoardPosition(player, piece))) {
                    found = piece;
                    count++;
                }
            }
            // two pieces of one player on a square are a block, not a single piece
            if (count == 1 && runCommand(new CaptureCommand(game, pieces, player, found))) {
                // "capture" event: {attacker player, attacker piece, victim player, victim piece, square x, square y}
                stateObservers.firePropertyChange(CAPTURE_EVENT, null,
                        new int[]{movingPlayer, movingPiece, player, found, position.x, position.y});
                return new int[]{player, found};
            }
        }
        return null;
    }
    

    // ------------------------------------------------------------------ Observer (Model <-> View bridge)

    /** Registers a View observer to be notified whenever the game state changes. */
    public void addObserver(PropertyChangeListener observer) {
        if (observer == null) {
            return;
        }
        for (PropertyChangeListener existing : stateObservers.getPropertyChangeListeners()) {
            if (existing == observer) {
                return;
            }
        }
        stateObservers.addPropertyChangeListener(observer);
    }

    /** Unregisters a View observer so closed screens do not leak memory. */
    public void removeObserver(PropertyChangeListener observer) {
        if (observer != null) {
            stateObservers.removePropertyChangeListener(observer);
        }
    }

    /** Notifies all registered View observers that the game state changed. */
    public void notifyObservers(String eventName) {
        String property = (eventName == null || eventName.isBlank()) ? "gameState" : eventName;
        stateObservers.firePropertyChange(property, null, null);
    }

    private void forwardGameObserverEvent(PropertyChangeEvent event) {
        notifyObservers(event.getPropertyName());
    }

    public Stage getStage() {
        return game.getStage();
    }

    public PieceState getPieceState(int playerIndex, int pieceIndex) {
        return game.getPlayer(playerIndex).getPiece(pieceIndex).getState();
    }

    public int getPieceSteps(int playerIndex, int pieceIndex) {
        return game.getPlayer(playerIndex).getPiece(pieceIndex).getSteps();
    }

    public boolean isPieceInInnerPath(int playerIndex, int pieceIndex) {
        return game.getPlayer(playerIndex).getPiece(pieceIndex).isInInnerPath();
    }

    public boolean isPieceInMiddlePath(int playerIndex, int pieceIndex) {
        return game.getPlayer(playerIndex).getPiece(pieceIndex).isInMiddlePath();
    }

    private void initializeBoard() {
        String difficulty = game.getDifficulty();
        int rings = "Hard".equals(difficulty) ? 2 : "Medium".equals(difficulty) ? 1 : 0;
        game.getBoard().setRings(rings);
        game.getBoard().setSize(15 + 2 * rings);
        List<List<Point>> routes = new ArrayList<>();
        routes.add(createInnerBoardPath());
        if (rings >= 1) {
            routes.add(getBoardRingPath(rings == 1 ? 0 : 1));
        }
        if (rings == 2) {
            routes.add(getBoardRingPath(0));
        }
        game.getBoard().setSharedRoutes(routes);
    }

    private List<Point> createInnerBoardPath() {
        List<Point> path = new ArrayList<>();
        for (int c = 1; c <= 5; c++) path.add(getInnerBoardPoint(c, 6));
        for (int r = 5; r >= 0; r--) path.add(getInnerBoardPoint(6, r));
        path.add(getInnerBoardPoint(7, 0));
        path.add(getInnerBoardPoint(8, 0));
        for (int r = 1; r <= 5; r++) path.add(getInnerBoardPoint(8, r));
        for (int c = 9; c <= 14; c++) path.add(getInnerBoardPoint(c, 6));
        path.add(getInnerBoardPoint(14, 7));
        path.add(getInnerBoardPoint(14, 8));
        for (int c = 13; c >= 9; c--) path.add(getInnerBoardPoint(c, 8));
        for (int r = 9; r <= 14; r++) path.add(getInnerBoardPoint(8, r));
        path.add(getInnerBoardPoint(7, 14));
        path.add(getInnerBoardPoint(6, 14));
        for (int r = 13; r >= 9; r--) path.add(getInnerBoardPoint(6, r));
        for (int c = 5; c >= 0; c--) path.add(getInnerBoardPoint(c, 8));
        path.add(getInnerBoardPoint(0, 7));
        path.add(getInnerBoardPoint(0, 6));
        return path;
    }

    public void addSpecialSquare(Point position, SquareType type, Color color, int direction) {
        game.getBoard().putSpecialSquare(
                new Point(position), new Square(type, color, direction));
    }
    

	/**
	 * הוספת משבצת מיוחדת עם רמת קושי לשאלה.
	 * רמת הקושי נשמרת במודל ואינה תלויה בצבע המשבצת.
	 */
	public void addSpecialSquare(Point position, SquareType type,
	        Color color, int direction, String questionDifficulty) {
	
	    game.getBoard().putSpecialSquare(
	            new Point(position),
	            new Square(type, color, direction, questionDifficulty)
	    );
	}


    public void randomizeSpecialSquares(List<List<Point>> routes, int rings, Set<Point> excludedCells, Color[] questionColors, Color surprise) {
        removeSpecialSquares(
                SquareType.STAR, SquareType.QUESTION, SquareType.SURPRISE);

        placeRandomSpecialsOnRoute(
                routes.get(0), excludedCells, 4, 0, 0, 0, 0,
                questionColors, surprise);
        if (rings == 1) {
            placeRandomSpecialsOnRoute(
                    routes.get(1), excludedCells, 4, 2, 2, 2, 2,
                    questionColors, surprise);
        } else if (rings == 2) {
            placeRandomSpecialsOnRoute(
                    routes.get(1), excludedCells, 4, 1, 1, 1, 1,
                    questionColors, surprise);
            placeRandomSpecialsOnRoute(
                    routes.get(2), excludedCells, 4, 2, 2, 2, 2,
                    questionColors, surprise);
        } else if (rings != 0) {
            throw new IllegalArgumentException("Unsupported board ring count.");
        }
    }

    private void placeRandomSpecialsOnRoute(List<Point> route, Set<Point> excludedCells, int stars, int easyQuestions, int mediumQuestions, int hardQuestions, int surprises, Color[] questionColors, Color surprise) {
        List<Point> available = new ArrayList<>();
        for (Point cell : route) {
            if (!hasSpecialSquare(cell)
                    && !excludedCells.contains(cell)) {
                available.add(cell);
            }
        }

        int needed = stars + easyQuestions + mediumQuestions
                + hardQuestions + surprises;
        if (available.size() < needed) {
            throw new IllegalStateException(
                    "Not enough free squares for special cells");
        }
        Collections.shuffle(available);
        int index = 0;
        for (int i = 0; i < stars; i++) {
            addSpecialSquare(
                    available.get(index++), SquareType.STAR, null, 0);
        }

		for (int i = 0; i < easyQuestions; i++) {
		    addSpecialSquare(
		            available.get(index++),
		            SquareType.QUESTION,
		            questionColors[0],
		            0,
		            "easy");
		}
		
		for (int i = 0; i < mediumQuestions; i++) {
		    addSpecialSquare(
		            available.get(index++),
		            SquareType.QUESTION,
		            questionColors[1],
		            0,
		            "medium");
		}
		
		for (int i = 0; i < hardQuestions; i++) {
		    addSpecialSquare(
		            available.get(index++),
		            SquareType.QUESTION,
		            questionColors[2],
		            0,
		            "hard");
		}

        for (int i = 0; i < surprises; i++) {
            addSpecialSquare(
                    available.get(index++), SquareType.SURPRISE,
                    surprise, 0);
        }
    }

    public boolean hasSpecialSquare(Point position) {
        return game.getBoard().getSpecialSquare(position) != null;
    }

    public void removeSpecialSquares(SquareType... types) {
        for (Point position : game.getBoard().getSpecialSquarePositions()) {
            for (SquareType type : types) {
                if (game.getBoard().getSpecialSquare(position).getType() == type) {
                    game.getBoard().removeSpecialSquare(position);
                    break;
                }
            }
        }
    }

    public SquareType getSpecialSquareType(Point position) {
        Square square = game.getBoard().getSpecialSquare(position);
        return square == null ? null : square.getType();
    }
    
    // שליפת רמת הקושי של משבצת שאלה מתוך המודל
    public String getSpecialSquareQuestionDifficulty(Point position) {
        Square square = game.getBoard().getSpecialSquare(position);
        return square == null ? null : square.getQuestionDifficulty();
    }

    public Color getSpecialSquareColor(Point position) {
        Square square = game.getBoard().getSpecialSquare(position);
        return square == null ? null : square.getColor();
    }

    public int getSpecialSquareDirection(Point position) {
        Square square = game.getBoard().getSpecialSquare(position);
        return square == null ? -1 : square.getDirection();
    }

    public List<Point> getSpecialSquarePositions() {
        return game.getBoard().getSpecialSquarePositions();
    }

    public String[] getPlayerNames() {
        String[] names = new String[game.getPlayerCount()];
        for (int i = 0; i < names.length; i++) {
            names[i] = game.getPlayer(i).getName();
        }
        return names;
    }

    public String[] getPlayerColors() {
        String[] colors = new String[game.getPlayerCount()];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = game.getPlayer(i).getColor();
        }
        return colors;
    }

    public String[] getRankingNames() {
        Player[] ranking = getRanking();
        String[] names = new String[ranking.length];
        for (int i = 0; i < ranking.length; i++) {
            names[i] = ranking[i].getName();
        }
        return names;
    }

    public String[] getRankingColors() {
        Player[] ranking = getRanking();
        String[] colors = new String[ranking.length];
        for (int i = 0; i < ranking.length; i++) {
            colors[i] = ranking[i].getColor();
        }
        return colors;
    }

    public String getCurrentPlayerName() {
        return game.getCurrentPlayerName();
    }

    public String getCurrentPlayerColor() {
        return game.getCurrentPlayerColor();
    }

    public int getCurrentPlayerIndex() {
        return game.getCurrentPlayer();
    }

    public int getPlayerCount() {
        return game.getPlayerCount();
    }

    public int getPendingSteps() {
        return game.getPendingSteps();
    }

    public String getDifficulty() {
        return game.getDifficulty();
    }

    public boolean isGameOver() {
        return game.getStage() == Stage.DONE;
    }

    public boolean isSavedToHistory() {
        return game.isSavedToHistory();
    }

    public String saveFinishedGame(HistoryController history) {
        return history.saveFinishedGame(game, this);
    }

    /** Returns the first validation error, or null when the setup is valid. */
    public static String validatePlayers(String[] names, String[] colors) {
        if (names == null || colors == null || names.length != colors.length) {
            return "Players must be provided.";
        }
        Set<String> usedNames = new HashSet<>();
        Set<String> usedColors = new HashSet<>();

        for (int i = 0; i < names.length; i++) {
            String name = names[i] == null ? "" : names[i].trim();
            if (name.isEmpty()) {
                return "Enter a name for player " + (i + 1) + ".";
            }
            if (!containsLetter(name)) {
                return "Player " + (i + 1)
                        + "'s name must contain at least one letter.";
            }
            if (!usedNames.add(name.toLowerCase())) {
                return "Each player must have a different name.";
            }
            if (colors[i] == null || !usedColors.add(colors[i])) {
                return "Each player must have a different color.";
            }
        }
        return null;
    }

    /** Returns the first invalid player-name index, or -1 when all are valid. */
    public static int findInvalidNameIndex(String[] names) {
        if (names == null) {
            return 0;
        }
        Set<String> usedNames = new HashSet<>();
        for (int i = 0; i < names.length; i++) {
            String name = names[i] == null ? "" : names[i].trim();
            if (name.isEmpty() || !containsLetter(name)
                    || !usedNames.add(name.toLowerCase())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsLetter(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Creates model players from the setup form values. */
    private static Player[] createPlayers(String[] names, String[] colors) {
        Player[] players = new Player[names.length];
        for (int i = 0; i < players.length; i++) {
            players[i] = new Player(names[i], colors[i]);
        }
        return players;
    }

    public void startGameClock() {
        if (startTimeMillis < 0) {
            startTimeMillis = System.currentTimeMillis();
        }
    }

    public String getElapsedTime() {
        long seconds = getElapsedSeconds();
        return String.format("%02d:%02d:%02d", seconds / 3600,
                (seconds % 3600) / 60, seconds % 60);
    }

    public long getElapsedSeconds() {
        if (startTimeMillis < 0) {
            return 0;
        }
        long end = endTimeMillis >= 0 ? endTimeMillis : System.currentTimeMillis();
        return (end - startTimeMillis) / 1000;
    }

    public void stopGameClock() {
        if (startTimeMillis >= 0 && endTimeMillis < 0) {
            endTimeMillis = System.currentTimeMillis();
        }
    }

    public boolean isGameClockStarted() {
        return startTimeMillis >= 0;
    }

    public Player[] getRanking() {
        List<Player> ranking = new ArrayList<>();
        for (int index : game.getFinishOrder()) {
            ranking.add(game.getPlayer(index));
        }
        for (int i = 0; i < game.getPlayerCount(); i++) {
            if (!game.getFinishOrder().contains(i)) {
                ranking.add(game.getPlayer(i));
            }
        }
        return ranking.toArray(new Player[0]);
    }

}
