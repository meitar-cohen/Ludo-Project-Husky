package View;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import Controller.GameController;
import Enums.Stage;

/** Sidebar containing the active players, dice, status, and game controls. */
class GameSidebarPanel extends JPanel implements PropertyChangeListener {

    private static final Color LIGHT = new Color(244, 247, 254);

    private final GameController turns;
    private final String[] playerNames;
    private final String[] playerColors;
    private final JLabel turnLabel;
    private final JLabel formulaLabel;
    private final JTextArea statusArea;
    private final JButton rollButton;
    private final JButton endGameButton;
    private final JButton undoButton;
    private final JPanel playersPanel;
    private final DicePanel dice;
    private int lastCurrentPlayer = -1;
    private Stage lastStage;
    private boolean pulseBright = true;
    private final Timer turnPulseTimer;

    GameSidebarPanel(
            GameController turns,
            String difficulty,
            int boostDieFaces,
            Runnable onRoll,
            Runnable onEndGame,
            Runnable onLeaveGame,
            Runnable onUndo) {
        this.turns = turns;
        this.playerNames = turns.getPlayerNames();
        this.playerColors = turns.getPlayerColors();
        setOpaque(false);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(330, 0));
        setBorder(new EmptyBorder(18, 18, 12, 18));

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        JLabel eyebrow = GameScreen.sectionLabel("YOUR GAME");
        eyebrow.setForeground(GameScreen.PRIMARY);
        stack.add(GameScreen.leftAligned(eyebrow));
        stack.add(Box.createVerticalStrut(4));

        turnLabel = new JLabel(" ");
        turnLabel.setForeground(GameScreen.INK);
        turnLabel.setFont(new Font("Segoe UI", Font.BOLD, 19));
        stack.add(GameScreen.leftAligned(turnLabel));
        stack.add(Box.createVerticalStrut(12));
        stack.add(GameScreen.leftAligned(GameScreen.sectionLabel("PLAYERS")));
        stack.add(Box.createVerticalStrut(6));

        playersPanel = new JPanel();
        playersPanel.setOpaque(false);
        playersPanel.setLayout(new BoxLayout(playersPanel, BoxLayout.Y_AXIS));
        stack.add(GameScreen.leftAligned(playersPanel));
        stack.add(Box.createVerticalStrut(6));
        stack.add(GameScreen.leftAligned(GameScreen.sectionLabel("DICE")));
        stack.add(Box.createVerticalStrut(4));

        dice = new DicePanel(
                !"Easy".equals(difficulty),
                "Hard".equals(difficulty) ? "ULTRA BOOST" : "BOOST",
                boostDieFaces
        );
        stack.add(GameScreen.leftAligned(dice));

        formulaLabel = new JLabel(" ");
        formulaLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        formulaLabel.setForeground(GameScreen.PRIMARY);
        stack.add(GameScreen.leftAligned(formulaLabel));
        stack.add(Box.createVerticalStrut(6));
        stack.add(GameScreen.leftAligned(GameScreen.sectionLabel("GAME UPDATES")));
        stack.add(Box.createVerticalStrut(7));

        GameScreen.GameCardPanel updateCard =
                new GameScreen.GameCardPanel(new Color(236, 242, 255), 16);
        updateCard.setLayout(new BorderLayout());
        updateCard.setBorder(new EmptyBorder(10, 12, 9, 12));
        updateCard.setPreferredSize(new Dimension(285, 78));
        updateCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        statusArea = new JTextArea(4, 22);
        statusArea.setEditable(false);
        statusArea.setFocusable(false);
        statusArea.setLineWrap(true);
        statusArea.setWrapStyleWord(true);
        statusArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        statusArea.setForeground(new Color(45, 59, 99));
        statusArea.setOpaque(false);
        statusArea.setBorder(null);
        updateCard.add(statusArea, BorderLayout.CENTER);
        stack.add(GameScreen.leftAligned(updateCard));
        stack.add(Box.createVerticalStrut(10));

        rollButton = createButton("Roll Dice", GameScreen.PRIMARY);
        rollButton.addActionListener(e -> onRoll.run());
        stack.add(GameScreen.leftAligned(rollButton));
        stack.add(Box.createVerticalStrut(7));

        // Command pattern in the game: the last plain move can be taken back, and the log of the
        // actions (every action went through the invoker) can be read
        JPanel undoRow = new JPanel(new GridLayout(1, 2, 9, 0));
        undoRow.setOpaque(false);
        undoRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        undoRow.setPreferredSize(new Dimension(285, 36));
        undoButton = createButton("Undo move", new Color(240, 140, 60));
        undoButton.setToolTipText("Take back the last move, before the next roll");
        undoButton.setEnabled(false);
        undoButton.addActionListener(e -> onUndo.run());
        JButton logButton = createButton("Game log", new Color(84, 83, 168));
        logButton.setToolTipText("The list of the actions of this game");
        logButton.addActionListener(e -> showActionLog());
        undoRow.add(undoButton);
        undoRow.add(logButton);
        stack.add(GameScreen.leftAligned(undoRow));
        stack.add(Box.createVerticalStrut(7));

        endGameButton = createButton("End Game", new Color(35, 172, 130));
        endGameButton.setEnabled(false);
        endGameButton.addActionListener(e -> onEndGame.run());
        stack.add(GameScreen.leftAligned(endGameButton));
        stack.add(Box.createVerticalStrut(7));

        JButton menuButton = createButton("Leave game", new Color(103, 117, 143));
        menuButton.addActionListener(e -> onLeaveGame.run());
        stack.add(GameScreen.leftAligned(menuButton));
        add(stack, BorderLayout.CENTER);
        turnPulseTimer = new Timer(550, e -> {
            pulseBright = !pulseBright;
            if (lastCurrentPlayer >= 0) {
                refreshPlayers(lastCurrentPlayer);
            }
        });
        turns.addObserver(this);
        syncFromModel();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (GameController.CAPTURE_EVENT.equals(evt.getPropertyName())) {
            return;
        }
        if (SwingUtilities.isEventDispatchThread()) {
            syncFromModel();
        } else {
            SwingUtilities.invokeLater(this::syncFromModel);
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        turnPulseTimer.start();
    }

    @Override
    public void removeNotify() {
        turnPulseTimer.stop();
        super.removeNotify();
    }

    void removeObserver() {
        turnPulseTimer.stop();
        turns.removeObserver(this);
    }

    void syncFromModel() {
        int current = turns.getCurrentPlayerIndex();
        boolean playerChanged = current != lastCurrentPlayer;
        if (playerChanged) {
            lastCurrentPlayer = current;
            refreshPlayers(current);
        }
        Stage stage = turns.getStage();
        boolean stageChanged = stage != lastStage;
        setEndGameEnabled(stage == Stage.DONE);
        if (stage == Stage.DONE) {
            setRollButton(false, "Roll Dice");
        } else if (stage == Stage.TAKE_OUT || stage == Stage.MOVE) {
            setRollButton(false, "Select Your Piece");
        } else if (stage == Stage.ROLL && (playerChanged || (lastStage != null && stageChanged))) {
            setRollButton(true, "Roll Dice");
        }
        lastStage = stage;
        refreshUndo();
    }

    /** The "Undo move" button is on only while the last move can be taken back. */
    void refreshUndo() {
        undoButton.setEnabled(turns.canUndoLastMove());
    }

    private void showActionLog() {
        java.util.List<String> log = turns.getTimedActionLog();
        JTextArea area = new JTextArea(log.isEmpty() ? "No actions yet." : String.join(System.lineSeparator(), log));
        area.setEditable(false);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        area.setCaretPosition(area.getDocument().getLength());
        JScrollPane pane = new JScrollPane(area);
        pane.setPreferredSize(new Dimension(460, 260));
        // the window of the game is the parent, so the dialog opens in the middle of the game
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this), pane, "Game log",
                JOptionPane.PLAIN_MESSAGE);
    }

    void setBoostMode(boolean ultra, int ordinaryFaces) {
        dice.setBoostMode(ultra, ordinaryFaces);
    }

    void animateDice(int stepDie, int boostDie, Runnable onDone) {
        dice.animate(stepDie, boostDie, onDone);
    }

    boolean isRollEnabled() {
        return rollButton.isEnabled();
    }

    String getRollButtonText() {
        return rollButton.getText();
    }

    void setFormula(String text) {
        formulaLabel.setText(text);
    }

    void setRollButton(boolean enabled, String text) {
        rollButton.setEnabled(enabled);
        rollButton.setText(text);
        Color targetColor = (enabled && lastCurrentPlayer >= 0 && lastCurrentPlayer < playerColors.length)
                ? BoardPanel.colorOf(playerColors[lastCurrentPlayer])
                : GameScreen.PRIMARY;
        if (rollButton instanceof GameScreen.ActionButton actionBtn) {
            actionBtn.setButtonColor(targetColor);
        } else {
            rollButton.setBackground(targetColor);
        }
        rollButton.setForeground(Color.WHITE);
    }
    void setEndGameEnabled(boolean enabled) {
        endGameButton.setEnabled(enabled);
    }

    void refreshPlayers(int currentPlayer) {
        playersPanel.removeAll();
        Color currentColor = BoardPanel.colorOf(playerColors[currentPlayer]);
        dice.setActivePlayerColor(currentColor);
        turnLabel.setText(playerNames[currentPlayer] + "'s turn");
        turnLabel.setForeground(currentColor.darker());
        for (int i = 0; i < playerNames.length; i++) {
            boolean current = i == currentPlayer;
            Color pieceColor = BoardPanel.colorOf(playerColors[i]);
            Color chipBg = current
                    ? tint(pieceColor, pulseBright ? 0.84f : 0.91f)
                    : LIGHT;
            JPanel chip = new GameScreen.GameCardPanel(chipBg, 15) {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (current) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(pieceColor);
                        g2.setStroke(new BasicStroke(pulseBright ? 2.2f : 1.3f));
                        g2.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 15, 15);
                        g2.dispose();
                    }
                }
            };
            chip.setLayout(new BorderLayout(9, 0));
            chip.setBorder(new EmptyBorder(3, 10, 3, 10));
            chip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 29));
            chip.setPreferredSize(new Dimension(285, 29));
            JLabel dot = new JLabel("\u2022");
            dot.setFont(new Font("Dialog", Font.BOLD, 19));
            dot.setForeground(pieceColor);
            chip.add(dot, BorderLayout.WEST);
            JLabel name = new JLabel(playerNames[i]);
            name.setFont(new Font(
                    "Segoe UI", current ? Font.BOLD : Font.PLAIN, 13));
            name.setForeground(current ? pieceColor.darker() : GameScreen.INK);
            chip.add(name, BorderLayout.CENTER);
            if (current) {
                JLabel playing = new JLabel("PLAYING");
                playing.setForeground(pieceColor.darker());
                playing.setFont(new Font("Segoe UI", Font.BOLD, 10));
                chip.add(playing, BorderLayout.EAST);
            }
            playersPanel.add(chip);
            if (i < playerNames.length - 1) {
                playersPanel.add(Box.createVerticalStrut(3));
            }
        }
        playersPanel.revalidate();
        playersPanel.repaint();
    }

    private static Color tint(Color base, float factor) {
        int r = Math.min(255, Math.round(base.getRed() * (1f - factor) + 255f * factor));
        int g = Math.min(255, Math.round(base.getGreen() * (1f - factor) + 255f * factor));
        int b = Math.min(255, Math.round(base.getBlue() * (1f - factor) + 255f * factor));
        return new Color(r, g, b);
    }

    void setStatus(String text) {
        statusArea.setText(text);
        statusArea.setToolTipText(text);
        statusArea.setCaretPosition(0);
    }

    private JButton createButton(String text, Color color) {
        JButton button = new GameScreen.ActionButton(text, color);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        button.setPreferredSize(new Dimension(285, 36));
        return button;
    }
}
