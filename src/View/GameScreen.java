package View;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import javax.swing.border.EmptyBorder;
import Controller.HistoryController;
import Controller.MovementController;
import Controller.GameController;
import Controller.TurnController;
import Enums.RollAction;
import Enums.SquareType;
import Enums.Stage;

public class GameScreen extends JPanel implements PropertyChangeListener {

    static final Color BACKGROUND = new Color(14, 22, 54);
    static final Color PRIMARY = new Color(75, 110, 248);
    static final Color MUTED = new Color(110, 122, 150);
    static final Color INK = new Color(14, 23, 55);

    private final String difficulty;

    // 3D prototype: the whole game is shown on a 2.5D board (Board3DPanel) instead of the flat one.
    private final boolean threeD;
    private Board3DPanel board3D;
    private final WorldTheme theme;
    private JLabel boardTitle;

    private final BoardPanel board;
    private final JLabel timerLabel;
    private final JButton fullscreenButton;
    private final JButton soundButton;
    private final GameSidebarPanel sidebar;

    private Timer gameTimer;

    // SRS 3.2.8 - the finished game is saved once; the message is shown on the end screen
    private boolean gameOverHandled;
    private String historyNote = "";
    // the last capture message stays on the status line until the next roll
    private String captureNote = "";
    // true when the move that just ended captured a piece (such a move cannot be taken back)
    private boolean moveHadCapture;
    // true when the move that is being played went through an arrow (such a move cannot be taken back)
    private boolean crossedArrow;
    private final HistoryController history;
    private final MovementController pieces;
    private final GameController turns;
    private final TurnController turnController;

    public GameScreen(GameController turns, String difficulty) {
        this(turns, difficulty, false);
    }

    /** @param threeD true = play on the 3D board (3D prototype) */
    public GameScreen(GameController turns, String difficulty, boolean threeD) {
        this(turns, difficulty, threeD, Themes.defaultTheme());
    }

    /** @param theme the world of the 3D version (Strategy pattern, see {@link WorldTheme}); ignored in 2D */
    GameScreen(GameController turns, String difficulty, boolean threeD, WorldTheme theme) {
        this.threeD = threeD;
        this.theme = theme;
        this.turns = turns;
        this.difficulty = difficulty == null ? "Easy" : difficulty;
        this.history = HistoryController.getInstance();
        this.pieces = turns.getMovementController();
        this.turnController = turns.getTurnController();
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(15, 20, 18, 20));
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(0, 56));
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        JLabel brand = new JLabel("LUDO  /  GAME ARENA");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 24));
        brand.setForeground(Color.WHITE);
        JLabel tagline = new JLabel("Let the game begin!");
        tagline.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        tagline.setForeground(new Color(191, 203, 242));
        heading.add(brand);
        heading.add(Box.createVerticalStrut(2));
        heading.add(tagline);
        header.add(heading, BorderLayout.WEST);
        JPanel headerBadges = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 7));
        headerBadges.setOpaque(false);
        JLabel level = new JLabel("  " + this.difficulty.toUpperCase() + " MODE  ");
        level.setOpaque(true);
        level.setBackground(new Color(84, 83, 168));
        level.setForeground(Color.WHITE);
        level.setFont(new Font("Segoe UI", Font.BOLD, 12));
        level.setBorder(new EmptyBorder(3, 10, 3, 10));
        if (threeD) {
            JLabel mode3d = new JLabel("  3D  ·  " + theme.title().toUpperCase() + "  ");
            mode3d.setOpaque(true);
            mode3d.setBackground(new Color(255, 190, 75));
            mode3d.setForeground(INK);
            mode3d.setFont(new Font("Segoe UI", Font.BOLD, 12));
            mode3d.setBorder(new EmptyBorder(3, 10, 3, 10));
            mode3d.setToolTipText("3D world: " + theme.title());
            headerBadges.add(mode3d);
        }
        headerBadges.add(level);
        timerLabel = new JLabel("00:00:00");
        timerLabel.setFont(new Font("Segoe UI", Font.BOLD, 17));
        timerLabel.setForeground(Color.WHITE);
        headerBadges.add(timerLabel);
        fullscreenButton = new JButton("Full Screen");
        fullscreenButton.setName("fullscreenButton");
        fullscreenButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        fullscreenButton.setBackground(new Color(84, 83, 168));
        fullscreenButton.setForeground(Color.WHITE);
        fullscreenButton.setFocusPainted(false);
        fullscreenButton.setBorder(new EmptyBorder(4, 10, 4, 10));
        fullscreenButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        fullscreenButton.addActionListener(e -> toggleFullScreen());
        headerBadges.add(fullscreenButton);
        soundButton = new JButton(GameSound.isMuted() ? "Sound: OFF" : "Sound: ON");
        soundButton.setName("soundButton");
        soundButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        soundButton.setBackground(GameSound.isMuted() ? new Color(110, 122, 150) : new Color(84, 83, 168));
        soundButton.setForeground(Color.WHITE);
        soundButton.setFocusPainted(false);
        soundButton.setBorder(new EmptyBorder(4, 10, 4, 10));
        soundButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        soundButton.addActionListener(e -> toggleSound());
        headerBadges.add(soundButton);
        header.add(headerBadges, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        registerKeyboardAction(
                e -> showQuickRules(),
                KeyStroke.getKeyStroke("F1"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        // Main two-column layout.
        JPanel arena = new JPanel(new BorderLayout(16, 0));
        arena.setOpaque(false);
        add(arena, BorderLayout.CENTER);
        GameCardPanel boardCard = new GameCardPanel(Color.WHITE, 24);
        boardCard.setLayout(new BorderLayout(0, 7));
        boardCard.setBorder(new EmptyBorder(12, 13, 13, 13));
        JPanel boardCaption = new JPanel(new BorderLayout());
        boardCaption.setOpaque(false);
        boardTitle = new JLabel(threeD ? "THE 3D BOARD" : "THE BOARD");
        boardTitle.setForeground(INK);
        boardTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        boardCaption.add(boardTitle, BorderLayout.WEST);
        JButton quickRulesButton = new JButton("Quick Rules", questionBadgeIcon());
        quickRulesButton.setName("quickRulesButton");
        quickRulesButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        quickRulesButton.setForeground(PRIMARY);
        quickRulesButton.setIconTextGap(6);
        quickRulesButton.setContentAreaFilled(false);
        quickRulesButton.setBorderPainted(false);
        quickRulesButton.setFocusPainted(false);
        quickRulesButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        quickRulesButton.setToolTipText("Quick Rules, Symbols & Boost Formula (F1)");
        quickRulesButton.getAccessibleContext().setAccessibleName("Quick Rules");
        quickRulesButton.addActionListener(e -> showQuickRules());
        boardCaption.add(quickRulesButton, BorderLayout.EAST);
        boardCard.add(boardCaption, BorderLayout.NORTH);
        board = new BoardPanel(turns);
        board.setOpaque(false);
        board.setCastlePieceClickListener(this::onCastlePieceClicked);
        board.setBoardPieceClickListener(this::onBoardPieceClicked);
        if (threeD) {
            // the flat board is not shown: it only keeps the piece positions, the 3D board draws them
            board.setSize(700, 700);
            board.setStepDelay(190);
            board3D = new Board3DPanel(board, theme);
            boardCard.add(board3D, BorderLayout.CENTER);
        } else {
            boardCard.add(board, BorderLayout.CENTER);
        }
        arena.add(boardCard, BorderLayout.CENTER);
        sidebar = new GameSidebarPanel(
                turns,
                this.difficulty,
                turnController.getBoostDieFaces(),
                this::onRoll,
                this::showEndScreen,
                this::backToMenu,
                this::undoLastMove
        );
        GameCardPanel side = new GameCardPanel(Color.WHITE, 24);
        side.setLayout(new BorderLayout());
        side.setPreferredSize(new Dimension(330, 0));
        side.add(sidebar, BorderLayout.CENTER);
        arena.add(side, BorderLayout.EAST);
        if (board3D != null) {
            // the green "Go!" button of the 3D view rolls the dice when no piece can be moved
            board3D.setRollAction(this::onRoll, sidebar::isRollEnabled);
        }
        turns.addObserver(this);
        setStatus(turns.getPlayerNames()[0] + "'s turn. Click Roll Dice to start."
                + (threeD ? " (3D board)" : ""));
        startTimer();
    }

    @Override
    protected void paintComponent(Graphics graphic) {
        super.paintComponent(graphic);
        Graphics2D g = (Graphics2D) graphic.create();
        quality(g);
        g.setPaint(new GradientPaint(0, 0, BACKGROUND,
            getWidth(), getHeight(), new Color(44, 39, 100)));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(new Color(108, 98, 231, 45));
        g.fillOval(-240, -260, 650, 650);
        g.setColor(new Color(62, 169, 245, 25));
        g.fillOval(600, 300, 700, 700);
        g.dispose();
    }

    private void onRoll() {
        if (!turnController.canRoll()) return;
        if ("Next Turn".equals(sidebar.getRollButtonText())) {
            passTurn();
            return;
        }
        // the chance to take back the last move ends when the next roll starts
        turns.forgetUndo();
        sidebar.refreshUndo();
        // SRS 3.2.1.3.3 - the game clock starts with the first roll.
        captureNote = "";
        turns.startGameClock();
        board.setActivePlayerColor(turns.getCurrentPlayerColor());

        sidebar.setBoostMode(
                turnController.isUltraBoostRollPending(),
                "Hard".equals(difficulty) ? 6 : 3);

        int stepDie = turnController.rollStepDie();
        int boostDie = turnController.rollBoostDie();
        sidebar.setFormula(" ");
        sidebar.setRollButton(false, "Rolling...");
        GameSound.playDiceRoll();
        sidebar.animateDice(stepDie, boostDie, () -> finishRoll(stepDie, boostDie));
    }

    private void finishRoll(int stepDie, int boostDie) {
        if (turnController.registerRollAndCheckThirdSix(stepDie)) {
            String player = turns.getCurrentPlayerName();
            passTurn();
            setStatus("Third 6 in a row for " + player
                + "! The roll is cancelled. "
                + turns.getCurrentPlayerName()
                + "'s turn. Click Roll Dice.");
            return;
        }
        RollAction action = turnController.finishRoll(stepDie, boostDie);
        if (action == RollAction.TAKE_OUT
                && pieces.canChooseBoardMoveInsteadOfTakeOut()
                && hasLegalMove()) {
        	int choice = GameDialogs.chooseMove(this);
            if (choice == 1
                    && pieces.chooseBoardMoveInsteadOfTakeOut()) {
                action = RollAction.MOVE;
            }
        }
        if (action == RollAction.TAKE_OUT && isTakeOutBlockedForAll()) {
            // SRS 3.2.5.3.2 - a Double Block on the start square keeps the pieces in the castle
            if (pieces.canChooseBoardMoveInsteadOfTakeOut() && hasLegalMove()
                    && pieces.chooseBoardMoveInsteadOfTakeOut()) {
                action = RollAction.MOVE;
            } else {
                captureNote += "A Double Block of another player stands on your start square. ";
                passWhenNoLegalMove();
                return;
            }
        }
        if (action == RollAction.TAKE_OUT) {
            setStatus(
                "Rolled a 6! Click a highlighted piece in your castle."
            );
            board.highlightCastlePieces(
                turnController.consumeFirstTurnPulse()
            );
            sidebar.setRollButton(false, "Select Your Piece");
        } else if (action == RollAction.MOVE) {
            if (!hasLegalMove()) {
                passWhenNoLegalMove();
                return;
            }
            if (turns.getPendingSteps() == 0) {
                setStatus(
                    "Boost result is 0. Select a home-path piece to move "
                    + stepDie + " squares."
                );
            } else {
                setStatus(
                    "Move " + turns.getPendingSteps()
                    + " squares on the shared path, or "
                    + stepDie
                    + " in the home path. Select a piece."
                );
            }
            board.highlightBoardPiece(
                turnController.consumeFirstTurnPulse()
            );
            sidebar.setRollButton(false, "Select Your Piece");
        } else if (turns.getPendingSteps() == 0) {
            if (turnController.hasExtraTurn()) {
                passWhenNoLegalMove();
                return;
            }
            String previousPlayer = turns.getCurrentPlayerName();
            passTurn();
            setStatus("Boost result is 0. " + previousPlayer
                    + " has no legal move. "
                    + turns.getCurrentPlayerName()
                    + "'s turn. Click Roll Dice.");
        } else {
            passWhenNoLegalMove();
        }
    }

    /** A legal move exists, counting that a Double Block can stop a piece (SRS 3.2.5.3.4). */
    private boolean hasLegalMove() {
        int[] arrowSteps = getCurrentArrowSteps();
        return pieces.hasAnyLegalMove(getCurrentRouteSizes(), arrowSteps,
                turns.getPiecesStuckBehindBlock(arrowSteps));
    }

    /** True when every piece in the castle is kept in by a Double Block on the start square. */
    private boolean isTakeOutBlockedForAll() {
        for (int slot = 0; slot < GameController.PIECES_PER_PLAYER; slot++) {
            if (pieces.canTakeOutActivePiece(slot) && !turns.isTakeOutBlocked(slot)) {
                return false;
            }
        }
        return true;
    }

    private int[] getCurrentRouteSizes() {
        int[] routeSizes = new int[GameController.PIECES_PER_PLAYER];
        for (int piece = 0; piece < GameController.PIECES_PER_PLAYER; piece++) {
            routeSizes[piece] = board.getActiveRouteSize(piece);
        }
        return routeSizes;
    }

    /** SRS 3.2.4.3.2 - for every piece, the step of its own arrow on its current path (-1 if none). */
    private int[] getCurrentArrowSteps() {
        int[] arrowSteps = new int[GameController.PIECES_PER_PLAYER];
        for (int piece = 0; piece < GameController.PIECES_PER_PLAYER; piece++) {
            arrowSteps[piece] = board.getOwnArrowStep(piece);
        }
        return arrowSteps;
    }

    private void passWhenNoLegalMove() {
        String previousPlayer = turns.getCurrentPlayerName();
        if (turnController.hasExtraTurn()) {
            turnController.grantExtraTurn();
            board.clearHighlight();
            sidebar.setRollButton(true, "Roll Again");
            setStatus(previousPlayer
                    + " has no legal move. Rolled a 6 - roll again.");
            return;
        }
        passTurn();
        if (turnController.canRoll()) {
            String reason =
                    turns.getPendingSteps() == 0
                    && !"Easy".equals(difficulty)
                    ? "Boost result is 0. " : "";
            setStatus(reason + previousPlayer
                    + " has no legal move. "
                    + turns.getCurrentPlayerName()
                    + "'s turn. Click Roll Dice.");
        }
    }

    private void onCastlePieceClicked(int slot) {
        if (!pieces.canTakeOutActivePiece(slot)) {
            return;
        }
        if (turns.isTakeOutBlocked(slot)) {
            setStatus("A Double Block of another player stands on your start square. "
                    + "You cannot take a piece out now.");
            return;
        }
        if (!turns.takeOutPiece(slot)) {
            throw new IllegalStateException(
                    "Castle state is out of sync");
        }
        GameSound.playStep();
        board.clearHighlight();
        setStatus(
                "Piece on start! You earned another turn. Click Roll Dice.");
        sidebar.setRollButton(true, "Roll Dice");
        turns.markLastMoveUndoable();
        sidebar.refreshUndo();
    }

    private void stopBoard3D() {
        if (board3D != null) {
            board3D.stop();
        }
    }

    /**
     * SRS 3.2.4.3.1 -
     */
    private void onBoardPieceClicked(int pieceIndex) {
        crossedArrow = false;
        int routeSize = board.getActiveRouteSize(pieceIndex);
        if (handleBlockedMove(pieceIndex, routeSize)) {
            return;
        }
        if (turns.finishPiece(pieceIndex, routeSize)) {
            GameSound.playGoal();
            board.clearHighlight();
            String player = turns.getCurrentPlayerName();
            int finished = board.getActiveFinishedPieceCount();
            setStatus(player + ": piece reached the goal ("
                    + finished + "/4).");
            if (pieces.isCurrentPlayerFinished()) {
                passTurn();
                if (turns.isGameOver()) {
                    setStatus(
                        "Game complete! Click End Game to see the results.");
                }
            } else {
                endTurnOrExtraTurn();
                turns.markLastMoveUndoable();
                sidebar.refreshUndo();
            }
            return;
        }
        if (turns.enterHomePath(pieceIndex, routeSize)) {
            GameSound.playStep();
            board.clearHighlight();
            setStatus("Piece entered the home path!");
            endTurnOrExtraTurn();
            turns.markLastMoveUndoable();
            sidebar.refreshUndo();
            return;
        }
        // SRS 3.2.4.3.2 - passing over or stopping on an arrow of the piece's colour
        int arrowStep = pieces.findArrowOnMove(
                pieceIndex, board.getOwnArrowStep(pieceIndex));
        if (arrowStep >= 0) {
            GameSound.playSteps(Math.max(1, arrowStep - pieces.getPieceStep(pieceIndex)), threeD ? 190 : 170);
            moveThroughArrow(pieceIndex, arrowStep, routeSize);
            return;
        }
        int targetStep = pieces.validatePieceMove(pieceIndex, routeSize);
        if (targetStep < 0) {
            setStatus("The selected piece cannot make this move.");
            return;
        }
        int startStep = pieces.getPieceStep(pieceIndex);
        if (!turns.movePiece(pieceIndex, targetStep, routeSize)) {
            setStatus("The selected move is not legal.");
            return;
        }
        GameSound.playSteps(Math.abs(targetStep - startStep), threeD ? 190 : 170);
        board.animatePiece(
                pieceIndex,
                startStep,
                targetStep,
                () -> finishPieceMovement(pieceIndex)
        );
    }

    /**
     * SRS 3.2.5.3.3 - 3.2.5.3.4 - handles the click when an opponent's Double Block is in the way
     * of the move: on the way, or on the first square of the next path after the piece's arrow.
     * The move is cut short (the piece stops on the square before the block, which is the arrow
     * itself in the second case), and it is allowed only when the player has no other piece that
     * can make the whole move.
     *
     * @return true when a block interferes and the click was handled here
     */
    private boolean handleBlockedMove(int pieceIndex, int routeSize) {
        if (!pieces.isPieceSelectionLegal(pieceIndex)) {
            return false;
        }
        int firstStep = pieces.getPieceStep(pieceIndex);
        int arrowStep = pieces.findArrowOnMove(
                pieceIndex, board.getOwnArrowStep(pieceIndex));
        int wantedStep = arrowStep >= 0
                ? arrowStep : firstStep + pieces.getMoveStepsForSelectedPiece();
        int player = turns.getCurrentPlayerIndex();
        int reach = turns.getStepsBeforeBlock(player, pieceIndex, firstStep, wantedStep);
        // the way is free; a piece that reaches its arrow goes on to the first square of the next path
        boolean atArrowEntry = reach == wantedStep;
        int ownerIndex = atArrowEntry
                ? (arrowStep >= 0 ? turns.getArrowEntryBlockOwner(player, pieceIndex) : -1)
                : turns.getBlockingPlayer(player, pieceIndex, firstStep, wantedStep);
        if (ownerIndex < 0) {
            return false;
        }
        String owner = turns.getPlayerNames()[ownerIndex];
        if (reach == firstStep) {
            setStatus("A Double Block of " + owner + (atArrowEntry
                    ? " stands on the first square of the next path. Choose another piece."
                    : " is right in front of this piece. Choose another piece."));
            return true;
        }
        if (turns.hasOtherPieceWithFreeMove(
                pieceIndex, getCurrentRouteSizes(), getCurrentArrowSteps())) {
            setStatus("A Double Block of " + owner
                    + " is in the way. Choose a piece that can make the whole move.");
            return true;
        }
        captureNote += "Double Block of " + owner + (atArrowEntry
                ? " on the next path - the piece stops on its arrow. "
                : " in the way - the piece stops before it. ");
        if (!turns.movePiece(pieceIndex, reach, routeSize)) {
            setStatus("The selected move is not legal.");
            return true;
        }
        GameSound.playSteps(Math.abs(reach - firstStep), threeD ? 190 : 170);
        board.animatePiece(pieceIndex, firstStep, reach,
                () -> finishPieceMovement(pieceIndex));
        return true;
    }

    /**
     * SRS 3.2.4.3.2 - moves the piece to its arrow, and from there to the next path
     * with the steps that are left.
     */
    private void moveThroughArrow(int pieceIndex, int arrowStep, int routeSize) {
        int startStep = pieces.getPieceStep(pieceIndex);
        int remaining = pieces.getMoveStepsForSelectedPiece()
                - (arrowStep - startStep);
        if (arrowStep == startStep) {
            // the piece waited on its arrow (a Double Block stood on the next path): it makes
            // no move on this path, so there is nothing to log, and it goes straight through
            if (!pieces.movePiece(pieceIndex, arrowStep, routeSize)) {
                setStatus("The selected move is not legal.");
                return;
            }
            crossArrow(pieceIndex, remaining, false);
            return;
        }
        if (!turns.movePiece(pieceIndex, arrowStep, routeSize)) {
            setStatus("The selected move is not legal.");
            return;
        }
        board.animatePiece(pieceIndex, startStep, arrowStep,
                () -> crossArrow(pieceIndex, remaining, false));
    }

    /**
     * SRS 3.2.4.3.2 - the piece is on its own arrow: move it to the next path.
     *
     * @param afterQuestion true when the move comes from a question answer: then the square where
     *                      the move ends does not start another question or surprise (SRS 3.2.3.3.7)
     */
    private void crossArrow(int pieceIndex, int remaining, boolean afterQuestion) {
        crossedArrow = true;
        Color arrowColor = board.getArrowColorAtStep(
                pieceIndex, pieces.getPieceStep(pieceIndex));
        Color pieceColor = BoardPanel.colorOf(turns.getCurrentPlayerColor());
        if (!pieces.enterNextPathFromArrow(pieceIndex, arrowColor, pieceColor)) {
            throw new IllegalStateException("Arrow move is out of sync");
        }
        boolean middle = pieces.isPieceInMiddlePath(pieceIndex);
        String pathName = middle ? "the middle path (64)" : "the inner path (52)";
        if (remaining <= 0) {
            captureThen(pieceIndex, () -> {
                setStatus("Matching arrow! Piece entered " + pathName + ".");
                endTurnOrExtraTurn();
            });
            return;
        }
        int routeSize = board.getActiveRouteSize(pieceIndex);
        int nextArrow = pieces.findArrowOnRemainingSteps(
                pieceIndex, remaining, board.getOwnArrowStep(pieceIndex));
        int wanted = nextArrow >= 0 ? nextArrow : remaining;
        // SRS 3.2.5.3.4 - an opponent's Double Block on the new path stops the piece before it
        int target = stopBeforeBlock(pieceIndex, 0, wanted);
        // ... and one on the first square after the next arrow keeps the piece on that arrow
        boolean toNextArrow = nextArrow >= 0 && target == wanted
                && !isArrowEntryBlocked(pieceIndex);
        if (!pieces.continueMoveAfterArrow(pieceIndex, target, routeSize)) {
            throw new IllegalStateException("Arrow move is not legal");
        }
        setStatus("Matching arrow! Piece moved to " + pathName + ".");
        if (toNextArrow) {
            GameSound.playSteps(Math.max(1, nextArrow), threeD ? 190 : 170);
            board.animatePiece(pieceIndex, 0, nextArrow,
                    () -> crossArrow(pieceIndex, remaining - nextArrow, afterQuestion));
        } else {
            GameSound.playSteps(Math.max(1, target), threeD ? 190 : 170);
            board.animatePiece(pieceIndex, 0, target, afterQuestion
                    ? () -> captureThen(pieceIndex, this::endTurnOrExtraTurn)
                    : () -> finishPieceMovement(pieceIndex));
        }
    }

    /**
     * SRS 3.2.3.3.7 - a forward move from a question can also reach the piece's arrow: then the piece
     * goes through it with the steps that are left (none when it stopped on the arrow). The square
     * where the move ends does not start another question or surprise.
     */
    private void finishEventMovement(int pieceIndex, int stepsAfterArrow) {
        int ownArrow = board.getOwnArrowStep(pieceIndex);
        if (ownArrow >= 0 && ownArrow == pieces.getPieceStep(pieceIndex)
                && pieces.canUseArrows(pieceIndex) && !isArrowEntryBlocked(pieceIndex)) {
            crossArrow(pieceIndex, stepsAfterArrow, true);
            return;
        }
        captureThen(pieceIndex, this::endTurnOrExtraTurn);
    }

    private void finishPieceMovement(int pieceIndex) {
        // SRS 3.2.3.3.1 - capture is checked before a question or surprise square is activated;
        // the capture is shown as a kick, and the square is activated after it
        captureThen(pieceIndex, () -> activateSquare(pieceIndex));
    }

    private void activateSquare(int pieceIndex) {
        String event = board.getSquareEventAtStep(
                pieceIndex, pieces.getPieceStep(pieceIndex));
        if ("QUESTION".equals(event)) {
            askQuestion(pieceIndex);
            return;
        }
        if ("SURPRISE".equals(event)) {
            showSurprise(pieceIndex);
            return;
        }
        Point pos = turns.getPieceBoardPosition(turns.getCurrentPlayerIndex(), pieceIndex);
        SquareType squareType = pos != null ? turns.getSpecialSquareType(pos) : null;
        if (squareType == SquareType.STAR || squareType == SquareType.START) {
            GameSound.playShield();
        }
        setStatus("Moved "
                + pieces.getMoveStepsForSelectedPiece()
                + " squares.");
        endTurnOrExtraTurn();
        // a move through an arrow cannot be taken back: the part on the new path is not a command, so
        // the last command of the game would be the move to the arrow, or one of an earlier turn
        if (!moveHadCapture && !crossedArrow) {
            turns.markLastMoveUndoable();
            sidebar.refreshUndo();
        }
    }


	private void askQuestion(int pieceIndex) {
	
	    // קבלת רמת השאלה מהמשבצת שעליה הכלי נחת
	    String questionDifficulty =
	            board.getQuestionDifficultyAtStep(
	                    pieceIndex,
	                    pieces.getPieceStep(pieceIndex));
	
	    // מניעת הפעלת שאלה ללא רמת קושי מוגדרת
	    if (questionDifficulty == null) {
	        throw new IllegalStateException(
	                "Question square has no difficulty");
	    }
	
	    // בחירת שאלה אקראית מהמאגר ברמה המתאימה
	    turns.selectQuestion(questionDifficulty);
	
	 // פתיחת חלון השאלה הקיים
	    GameSound.playQuestion();
	    Window owner = SwingUtilities.getWindowAncestor(this);
	    QuestionDialog dialog = new QuestionDialog(owner, turns);
	    dialog.setVisible(true);
	    moveAfterAnswer(pieceIndex, dialog.isCorrect());
	}

    /**
     * SRS 3.2.6.3.2 - moves the piece after the question: forward when the answer is correct,
     * back when it is wrong, by 1, 2 or 3 squares according to the question's level.
     */
    private void moveAfterAnswer(int pieceIndex, boolean correct) {
        // מיקום הכלי לפני התנועה בעקבות השאלה
        int startStep = pieces.getPieceStep(pieceIndex);

        // מספר הצעדים נקבע לפי רמת השאלה שנבחרה
        int questionSteps = turns.getCurrentQuestionMoveSteps();

        // חישוב מיקום היעד לפי נכונות התשובה
        int targetStep = pieces.getAnswerMoveTarget(
                correct,
                questionSteps,
                board.getActiveRouteSize(pieceIndex));

        // SRS 3.2.4.3.2 - like a normal move, a correct answer that passes over the piece's own
        // arrow (or stops on it) takes the piece to the next path with the steps that are left.
        // A wrong answer moves back and never uses an arrow
        int arrowStep = correct
                ? pieces.findArrowOnRemainingSteps(
                        pieceIndex, questionSteps, board.getOwnArrowStep(pieceIndex))
                : -1;
        boolean reachesArrow = arrowStep > startStep;

        // SRS 3.2.5.3.4 - forward or backward, an opponent's Double Block stops the piece
        // on the square before it
        targetStep = stopBeforeBlock(
                pieceIndex, startStep, reachesArrow ? arrowStep : targetStep);
        int stepsAfterArrow = reachesArrow && targetStep == arrowStep
                ? questionSteps - (arrowStep - startStep) : 0;

     // עדכון ההודעה בהתאם לתוצאת התנועה
        if (targetStep == startStep) {
            setStatus("Question answered. Piece stays in place at route boundary.");
        } else if (!correct) {
            setStatus("Wrong answer. Move " + (startStep - targetStep)
                    + " square(s) back.");
        } else {
            setStatus("Correct! Move " + questionSteps + " square(s) forward.");
        }

        if (!pieces.applyEventMovement(
                pieceIndex,
                targetStep,
                board.getActiveRouteSize(pieceIndex))) {
            throw new IllegalStateException(
                    "Question movement is not legal");
        }
        if (targetStep != startStep) {
            GameSound.playSteps(Math.abs(targetStep - startStep), threeD ? 190 : 170);
        }
        board.animatePiece(
                pieceIndex,
                startStep,
                targetStep,
                () -> finishEventMovement(pieceIndex, stepsAfterArrow)
        );
    }

    private void showSurprise(int pieceIndex) {
	    GameSound.playSurprise();
	    new SurpriseFlow(
	            turns,
	            turnController,
	            board,
	            pieceIndex,
	            SwingUtilities.getWindowAncestor(this),
	            this::endTurnOrExtraTurn,
	            this::passTurn,
	            this::setStatus,
	            message -> captureNote = message
	    ).run();
	}

    /**
     * Command pattern: takes back the last (plain) move. The controller restores the pieces, the
     * turn and the roll, and the player chooses a piece again with the same roll.
     */
    private void undoLastMove() {
        if (!turns.undoLastMove()) {
            return;
        }
        captureNote = "";
        board.setActivePlayerColor(turns.getCurrentPlayerColor());
        board.clearHighlight();
        if (turns.getStage() == Stage.TAKE_OUT) {
            board.highlightCastlePieces(false);
        } else {
            board.highlightBoardPiece(false);
        }
        sidebar.setRollButton(false, "Select Your Piece");
        sidebar.refreshUndo();
        setStatus("The last move was taken back. " + turns.getCurrentPlayerName()
                + ", select a piece again.");
    }

    private void endTurnOrExtraTurn() {
        if (turnController.hasExtraTurn()) {
            turnController.grantExtraTurn();
            board.clearHighlight();
            sidebar.setRollButton(true, "Roll Again");

            setStatus(turnController.isUltraBoostRollPending()
                    ? "Surprise! Roll again with UltraBoost."
                    : turns.getCurrentPlayerName()
                            + " rolled a 6 - roll again!");
        } else {
            passTurn();
        }
    }

    private void passTurn() {
        turnController.passTurn();
        sidebar.setFormula(" ");
        if (turns.isGameOver()) {
            handleGameOver();
        }
        board.clearHighlight();
        setStatus(turnController.canRoll()
                ? turns.getCurrentPlayerName()
                    + "'s turn. Click Roll Dice."
                : "Game finished: no active turns remain.");
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (GameController.CAPTURE_EVENT.equals(evt.getPropertyName())) {
            return;
        }
        if (turns.isGameOver()) {
            if (SwingUtilities.isEventDispatchThread()) {
                handleGameOver();
            } else {
                SwingUtilities.invokeLater(this::handleGameOver);
            }
        }
    }

    private void cleanupObservers() {
        turns.removeObserver(this);
        board.removeObservers();
        sidebar.removeObserver();
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    /**
     * SRS 3.2.8.3.2 - 3.2.8.3.4 - the game is over: the controller saves it to the history file.
     * If saving fails, the error is shown and the player can try again as many times as needed
     * (the results stay in memory meanwhile), or go on to the end screen without saving.
     */
    private void handleGameOver() {
        if (gameOverHandled) {
            return;
        }
        gameOverHandled = true;
        turns.stopGameClock();
        GameSound.playWin();
        String error = turns.saveFinishedGame(history);
        while (error != null && GameDialogs.askRetrySave(this, error)) {
            error = turns.saveFinishedGame(history);
        }
        if (error != null) {
            historyNote = error;
        } else if (turns.isSavedToHistory()) {
            historyNote = "This game was saved to the game history.";
        }
    }

    private void showEndScreen() {
        gameTimer.stop();
        stopBoard3D();
        cleanupObservers();
        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(this);
        if (frame != null) {
            if (threeD) {
                switchContentPane(frame, new PodiumPanel(
                        turns.getRankingNames(), turns.getRankingColors(),
                        difficulty, turns.getElapsedTime(), historyNote, theme), 1150, 800);
            } else {
                switchContentPane(frame, new EndGameScreen(
                        turns.getRankingNames(), turns.getRankingColors(),
                        difficulty, turns.getElapsedTime(), historyNote), 700, 600);
            }
        }
    }

    private void backToMenu() {
        if (!GameDialogs.confirmLeave(this)) {
            return;
        }
        gameTimer.stop();
        stopBoard3D();
        cleanupObservers();
        Window w = SwingUtilities.getWindowAncestor(this);
        MainMenuScreen menu = new MainMenuScreen();
        applyWindowState(w, menu);
        menu.setVisible(true);
        if (w != null) {
            w.dispose();
        }
    }
    
    
    // ------------------------------------------------------------------
    // UI helpers
    // ------------------------------------------------------------------

    private void setStatus(String text) {
        sidebar.setStatus(captureNote + text);
    }

    /** SRS 3.2.5.3.1 - applies a capture made by the piece that just stopped. */
    private void captureThen(int pieceIndex, Runnable next) {
        String message = board.resolveCapture(turns.getCurrentPlayerIndex(), pieceIndex, next);
        moveHadCapture = message != null;
        if (message == null) {
            next.run();                  // nothing was captured, the game just goes on
            return;
        }
        GameSound.playCapture();
        captureNote += message;          // `next` runs when the kick animation is over
        setStatus("");
    }

    /**
     * SRS 3.2.4.3.2, 3.2.5.3.3 - true (and the player is told) when an opponent's Double Block stands on
     * the first square after the piece's arrow: the piece cannot enter that path, it stays on its arrow.
     */
    private boolean isArrowEntryBlocked(int pieceIndex) {
        int owner = turns.getArrowEntryBlockOwner(turns.getCurrentPlayerIndex(), pieceIndex);
        if (owner >= 0) {
            captureNote += "Double Block of " + turns.getPlayerNames()[owner]
                    + " on the next path - the piece stops on its arrow. ";
        }
        return owner >= 0;
    }

    /**
     * SRS 3.2.5.3.3 - 3.2.5.3.4 - the step a piece really reaches: an opponent's Double Block
     * can neither be passed nor stood on, so the piece stops on the square before it.
     */
    private int stopBeforeBlock(int pieceIndex, int startStep, int targetStep) {
        int player = turns.getCurrentPlayerIndex();
        int reach = turns.getStepsBeforeBlock(player, pieceIndex, startStep, targetStep);
        if (reach != targetStep) {
            int owner = turns.getBlockingPlayer(player, pieceIndex, startStep, targetStep);
            captureNote += "Double Block of " + turns.getPlayerNames()[owner]
                    + " in the way - the piece stops before it. ";
        }
        return reach;
    }

    /**
     * SRS 3.2.2.3.4 - opens the unified Quick Rules & Board Legend dialog
     * (symbols, special squares, and Boost/UltraBoost formula).
     */
    void showQuickRules() {
        createQuickRulesDialog().setVisible(true);
    }
    
    private java.awt.event.WindowStateListener windowStateListener;

    @Override
    public void addNotify() {
        super.addNotify();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof JFrame) {
            JFrame frame = (JFrame) window;
            frame.setResizable(true);
            boolean isMaximized = (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
            fullscreenButton.setText(isMaximized ? "Exit Full Screen" : "Full Screen");
            if (windowStateListener == null) {
                windowStateListener = e -> {
                    boolean nowMax = (e.getNewState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
                    boolean wasMax = (e.getOldState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
                    boolean minimized = (e.getNewState() & JFrame.ICONIFIED) == JFrame.ICONIFIED;
                    fullscreenButton.setText(nowMax ? "Exit Full Screen" : "Full Screen");
                    if (wasMax && !nowMax && !minimized) {
                        SwingUtilities.invokeLater(() -> {
                            frame.setSize(1150, 800);
                            frame.setLocationRelativeTo(null);
                        });
                    }
                };
                frame.addWindowStateListener(windowStateListener);
            }
        }
    }

    @Override
    public void removeNotify() {
        if (gameTimer != null) {
            gameTimer.stop();
        }
        stopBoard3D();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof JFrame && windowStateListener != null) {
            ((JFrame) window).removeWindowStateListener(windowStateListener);
            windowStateListener = null;
        }
        super.removeNotify();
    }

    static void applyWindowState(Window previous, JFrame next) {
        if (next == null) {
            return;
        }
        next.setResizable(true);
        boolean wasMaximized = previous instanceof JFrame
                && (((JFrame) previous).getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
        if (wasMaximized) {
            next.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
    }

    static void switchContentPane(JFrame frame, Container content, int defaultW, int defaultH) {
        if (frame == null) {
            return;
        }
        boolean wasMaximized = (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
        frame.setResizable(true);
        frame.setContentPane(content);
        if (wasMaximized) {
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        } else {
            frame.setSize(defaultW, defaultH);
            frame.setLocationRelativeTo(null);
        }
        frame.revalidate();
        frame.repaint();
    }

    private void toggleFullScreen() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof JFrame)) {
            return;
        }
        JFrame frame = (JFrame) window;
        frame.setResizable(true);
        boolean isMaximized = (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
        if (isMaximized) {
            frame.setExtendedState(JFrame.NORMAL);
            fullscreenButton.setText("Full Screen");
            SwingUtilities.invokeLater(() -> {
                frame.setSize(1150, 800);
                frame.setLocationRelativeTo(null);
            });
        } else {
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            fullscreenButton.setText("Exit Full Screen");
        }
    }

    private void toggleSound() {
        boolean muted = !GameSound.isMuted();
        GameSound.setMuted(muted);
        soundButton.setText(muted ? "Sound: OFF" : "Sound: ON");
        soundButton.setBackground(muted ? new Color(110, 122, 150) : new Color(84, 83, 168));
    }

    QuickRulesDialog createQuickRulesDialog() {
        return new QuickRulesDialog(SwingUtilities.getWindowAncestor(this), this.difficulty);
    }

    /** Draws a square like the board does (null type = a home-path cell). */
    static Image legendSwatch(SquareType type, Color color) {
        int cell = 36;
        int pad = 3;
        int tile = cell - pad * 2;
        int arc = 10;
        java.awt.image.BufferedImage image =
                new java.awt.image.BufferedImage(cell, cell, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        quality(g);
        Color base = Color.WHITE;
        if (type == SquareType.STAR) {
            base = new Color(255, 241, 196);
        } else if (type == SquareType.SURPRISE) {
            base = new Color(234, 223, 255);
        } else if (color != null) {
            base = lighten(color);
            if (type == SquareType.START || type == SquareType.ARROW
                    || type == SquareType.QUESTION) {
                base = lighten(base);
            }
        }
        g.setColor(base);
        g.fillRect(0, 0, cell, cell);
        g.setColor(new Color(201, 209, 228));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRect(0, 0, cell - 1, cell - 1);
        if (type == SquareType.STAR) {
            g.setColor(new Color(255, 255, 255, 170));
            g.fillOval(pad, pad, tile, tile);
            java.awt.geom.Path2D star = new java.awt.geom.Path2D.Double();
            for (int i = 0; i < 10; i++) {
                double radius = (i % 2 == 0 ? 1.0 : 0.46) * cell * 0.39;
                double angle = -Math.PI / 2 + i * Math.PI / 5;
                double px = cell / 2.0 + Math.cos(angle) * radius;
                double py = cell / 2.0 + Math.sin(angle) * radius;
                if (i == 0) {
                    star.moveTo(px, py);
                } else {
                    star.lineTo(px, py);
                }
            }
            star.closePath();
            g.setColor(new Color(251, 181, 37));
            g.fill(star);
            g.setColor(new Color(158, 107, 19));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(star);
        } else if (type == SquareType.ARROW) {
            g.setColor(new Color(255, 255, 255, 150));
            g.fillRoundRect(pad, pad, tile, tile, arc, arc);
            double length = cell * 0.37;
            java.awt.geom.Path2D arrow = new java.awt.geom.Path2D.Double();
            arrow.moveTo(-length, -length * 0.27);
            arrow.lineTo(0, -length * 0.27);
            arrow.lineTo(0, -length * 0.69);
            arrow.lineTo(length, 0);
            arrow.lineTo(0, length * 0.69);
            arrow.lineTo(0, length * 0.27);
            arrow.lineTo(-length, length * 0.27);
            arrow.closePath();
            g.translate(cell / 2.0, cell / 2.0);
            g.setColor(color.darker());
            g.fill(arrow);
        } else if (type != null) {
            Color fill = color;
            String mark = "#";
            if (type == SquareType.QUESTION) {
                mark = "?";
                fill = BoardPanel.Q_EASY.equals(color) ? new Color(48, 167, 111)
                        : BoardPanel.Q_MEDIUM.equals(color) ? new Color(220, 157, 32)
                        : new Color(221, 69, 90);
            } else if (type == SquareType.SURPRISE) {
                mark = "!";
                fill = new Color(134, 76, 211);
            }
            g.setColor(fill);
            g.fillRoundRect(pad, pad, tile, tile, arc, arc);
            g.setFont(new Font("Segoe UI", Font.BOLD, 22));
            FontMetrics metrics = g.getFontMetrics();
            g.setColor(Color.WHITE);
            g.drawString(mark, (cell - metrics.stringWidth(mark)) / 2,
                    (cell + metrics.getAscent() - metrics.getDescent()) / 2);
        }
        g.dispose();
        return image;
    }

    private static Color lighten(Color color) {
        return new Color((color.getRed() + 255) / 2,
                (color.getGreen() + 255) / 2, (color.getBlue() + 255) / 2);
    }

    static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 11));
        label.setForeground(MUTED);
        return label;
    }

    static JComponent leftAligned(JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        return component;
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    // Rounded cards are painted locally; no external Swing library required.

    private static Icon questionBadgeIcon() {
        return new Icon() {
            @Override public int getIconWidth() { return 18; }
            @Override public int getIconHeight() { return 18; }
            @Override
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                quality(g);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                g.setColor(PRIMARY);
                g.fill(new java.awt.geom.Ellipse2D.Double(x + 0.5, y + 0.5, 17.0, 17.0));
                g.setColor(Color.WHITE);
                g.setFont(new Font("Segoe UI", Font.BOLD, 12));
                FontMetrics fm = g.getFontMetrics();
                double tx = x + (18.0 - fm.stringWidth("?")) / 2.0;
                double ty = y + (18.0 + fm.getAscent() - fm.getDescent()) / 2.0 - 0.5;
                g.drawString("?", (float) tx, (float) ty);
                g.dispose();
            }
        };
    }

    static class ActionButton extends JButton {
        private Color color;
        private boolean hovered;
        ActionButton(String text, Color color) {
            super(text);
            this.color = color;
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }
        void setButtonColor(Color newColor) {
            if (newColor != null) {
                this.color = newColor;
                repaint();
            }
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            quality(g);
            Color bg = !isEnabled() ? new Color(185, 195, 212)
                : hovered ? color.brighter() : color;
            g.setColor(bg);
            g.fillRoundRect(0, 0, getWidth(), getHeight() - 1, 14, 14);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
    private void startTimer() {
        // SRS 3.2.1.3.3 - the game clock is kept by the model; the view only shows it.
        // It shows 00:00:00 until the first roll and then counts the game time.
        gameTimer = new Timer(1000, e -> {
            timerLabel.setText(turns.getElapsedTime());
        });
        gameTimer.start();
    }

    static class GameCardPanel extends JPanel {
            private final Color fill;
            private final int radius;
            GameCardPanel(Color fill, int radius) {
                this.fill = fill;
                this.radius = radius;
                setOpaque(false);
            }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                GameScreen.quality(g2);
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
                g2.dispose();
                super.paintComponent(g);
            }
    }
}
