package View;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import Controller.GameController;
import Enums.PieceState;
import Enums.SquareType;

/**
 * Board component for the game screen.
 * Draws the board, special squares, castles, and pieces.
 */
public class BoardPanel extends JPanel implements PropertyChangeListener {

    public static final String[] CORNER_COLOR_NAMES = {"Green", "Yellow", "Blue", "Red"};

    public static final Color RED = new Color(220, 55, 55);
    public static final Color BLUE = new Color(45, 95, 215);
    public static final Color GREEN = new Color(40, 160, 75);
    public static final Color YELLOW = new Color(235, 185, 20);
    private static final Color[] CORNER_COLORS = {GREEN, YELLOW, BLUE, RED};

    public static final Color Q_EASY = new Color(120, 200, 120);
    public static final Color Q_MEDIUM = new Color(250, 215, 80);
    public static final Color Q_HARD = new Color(235, 100, 100);
    public static final Color SURPRISE = new Color(150, 90, 200);

    /**
     * SRS 3.2.4.3.2 - on the outer and middle rings the arrow of a colour is 7 squares
     * before that colour's corner (the arrows form a "staircase" next to the inner arrow).
     */
    private static final int ARROW_DISTANCE_FROM_CORNER = 7;

    private final int rings;
    private final int size;
    private int activeCorner;
    private final boolean[] activeCorners = new boolean[4];
    private final int[] piecesInCastle = new int[4];
    private final boolean[][] castlePieces = new boolean[4][4];

    private final List<Point> activePath = new ArrayList<>();
    private final List<Point> activeHomePath = new ArrayList<>();

    private final GameController turns;
    private final Map<Point, Color> homeCells = new HashMap<>();

    /**
     * SRS 3.2.4.3.1 -
     */
    private final boolean[][] piecesOnBoard = new boolean[4][4];
    private final int[][] pieceSteps = new int[4][4];
    private final boolean[][] piecesInHomePath = new boolean[4][4];
    private final boolean[][] finishedPieces = new boolean[4][4];
    private final boolean[][] piecesInInnerPath = new boolean[4][4];
    // SRS 3.2.4.3.2 - Hard level: piece on the middle path (64 squares)
    private final boolean[][] piecesInMiddlePath = new boolean[4][4];
    private int selectedPieceIndex;

    private boolean highlightCastle = false;
    private boolean highlightBoard = false;

    private IntConsumer castlePieceClickListener;
    private IntConsumer boardPieceClickListener;
    private Timer animation;
    private int animatingCorner = -1;
    private int animatingPiece = -1;
    private int stepDelay = 220;
    private Timer highlightPulse;
    private boolean pulsePhase;
    private final PiecePanel piecePanel = new PiecePanel();
    private final BoardDrawingPanel drawingPanel = new BoardDrawingPanel();

    // the kick animation of a capture (the board is an observer of the controller, see startKick)
    private KickEvent kick;
    private Timer kickTimer;
    private Runnable kickFinished;
    private LongSupplier kickClock = System::nanoTime;

    public BoardPanel(GameController turns) {
        this.turns = turns;
        String[] playerColorNames = turns.getPlayerColors();
        rings = turns.getBoardRings();
        size = turns.getBoardSize();
        for (String name : playerColorNames) {
            int c = cornerOf(name);
            activeCorners[c] = true;
            piecesInCastle[c] = 4;
            for (int slot = 0; slot < 4; slot++) {
                castlePieces[c][slot] = true;
            }
        }
        activeCorner = cornerOf(playerColorNames[0]);
        buildBoard();
        turns.randomizeSpecialSquares(
                turns.getBoardSharedRoutes(), rings, homeCells.keySet(),
                new Color[]{Q_EASY, Q_MEDIUM, Q_HARD}, SURPRISE);
        setBackground(new Color(244, 247, 255));
        setPreferredSize(new Dimension(700, 700));
        turns.addObserver(this);
        syncFromModel();
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleClick(e.getPoint());
            }
        });
    }

    private static int cornerOf(String colorName) {
        for (int i = 0; i < 4; i++) {
            if (CORNER_COLOR_NAMES[i].equalsIgnoreCase(colorName)) {
                return i;
            }
        }
        return 0;
    }

    public static Color colorOf(String colorName) {
        return CORNER_COLORS[cornerOf(colorName)];
    }

    public void setCastlePieceClickListener(IntConsumer listener) {
        this.castlePieceClickListener = listener;
    }

    public void setBoardPieceClickListener(IntConsumer listener) {
        this.boardPieceClickListener = listener;
    }

    // ------------------------------------------------------------------
    // ------------------------------------------------------------------

    Point inner(int c, int r) {
        return turns.getInnerBoardPoint(c, r);
    }

    private List<Point> innerPath() {
        return turns.getInnerBoardPath();
    }

    List<Point> ringPath(int ring) {
        return turns.getBoardRingPath(ring);
    }

    private Point ringCell(List<Point> ring, int corner, int step) {
        int sideLen = ring.size() / 4;
        int idx = (corner * sideLen + step) % ring.size();
        if (idx < 0) idx += ring.size();
        return ring.get(idx);
    }

    private void buildBoard() {
        List<Point> inner = innerPath();
        int[] startIdx = {0, 13, 26, 39};
        for (int i = 1; i <= 5; i++) {
            homeCells.put(inner(i, 7), GREEN);
            homeCells.put(inner(7, i), YELLOW);
            homeCells.put(inner(14 - i, 7), BLUE);
            homeCells.put(inner(7, 14 - i), RED);
        }
        for (int c = 0; c < 4; c++) {
            Point star = inner.get((startIdx[c] + 8) % 52);
            turns.addSpecialSquare(star, SquareType.STAR, null, 0);
            Point arrow = inner.get((startIdx[c] + 50) % 52);
            turns.addSpecialSquare(
                    arrow, SquareType.ARROW, CORNER_COLORS[c], c);
            if (rings == 0) {
                turns.addSpecialSquare(
                        inner.get(startIdx[c]), SquareType.START,
                        CORNER_COLORS[c], 0);
            }
        }
        for (int i = 1; i <= 6; i++) {
            switch (activeCorner) {
                case 0: activeHomePath.add(inner(i, 7)); break;
                case 1: activeHomePath.add(inner(7, i)); break;
                case 2: activeHomePath.add(inner(14 - i, 7)); break;
                default: activeHomePath.add(inner(7, 14 - i)); break;
            }
        }
        if (rings == 0) {
            int s = startIdx[activeCorner];
            for (int i = 0; i < inner.size(); i++) {
                activePath.add(inner.get((s + i) % inner.size()));
            }
        }
        if (rings > 0) {
            List<Point> outer = ringPath(0);
            int k = activeCorner;
            Color[] qLevels = {Q_EASY, Q_MEDIUM, Q_HARD, Q_EASY};
            for (int i = 0; i < 4; i++) {
                int c = (k + i) % 4;
                turns.addSpecialSquare(
                        ringCell(outer, c, 0), SquareType.START,
                        CORNER_COLORS[c], 0);
                turns.addSpecialSquare(
                        ringCell(outer, c, 3), SquareType.QUESTION,
                        qLevels[i], 0);
                turns.addSpecialSquare(
                        ringCell(outer, c, 11), SquareType.STAR, null, 0);
            }
            turns.addSpecialSquare(
                    ringCell(outer, (k + 1) % 4, 12),
                    SquareType.QUESTION, Q_MEDIUM, 0);
            turns.addSpecialSquare(
                    ringCell(outer, (k + 2) % 4, 12),
                    SquareType.QUESTION, Q_HARD, 0);
            turns.addSpecialSquare(
                    ringCell(outer, k, 5),
                    SquareType.SURPRISE, SURPRISE, 0);
            turns.addSpecialSquare(
                    ringCell(outer, k, 7),
                    SquareType.SURPRISE, SURPRISE, 0);
            if (rings == 2) {
                List<Point> second = ringPath(1);
                Color[] q2 = {Q_EASY, Q_MEDIUM, Q_HARD};
                for (int i = 0; i < 4; i++) {
                    int c = (k + i) % 4;
                    turns.addSpecialSquare(
                            ringCell(second, c, 11),
                            SquareType.STAR, null, 0);
                    if (i > 0) {
                        turns.addSpecialSquare(
                                ringCell(second, c, 3),
                                SquareType.QUESTION, q2[i - 1], 0);
                    }
                }
                turns.addSpecialSquare(
                        ringCell(second, (k + 2) % 4, 10),
                        SquareType.SURPRISE, SURPRISE, 0);
            }
            // SRS 3.2.4.3.2 - the arrow of each colour is 7 squares before the colour's corner
            // and points inward, like in the sample boards of the project document.
            // The arrows are placed last, so no other square can replace them.
            List<Point> arrowRing = ringPath(0);
            for (int c = 0; c < 4; c++) {
                turns.addSpecialSquare(
                        ringCell(arrowRing, c, arrowRing.size() - ARROW_DISTANCE_FROM_CORNER),
                        SquareType.ARROW, CORNER_COLORS[c], c);
            }
            if (rings == 2) {
                List<Point> middleRing = ringPath(1);
                for (int c = 0; c < 4; c++) {
                    turns.addSpecialSquare(
                            ringCell(middleRing, c, middleRing.size() - ARROW_DISTANCE_FROM_CORNER),
                            SquareType.ARROW, CORNER_COLORS[c], c);
                }
            }
            for (int i = 0; i < outer.size(); i++) {
                activePath.add(ringCell(outer, k, i));
            }
        }
    }

    // ------------------------------------------------------------------
    // ------------------------------------------------------------------

    public void highlightCastlePieces() {
        highlightCastle = true;
        highlightBoard = false;
        startHighlightPulse(true);
    }

    public void highlightBoardPiece() {
        highlightBoard = true;
        highlightCastle = false;
        startHighlightPulse(true);
    }

    public void highlightCastlePieces(boolean pulse) {
        highlightCastle = true;
        highlightBoard = false;
        startHighlightPulse(pulse);
    }

    public void highlightBoardPiece(boolean pulse) {
        highlightBoard = true;
        highlightCastle = false;
        startHighlightPulse(pulse);
    }

    public void clearHighlight() {
        highlightCastle = false;
        highlightBoard = false;
        if (highlightPulse != null) {
            highlightPulse.stop();
            highlightPulse = null;
        }
        repaint();
    }

    private void startHighlightPulse(boolean pulse) {
        if (highlightPulse != null) {
            highlightPulse.stop();
        }
        pulsePhase = false;
        if (!pulse) {
            highlightPulse = null;
            repaint();
            return;
        }
        highlightPulse = new Timer(420, e -> {
            pulsePhase = !pulsePhase;
            repaint();
        });
        highlightPulse.start();
        repaint();
    }

    public boolean placeActivePieceOnStart(int slot) {
        if (slot < 0 || slot >= 4) return false;
        if (!castlePieces[activeCorner][slot]) {
            if (piecesOnBoard[activeCorner][slot] && isModelPieceOnBoard(activeCorner, slot)) {
                selectedPieceIndex = slot;
                clearHighlight();
                repaint();
                return true;
            }
            return false;
        }
        castlePieces[activeCorner][slot] = false;
        piecesInCastle[activeCorner]--;
        piecesOnBoard[activeCorner][slot] = true;
        pieceSteps[activeCorner][slot] = 0;
        piecesInHomePath[activeCorner][slot] = false;
        piecesInInnerPath[activeCorner][slot] = false;
        piecesInMiddlePath[activeCorner][slot] = false;
        selectedPieceIndex = slot;
        clearHighlight();
        repaint();
        return true;
    }

 // החזרת כלי פעיל לטירה בתצוגת הלוח
    public boolean showActivePieceReturnedToCastle(int pieceIndex) {
        if (pieceIndex < 0 || pieceIndex >= 4) {
            return false;
        }
        if (!piecesOnBoard[activeCorner][pieceIndex] && castlePieces[activeCorner][pieceIndex]) {
            if (!finishedPieces[activeCorner][pieceIndex]
                    && isModelPieceInCastle(activeCorner, pieceIndex)) {
                selectedPieceIndex = pieceIndex;
                clearHighlight();
                repaint();
                return true;
            }
            return false;
        }
        if (!piecesOnBoard[activeCorner][pieceIndex]
                || castlePieces[activeCorner][pieceIndex]) {
            return false;
        }

        piecesOnBoard[activeCorner][pieceIndex] = false;
        castlePieces[activeCorner][pieceIndex] = true;
        piecesInCastle[activeCorner]++;
        pieceSteps[activeCorner][pieceIndex] = 0;
        piecesInHomePath[activeCorner][pieceIndex] = false;
        piecesInInnerPath[activeCorner][pieceIndex] = false;
        piecesInMiddlePath[activeCorner][pieceIndex] = false;

        selectedPieceIndex = pieceIndex;
        clearHighlight();
        repaint();
        return true;
    }

    /**
     * SRS 3.2.5.3.1 - the controller checks whether the piece that just stopped captures
     * an opponent; the captured piece is shown back in its castle.
     *
     * @return a message for the players, or null when nothing was captured
     */
    public String resolveCapture(int movingPlayer, int movingPiece) {
        return resolveCapture(movingPlayer, movingPiece, null);
    }

    /**
     * Same as {@link #resolveCapture(int, int)}, and when a piece was captured the capture is shown
     * as a kick animation: {@code onFinished} runs when the animation is over, so the game goes on
     * only after the captured piece has landed in its castle. When nothing was captured the method
     * returns null and {@code onFinished} is not called (the caller just carries on).
     * Whether a capture happens is decided only by the controller (protected squares, blocks...).
     */
    public String resolveCapture(int movingPlayer, int movingPiece, Runnable onFinished) {
        endKick();
        int[] captured = turns.captureOpponentAt(movingPlayer, movingPiece);
        if (captured == null) {
            return null;
        }
        // Observer (syncFromModel) has already updated board state from the model.
        // startKick (triggered by the controller's capture event above) has started the kick
        if (kick != null) {
            kickFinished = onFinished;
        } else if (onFinished != null) {
            SwingUtilities.invokeLater(onFinished);
        }
        repaint();
        return turns.getPlayerNames()[movingPlayer] + " captured a piece of "
                + turns.getPlayerNames()[captured[0]] + " - it kicked it back to its castle. ";
    }

    // ------------------------------------------------------------------
    // Kick animation (Observer: the controller tells the board about the capture)
    // ------------------------------------------------------------------

    /** Observer: the controller reports a capture, the board starts the kick animation. */
    private void startKick(int[] capture) {
        endKick();
        int attacker = cornerOf(turns.getPlayerColors()[capture[0]]);
        int victim = cornerOf(turns.getPlayerColors()[capture[2]]);
        kick = new KickEvent(attacker, capture[1], victim, capture[3],
                new Point(capture[4], capture[5]), kickClock.getAsLong());
        kickTimer = new Timer(16, e -> {
            repaint();
            if (kick != null && kickSeconds() >= KickEvent.TOTAL) {
                endKick();
            }
        });
        kickTimer.start();
        repaint();
    }

    /** Ends the kick (also when a new one starts) and lets the game go on. */
    private void endKick() {
        if (kickTimer != null) {
            kickTimer.stop();
            kickTimer = null;
        }
        boolean wasPlaying = kick != null;
        kick = null;
        Runnable next = kickFinished;
        kickFinished = null;
        if (wasPlaying) {
            repaint();
        }
        if (next != null) {
            next.run();
        }
    }

    /** True while a kick animation is playing. */
    public boolean isKickPlaying() {
        return kick != null;
    }

    /** Length of the kick animation in seconds. */
    public static double kickDurationSeconds() {
        return KickEvent.TOTAL;
    }

    KickEvent kickEvent() {
        return kick;
    }

    /** Seconds since the kick started, or -1 when there is none. */
    double kickSeconds() {
        KickEvent k = kick;
        return k == null ? -1 : (kickClock.getAsLong() - k.startNanos) / 1e9;
    }

    /** For the render harness: replaces the clock of the animation. */
    void setKickClock(LongSupplier clock) {
        this.kickClock = clock;
    }

    // עדכון מיקום כלי יריב ללא שינוי התור הפעיל
    public boolean showOtherPlayerPieceStep(
            int playerIndex, int pieceIndex, int step) {

        if (playerIndex < 0 || playerIndex >= turns.getPlayerCount()
                || pieceIndex < 0 || pieceIndex >= 4 || step < 0) {
            return false;
        }

        int corner = cornerOf(turns.getPlayerColors()[playerIndex]);

        if (!piecesOnBoard[corner][pieceIndex]
                || step >= routeForPlayerPiece(corner, pieceIndex).size()) {
            return false;
        }

        pieceSteps[corner][pieceIndex] = step;
        repaint();
        return true;
    }

    public int getActivePieceStep() {
        return pieceSteps[activeCorner][selectedPieceIndex];
    }

    public boolean hasPieceInCastle() {
        return piecesInCastle[activeCorner] > 0;
    }

    public boolean hasPieceOnBoard() {
        for (int pieceIndex = 0; pieceIndex < 4; pieceIndex++) {
            if (piecesOnBoard[activeCorner][pieceIndex]) {
                return true;
            }
        }
        return false;
    }

    public boolean showActivePieceInHomePath(int pieceIndex) {
        return showActivePieceInHomePath(pieceIndex, 0);
    }

    public boolean showActivePieceInHomePath(int pieceIndex, int homeStep) {
        if (pieceIndex < 0 || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || homeStep < 0
                || homeStep >= activeHomePath.size()) {
            return false;
        }
        piecesInHomePath[activeCorner][pieceIndex] = true;
        pieceSteps[activeCorner][pieceIndex] = homeStep;
        selectedPieceIndex = pieceIndex;
        repaint();
        return true;
    }

    public boolean showActivePieceInInnerPath(int pieceIndex, int innerStep) {
        if (rings == 0
                || pieceIndex < 0
                || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]
                || innerStep < 0
                || innerStep >= innerPath().size()) {
            return false;
        }
        piecesInInnerPath[activeCorner][pieceIndex] = true;
        piecesInMiddlePath[activeCorner][pieceIndex] = false;
        pieceSteps[activeCorner][pieceIndex] = innerStep;
        selectedPieceIndex = pieceIndex;
        repaint();
        return true;
    }

    /** SRS 3.2.4.3.2 - Hard level: shows a piece on the middle path (64 squares). */
    public boolean showActivePieceInMiddlePath(int pieceIndex, int middleStep) {
        if (rings != 2
                || pieceIndex < 0
                || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]
                || piecesInInnerPath[activeCorner][pieceIndex]
                || middleStep < 0
                || middleStep >= middleRouteForCorner(activeCorner).size()) {
            return false;
        }
        piecesInMiddlePath[activeCorner][pieceIndex] = true;
        pieceSteps[activeCorner][pieceIndex] = middleStep;
        selectedPieceIndex = pieceIndex;
        repaint();
        return true;
    }

    public boolean isActivePieceInMiddlePath(int pieceIndex) {
        return pieceIndex >= 0
                && pieceIndex < 4
                && piecesInMiddlePath[activeCorner][pieceIndex];
    }

    /**
     * SRS 3.2.4.3.2 - the step of the piece's own-colour arrow on its current path,
     * or -1 when there is none (home path, inner path or Easy level).
     */
    public int getOwnArrowStep(int pieceIndex) {
        if (rings == 0
                || pieceIndex < 0 || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]
                || piecesInInnerPath[activeCorner][pieceIndex]) {
            return -1;
        }
        List<Point> route = currentPieceRoute(pieceIndex);
        Color own = CORNER_COLORS[activeCorner];
        for (int step = 0; step < route.size(); step++) {
            Point position = route.get(step);
            if (turns.getSpecialSquareType(position)
                    == SquareType.ARROW
                    && own.equals(
                            turns.getSpecialSquareColor(position))) {
                return step;
            }
        }
        return -1;
    }

    public boolean showActivePieceFinished(int pieceIndex) {
        if (pieceIndex < 0 || pieceIndex >= 4) {
            return false;
        }
        if (finishedPieces[activeCorner][pieceIndex] && !piecesOnBoard[activeCorner][pieceIndex]) {
            if (isModelPieceFinished(activeCorner, pieceIndex)) {
                selectedPieceIndex = pieceIndex;
                clearHighlight();
                repaint();
                return true;
            }
            return false;
        }
        if (!piecesOnBoard[activeCorner][pieceIndex]
                || finishedPieces[activeCorner][pieceIndex]) {
            return false;
        }
        finishedPieces[activeCorner][pieceIndex] = true;
        piecesOnBoard[activeCorner][pieceIndex] = false;
        selectedPieceIndex = pieceIndex;
        clearHighlight();
        repaint();
        return true;
    }

    public int getActiveFinishedPieceCount() {
        int count = 0;
        for (int piece = 0; piece < 4; piece++) {
            if (finishedPieces[activeCorner][piece]) {
                count++;
            }
        }
        return count;
    }

    public boolean isActivePieceFinished(int pieceIndex) {
        return pieceIndex >= 0
                && pieceIndex < 4
                && finishedPieces[activeCorner][pieceIndex];
    }

    public boolean isActivePieceInInnerPath(int pieceIndex) {
        return pieceIndex >= 0
                && pieceIndex < 4
                && piecesInInnerPath[activeCorner][pieceIndex];
    }

    public boolean isActivePieceInHomePath(int pieceIndex) {
        return pieceIndex >= 0 && pieceIndex < 4
                && piecesInHomePath[activeCorner][pieceIndex];
    }
    public int getActiveRouteSize() {
        return getActiveRouteSize(selectedPieceIndex);
    }

    public int getActiveRouteSize(int pieceIndex) {
        if (pieceIndex < 0 || pieceIndex >= 4) {
            return 0;
        }
        return currentPieceRoute(pieceIndex).size();    }
    public String getSquareEventAtStep(int pieceIndex, int step) {
        if (pieceIndex < 0 || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]) {
            return "NONE";
        }
        List<Point> route = currentPieceRoute(pieceIndex);
        if (step < 0 || step >= route.size()) {
            return "NONE";
        }
        SquareType type =
                turns.getSpecialSquareType(route.get(step));
        if (type == SquareType.QUESTION) {
            return "QUESTION";
        }
        if (type == SquareType.SURPRISE) {
            return "SURPRISE";
        }
        return "NONE";
    }
    

    /**
     * מחזירה את רמת הקושי של משבצת השאלה
     * לפי מיקום הכלי במסלול הפעיל.
     */
    public String getQuestionDifficultyAtStep(
            int pieceIndex, int step) {

        // בדיקת תקינות הכלי ומצבו בלוח
        if (pieceIndex < 0 || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]) {
            return null;
        }

        // איתור המשבצת במסלול הפעיל של הכלי
        List<Point> route = currentPieceRoute(pieceIndex);

        if (step < 0 || step >= route.size()) {
            return null;
        }

        // קבלת רמת הקושי מה-Controller ומה-Model
        return turns.getSpecialSquareQuestionDifficulty(
                route.get(step));
    }


    /**
     */
    public Color getArrowColorAtStep(int pieceIndex, int step) {
        if (pieceIndex < 0 || pieceIndex >= 4
                || !piecesOnBoard[activeCorner][pieceIndex]
                || piecesInHomePath[activeCorner][pieceIndex]) {
            return null;
        }
        List<Point> route = currentPieceRoute(pieceIndex);
        if (step < 0 || step >= route.size()) {
            return null;
        }
        Point position = route.get(step);
        return turns.getSpecialSquareType(position)
                == SquareType.ARROW
                ? turns.getSpecialSquareColor(position) : null;
    }

    public int getActiveHomePathSize() {
        return activeHomePath.size();
    }

    public int getSharedRouteCount() {
        return turns.getBoardSharedRoutes().size();
    }

    public int getSharedRouteSize(int routeIndex) {
        return turns.getBoardSharedRoutes().get(routeIndex).size();
    }
    public void setActivePlayerColor(String colorName) {
        activeCorner = cornerOf(colorName);
        rebuildActivePath();
    }

    private void rebuildActivePath() {
        List<Point> inner = innerPath();
        int[] startIdx = {0, 13, 26, 39};
        activeHomePath.clear();
        for (int i = 1; i <= 6; i++) {
            switch (activeCorner) {
                case 0: activeHomePath.add(inner(i, 7)); break;
                case 1: activeHomePath.add(inner(7, i)); break;
                case 2: activeHomePath.add(inner(14 - i, 7)); break;
                default: activeHomePath.add(inner(7, 14 - i)); break;
            }
        }
        activePath.clear();
        if (rings == 0) {
            int s = startIdx[activeCorner];
            for (int i = 0; i < inner.size(); i++) {
                activePath.add(inner.get((s + i) % inner.size()));
            }
        } else {
            List<Point> outer = ringPath(0);
            for (int i = 0; i < outer.size(); i++) {
                activePath.add(ringCell(outer, activeCorner, i));
            }
        }
        repaint();
    }

    /**
     * SRS 3.2.4.3.2 - the inner path (52 squares). The piece enters it on the square the
     * arrow of the previous ring points to, which is the square just before the player's
     * start square on the basic board, goes once around the board and ends on its own
     * inner arrow, next to the home path.
     */
    private List<Point> innerRouteForCorner(int corner) {
        List<Point> base = innerPath();
        List<Point> result = new ArrayList<>();
        int first = corner * 13 - 1;
        for (int i = 0; i < base.size(); i++) {
            result.add(base.get(Math.floorMod(first + i, base.size())));
        }
        return result;
    }

    /** SRS 3.2.4.3.2 - Hard level: the middle ring (64 squares), ending on the middle arrow. */
    private List<Point> middleRouteForCorner(int corner) {
        List<Point> middle = ringPath(1);
        List<Point> result = new ArrayList<>();
        // the first square is the one the outer arrow points to; the last one is the middle arrow
        int first = middle.size() - ARROW_DISTANCE_FROM_CORNER + 1;
        for (int i = 0; i < middle.size(); i++) {
            result.add(ringCell(middle, corner, first + i));
        }
        return result;
    }

    private List<Point> currentPieceRoute(int pieceIndex) {
        if (piecesInHomePath[activeCorner][pieceIndex]) {
            return activeHomePath;
        }
        if (piecesInInnerPath[activeCorner][pieceIndex]) {
            return innerRouteForCorner(activeCorner);
        }
        if (piecesInMiddlePath[activeCorner][pieceIndex]) {
            return middleRouteForCorner(activeCorner);
        }
        return activePath;
    }

    /**
     * SRS 3.2.4.3.1 -
     *
     */
 // אנימציית תנועה של כלי יריב ללא שינוי השחקן הפעיל
    public void animateOtherPlayerPiece(
            int playerIndex, int pieceIndex,
            int startStep, int targetStep, Runnable onDone) {

        if (playerIndex < 0 || playerIndex >= turns.getPlayerCount()
                || pieceIndex < 0 || pieceIndex >= 4) {
            throw new IllegalArgumentException("Invalid opponent piece");
        }

        int corner = cornerOf(turns.getPlayerColors()[playerIndex]);

        if (!piecesOnBoard[corner][pieceIndex]) {
            throw new IllegalStateException(
                    "Opponent piece is not on board");
        }

        if (animation != null && animation.isRunning()) {
            animation.stop();
        }

        animatingCorner = corner;
        animatingPiece = pieceIndex;
        pieceSteps[corner][pieceIndex] = startStep;
        final int[] position = {startStep};

        animation = new Timer(220, null);

        animation.addActionListener(e -> {
            if (position[0] == targetStep) {
                animation.stop();
                animatingCorner = -1;
                animatingPiece = -1;
                syncFromModel();
                if (onDone != null) {
                    onDone.run();
                }
                return;
            }

            position[0] += Integer.signum(targetStep - position[0]);
            pieceSteps[corner][pieceIndex] = position[0];
            repaint();
        });

        animation.start();
    }

    public void animatePiece(
            int pieceIndex,
            int startStep,
            int targetStep,
            Runnable onDone) {
        if (pieceIndex < 0 || pieceIndex >= 4) {
            return;
        }
        clearHighlight();
        selectedPieceIndex = pieceIndex;
        if (animation != null && animation.isRunning()) {
            animation.stop();
        }
        animatingCorner = activeCorner;
        animatingPiece = pieceIndex;
        pieceSteps[activeCorner][pieceIndex] = startStep;
        final boolean forward = targetStep >= startStep;
        final int[] remaining = {
            Math.abs(targetStep - startStep)
        };
        animation = new Timer(stepDelay, null);
        animation.addActionListener(e -> {
            if (remaining[0] == 0) {
                animation.stop();
                animatingCorner = -1;
                animatingPiece = -1;
                syncFromModel();
                if (onDone != null) {
                    onDone.run();
                }
                return;
            }
            if (forward) {
                pieceSteps[activeCorner][pieceIndex]++;
            } else {
                pieceSteps[activeCorner][pieceIndex]--;
            }
            remaining[0]--;
            repaint();
        });
        animation.start();
    }

    // ------------------------------------------------------------------
    // Observer synchronization with GameController (Model -> Controller -> View)
    // ------------------------------------------------------------------

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (GameController.CAPTURE_EVENT.equals(evt.getPropertyName())) {
            // runs at once (the capture happens on the UI thread) so resolveCapture sees the kick
            startKick((int[]) evt.getNewValue());
        } else if (SwingUtilities.isEventDispatchThread()) {
            syncFromModel();
        } else {
            SwingUtilities.invokeLater(this::syncFromModel);
        }
    }

    public void removeObservers() {
        turns.removeObserver(this);
    }

    public void syncFromModel() {
        String[] colors = turns.getPlayerColors();
        for (int player = 0; player < colors.length; player++) {
            int corner = cornerOf(colors[player]);
            int castleCount = 0;
            for (int pieceIndex = 0; pieceIndex < 4; pieceIndex++) {
                if (animation != null && animation.isRunning()
                        && corner == animatingCorner && pieceIndex == animatingPiece) {
                    if (castlePieces[corner][pieceIndex]) {
                        castleCount++;
                    }
                    continue;
                }
                PieceState state = turns.getPieceState(player, pieceIndex);
                boolean inCastle = state == PieceState.CASTLE;
                castlePieces[corner][pieceIndex] = inCastle;
                if (inCastle) {
                    castleCount++;
                }
                piecesOnBoard[corner][pieceIndex] =
                        state == PieceState.BOARD || state == PieceState.HOME_PATH;
                piecesInHomePath[corner][pieceIndex] = state == PieceState.HOME_PATH;
                finishedPieces[corner][pieceIndex] = state == PieceState.FINISHED;
                piecesInInnerPath[corner][pieceIndex] =
                        turns.isPieceInInnerPath(player, pieceIndex);
                piecesInMiddlePath[corner][pieceIndex] =
                        turns.isPieceInMiddlePath(player, pieceIndex);
                pieceSteps[corner][pieceIndex] =
                        inCastle ? 0 : turns.getPieceSteps(player, pieceIndex);
            }
            piecesInCastle[corner] = castleCount;
        }
        repaint();
    }

    private int playerIndexForCorner(int corner) {
        String[] colors = turns.getPlayerColors();
        for (int i = 0; i < colors.length; i++) {
            if (cornerOf(colors[i]) == corner) {
                return i;
            }
        }
        return -1;
    }

    private boolean isModelPieceInCastle(int corner, int pieceIndex) {
        int player = playerIndexForCorner(corner);
        return player >= 0 && turns.getPieceState(player, pieceIndex) == PieceState.CASTLE;
    }

    private boolean isModelPieceOnBoard(int corner, int pieceIndex) {
        int player = playerIndexForCorner(corner);
        if (player < 0) return false;
        PieceState state = turns.getPieceState(player, pieceIndex);
        return state == PieceState.BOARD || state == PieceState.HOME_PATH;
    }

    private boolean isModelPieceFinished(int corner, int pieceIndex) {
        int player = playerIndexForCorner(corner);
        return player >= 0 && turns.getPieceState(player, pieceIndex) == PieceState.FINISHED;
    }

    // ------------------------------------------------------------------
    // Read-only access for the 3D board (Board3DPanel) and the minimap
    // ------------------------------------------------------------------

    static Color cornerColor(int corner) {
        return CORNER_COLORS[Math.floorMod(corner, 4)];
    }

    /** Corner (0-3) of the player whose turn it is. */
    int turnCorner() {
        try {
            return cornerOf(turns.getCurrentPlayerColor());
        } catch (RuntimeException e) {
            return activeCorner;
        }
    }

    String turnName() {
        try {
            return turns.getCurrentPlayerName();
        } catch (RuntimeException e) {
            return "";
        }
    }

    boolean pieceInCastle(int corner, int slot) {
        return castlePieces[corner][slot];
    }

    boolean pieceFinished(int corner, int pieceIndex) {
        return finishedPieces[corner][pieceIndex];
    }

    /** Board cell the piece stands on, or null when it is in the castle or already home. */
    Point pieceCell(int corner, int pieceIndex) {
        if (!activeCorners[corner] || !piecesOnBoard[corner][pieceIndex]) {
            return null;
        }
        List<Point> route = routeForPlayerPiece(corner, pieceIndex);
        if (route.isEmpty()) {
            return null;
        }
        int step = Math.max(0, Math.min(pieceSteps[corner][pieceIndex], route.size() - 1));
        return route.get(step);
    }

    /**
     * The square {@code ahead} steps further along the route of this piece (negative = behind),
     * clamped to the route. Used to point the 3D camera along the path.
     */
    Point routeCell(int corner, int pieceIndex, int ahead) {
        if (!activeCorners[corner]) {
            return null;
        }
        List<Point> route = routeForPlayerPiece(corner, pieceIndex);
        if (route.isEmpty()) {
            return null;
        }
        int step = Math.max(0, Math.min(pieceSteps[corner][pieceIndex], route.size() - 1));
        return route.get(Math.max(0, Math.min(route.size() - 1, step + ahead)));
    }

    int[] finishedCounts() {
        return finishedPieceCounts();
    }

    boolean castleHighlighted() {
        return highlightCastle;
    }

    boolean boardHighlighted() {
        return highlightBoard;
    }

    /** Changes whenever a piece moves, leaves a castle or finishes (lets the minimap redraw only when needed). */
    int stateSignature() {
        int h = 17;
        for (int corner = 0; corner < 4; corner++) {
            for (int idx = 0; idx < 4; idx++) {
                Point c = pieceCell(corner, idx);
                h = h * 31 + (c == null ? -1 : c.x * 100 + c.y);
                h = h * 31 + (castlePieces[corner][idx] ? 1 : 0);
                h = h * 31 + (finishedPieces[corner][idx] ? 1 : 0);
            }
        }
        return h;
    }

    /** Same effect as clicking a castle piece on the flat board. */
    void fireCastleClick(int slot) {
        if (castlePieceClickListener != null) {
            castlePieceClickListener.accept(slot);
        }
    }

    /** Same effect as clicking a piece on the flat board. */
    void fireBoardClick(int pieceIndex) {
        selectedPieceIndex = pieceIndex;
        if (boardPieceClickListener != null) {
            boardPieceClickListener.accept(pieceIndex);
        }
    }

    /** Milliseconds between two steps of a moving piece (default 220). */
    void setStepDelay(int milliseconds) {
        stepDelay = Math.max(60, milliseconds);
    }

    /** Paints the whole board, scaled to fit a square of the given size (for the minimap). */
    void paintScaled(Graphics2D g2, int targetSize) {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        double scale = targetSize / (double) Math.min(w, h);
        Graphics2D g = (Graphics2D) g2.create();
        g.translate((targetSize - w * scale) / 2.0, (targetSize - h * scale) / 2.0);
        g.scale(scale, scale);
        g.clipRect(0, 0, w, h);
        paintComponent(g);
        g.dispose();
    }

    // ------------------------------------------------------------------
    // Mouse handling
    // ------------------------------------------------------------------

    int cellSize() {
        return Math.max(10, Math.min(getWidth(), getHeight()) / size);
    }

    int originX() {
        return (getWidth() - cellSize() * size) / 2;
    }

    int originY() {
        return (getHeight() - cellSize() * size) / 2;
    }

    Point castleOrigin(int corner) {
        int c = (corner == 1 || corner == 2) ? 9 : 0;
        int r = (corner == 2 || corner == 3) ? 9 : 0;
        return inner(c, r);
    }

    double[] slotCenter(int corner, int slot) {
        Point o = castleOrigin(corner);
        double[][] offsets = {{2, 2}, {4, 2}, {2, 4}, {4, 4}};
        int cs = cellSize();
        return new double[]{
            originX() + (o.x + offsets[slot][0]) * cs,
            originY() + (o.y + offsets[slot][1]) * cs
        };
    }

    private void handleClick(Point p) {
        if (castlePieceClickListener == null
                && boardPieceClickListener == null) {
            return;
        }
        int cs = cellSize();
        if (highlightCastle) {
            for (int s = 0; s < 4; s++) {
                if (!castlePieces[activeCorner][s]) continue;
                double[] c = slotCenter(activeCorner, s);
                if (p.distance(c[0], c[1]) <= cs * 0.8) {
                    if (castlePieceClickListener != null) {
                        castlePieceClickListener.accept(s);
                    }
                    return;
                }
            }
        }
        if (highlightBoard) {
            for (int pieceIndex = 0; pieceIndex < 4; pieceIndex++) {
                if (!piecesOnBoard[activeCorner][pieceIndex]) {
                    continue;
                }
                List<Point> route = currentPieceRoute(pieceIndex);
                int step = Math.min(pieceSteps[activeCorner][pieceIndex], route.size() - 1);
                Point cell = route.get(step);
                Rectangle bounds = new Rectangle(originX() + cell.x * cs, originY() + cell.y * cs, cs, cs);
                if (bounds.contains(p)) {
                    selectedPieceIndex = pieceIndex;
                    if (boardPieceClickListener != null) {
                        boardPieceClickListener.accept(pieceIndex);
                    }
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Painting
    // ------------------------------------------------------------------

    private List<Point> routeForPlayerPiece(int corner, int pieceIndex) {
        if (corner == activeCorner) {
            return currentPieceRoute(pieceIndex);
        }
        List<Point> route = new ArrayList<>();
        if (piecesInHomePath[corner][pieceIndex]) {
            for (int i = 1; i <= 6; i++) {
                switch (corner) {
                    case 0: route.add(inner(i, 7)); break;
                    case 1: route.add(inner(7, i)); break;
                    case 2: route.add(inner(14 - i, 7)); break;
                    default: route.add(inner(7, 14 - i)); break;
                }
            }
        }
        else if (piecesInInnerPath[corner][pieceIndex]) {
            route.addAll(innerRouteForCorner(corner));
        }
        else if (piecesInMiddlePath[corner][pieceIndex]) {
            route.addAll(middleRouteForCorner(corner));
        }
        else if (rings == 0) {
            List<Point> innerRoute = innerPath();
            int[] startIdx = {0, 13, 26, 39};
            for (int i = 0; i < innerRoute.size(); i++) {
                route.add(innerRoute.get(
                    (startIdx[corner] + i) % innerRoute.size()
                ));
            }
        }
        else {
            List<Point> outerRoute = ringPath(0);
            for (int i = 0; i < outerRoute.size(); i++) {
                route.add(ringCell(outerRoute, corner, i));
            }
        }
        return route;
    }

    int getRings() {
        return rings;
    }

    int getBoardSize() {
        return size;
    }

    boolean isActiveCorner(int corner) {
        return activeCorners[corner];
    }

    Color homeCellColor(Point point) {
        return homeCells.get(point);
    }

    Iterable<Point> specialSquarePositions() {
        return turns.getSpecialSquarePositions();
    }

    SquareType specialSquareType(Point position) {
        return turns.getSpecialSquareType(position);
    }

    Color specialSquareColor(Point position) {
        return turns.getSpecialSquareColor(position);
    }

    int specialSquareDirection(Point position) {
        return turns.getSpecialSquareDirection(position);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int cs = cellSize();
        int ox = originX();
        int oy = originY();
        drawingPanel.drawBoard(g2, this);
        piecePanel.drawFinishedPieceCounters(
            g2, cs, ox, oy, finishedPieceCounts(), CORNER_COLORS
        );
        // Pieces in castles
        for (int corner = 0; corner < 4; corner++) {
            for (int s = 0; s < 4; s++) {
                if (!castlePieces[corner][s]) continue;
                if (kick != null && kick.isVictim(corner, s)) continue;   // it is flying, see drawKick
                double[] c = slotCenter(corner, s);
                boolean hl = highlightCastle && corner == activeCorner;
                piecePanel.drawPiece(
                    g2, c[0], c[1], cs, CORNER_COLORS[corner], hl, pulsePhase
                );
            }
        }
        for (int corner = 0; corner < 4; corner++) {
            if (!activeCorners[corner]) {
                continue;
            }
            for (int pieceIndex = 0; pieceIndex < 4; pieceIndex++) {
                if (!piecesOnBoard[corner][pieceIndex]) {
                    continue;
                }
                if (kick != null && kick.isAttacker(corner, pieceIndex)) {
                    continue;   // drawn by the kick
                }
                List<Point> route = routeForPlayerPiece(
                    corner, pieceIndex
                );
                if (route.isEmpty()) {
                    continue;
                }
                int step = Math.max(0,
                    Math.min(pieceSteps[corner][pieceIndex],
                             route.size() - 1));
                Point cell = route.get(step);
                boolean highlighted =
                    highlightBoard && corner == activeCorner;
                piecePanel.drawPiece(
                    g2,
                    ox + (cell.x + 0.5) * cs,
                    oy + (cell.y + 0.5) * cs,
                    cs,
                    CORNER_COLORS[corner],
                    highlighted,
                    pulsePhase
                );
            }
        }
        drawDoubleBlocks(g2, cs, ox, oy);
        drawKick(g2, cs, ox, oy);
        g2.dispose();
    }

    /** The kick of a capture: the attacker kicks, the captured piece flies to its castle. */
    private void drawKick(Graphics2D g2, int cs, int ox, int oy) {
        KickEvent k = kick;
        if (k == null) {
            return;
        }
        double[] target = slotCenter(k.victimCorner, k.victimSlot);
        KickPainter.draw(g2, piecePanel, cs, ox + (k.cell.x + 0.5) * cs, oy + (k.cell.y + 0.5) * cs,
                target[0], target[1], CORNER_COLORS[k.attackerCorner], CORNER_COLORS[k.victimCorner],
                KickStyle.CLASSIC, kickSeconds());
    }

    /** SRS 3.2.5.3.3 - a golden double ring marks every square that holds a Double Block. */
    private void drawDoubleBlocks(Graphics2D g2, int cs, int ox, int oy) {
        for (Point block : turns.getDoubleBlockPositions()) {
            double cx = ox + (block.x + 0.5) * cs;
            double cy = oy + (block.y + 0.5) * cs;
            g2.setColor(new Color(255, 196, 40, 235));
            g2.setStroke(new BasicStroke(Math.max(2f, cs * 0.09f)));
            double outer = cs * 0.50;
            g2.draw(new java.awt.geom.Ellipse2D.Double(cx - outer, cy - outer, 2 * outer, 2 * outer));
            g2.setColor(new Color(255, 255, 255, 230));
            g2.setStroke(new BasicStroke(Math.max(1f, cs * 0.04f)));
            double inner = cs * 0.43;
            g2.draw(new java.awt.geom.Ellipse2D.Double(cx - inner, cy - inner, 2 * inner, 2 * inner));
        }
    }

    private int[] finishedPieceCounts() {
        int[] counts = new int[4];
        for (int corner = 0; corner < 4; corner++) {
            for (int piece = 0; piece < 4; piece++) {
                if (finishedPieces[corner][piece]) {
                    counts[corner]++;
                }
            }
        }
        return counts;
    }

}
