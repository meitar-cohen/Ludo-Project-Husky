package View;

import Controller.GameController;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.Window;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Collects player names and colors before the game starts. The board of the igloo is seen behind the page.
 */
public class PlayerSetupPanel extends LudoBoardPanel {

    private final int numPlayers;
    private final String difficulty;
    private final JTextField[] nameFields;
    private final String[] selectedColors;
    private final JLabel errorLabel;

    private static final Color ERROR = new Color(255, 196, 190);
    private static final Color[] PLAYER_COLORS = {
        new Color(255, 99, 124), new Color(77, 126, 250),
        new Color(46, 191, 147), new Color(255, 190, 75)
    };
    private static final String[] COLOR_NAMES = {"Red", "Blue", "Green", "Yellow"};

    public PlayerSetupPanel(int selectedPlayers, String difficulty) {
        super("STEP 02  /  PLAYER DETAILS", "Create Your Players", "Each player needs a unique name and color.");
        this.numPlayers = Math.max(2, Math.min(4, selectedPlayers));
        this.difficulty = difficulty == null ? "Easy" : difficulty;
        this.nameFields = new JTextField[this.numPlayers];
        this.selectedColors = new String[this.numPlayers];
        for (int i = 0; i < numPlayers; i++) {
            addPlayer(i, 372 - numPlayers * 54 + i * 108);
        }
        errorLabel = addWords("", Font.BOLD, 16, new Rectangle(60, 602, 1160, 26));
        GlassButton backButton = new GlassButton("Back", 17);
        backButton.addActionListener(e -> backToSetup());
        addControl(backButton, new Rectangle(390, 636, 240, 54));
        GlassButton startButton = new GlassButton("Start Game", 17);
        startButton.setChosen(true);
        startButton.addActionListener(e -> handleStartGame());
        addControl(startButton, new Rectangle(650, 636, 240, 54));
    }

    /** The keyboard is ready for the first name as soon as the page opens. */
    @Override public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(nameFields[0]::requestFocusInWindow);
    }

    /**
     * SRS 3.2.1.3.1 -
     * Creates the name field and color selection controls for one player.
     */
    private void addPlayer(int index, int y) {
        JLabel title = addWords("PLAYER " + (index + 1), Font.BOLD, 13, new Rectangle(322, y, 300, 22));
        title.setHorizontalAlignment(SwingConstants.LEFT);
        nameFields[index] = new GlassTextField("Enter name...");
        nameFields[index].getAccessibleContext().setAccessibleName("Name of player " + (index + 1));
        addControl(nameFields[index], new Rectangle(320, y + 26, 370, 50));
        JLabel colorLabel = addWords("", Font.BOLD, 13, new Rectangle(722, y, 300, 22));
        colorLabel.setHorizontalAlignment(SwingConstants.LEFT);
        ColorDotButton[] dots = new ColorDotButton[COLOR_NAMES.length];
        for (int c = 0; c < COLOR_NAMES.length; c++) {
            int choice = c;
            dots[c] = new ColorDotButton(PLAYER_COLORS[c], COLOR_NAMES[c]);
            dots[c].getAccessibleContext().setAccessibleName(COLOR_NAMES[c] + " for player " + (index + 1));
            dots[c].addActionListener(e -> chooseColor(index, choice, colorLabel, dots));
            addControl(dots[c], new Rectangle(718 + c * 62, y + 25, 52, 52));
        }
        chooseColor(index, index, colorLabel, dots);
    }

    private void chooseColor(int player, int choice, JLabel colorLabel, ColorDotButton[] dots) {
        selectedColors[player] = COLOR_NAMES[choice];
        colorLabel.setText("COLOR  /  " + COLOR_NAMES[choice].toUpperCase());
        for (int i = 0; i < dots.length; i++) dots[i].setChosen(i == choice);
    }

    private void backToSetup() {
        MainMenuScreen.changeWindow((JFrame) SwingUtilities.getWindowAncestor(this), new GameSetupScreen());
    }

    private void showControls(boolean visible) {
        for (Component control : getComponents()) control.setVisible(visible || control == errorLabel);
    }

    /**
     * SRS 3.2.1.3.1 -
     * Collects the selected game settings and starts the game after
     * validating the setup values.
     */
    private void handleStartGame() {
        errorLabel.setForeground(ERROR);
        String[] names = new String[numPlayers];
        String[] colors = new String[numPlayers];
        for (int i = 0; i < numPlayers; i++) {
            names[i] = nameFields[i].getText().trim();
            colors[i] = selectedColors[i];
        }

        String error =
                GameController.validatePlayers(names, colors);
        if (error != null) {
            errorLabel.setText(error);
            int invalidNameIndex =
                    GameController.findInvalidNameIndex(names);
            if (invalidNameIndex >= 0) {
                nameFields[invalidNameIndex].requestFocusInWindow();
            }
            return;
        }
        Window window = SwingUtilities.getWindowAncestor(this);
        if (!(window instanceof JFrame)) {
            errorLabel.setForeground(ERROR);
            errorLabel.setText("Unable to open the game window.");
            return;
        }
        // Last step before the game: 2D (classic) or the 3D version?
        Boolean threeD;
        WorldTheme theme = null;
        errorLabel.setText("");
        showControls(false);        // the next pages open over the same board
        while (true) {
            threeD = ViewVersionDialog.choose(window);
            if (threeD == null) {
                showControls(true);
                return;     // "Back": stay on the player details
            }
            if (!threeD) {
                break;
            }
            // 3D: which world? ("Back" there returns to the question 2D or 3D)
            theme = ThemeChoiceDialog.choose(window);
            if (theme != null) {
                break;
            }
        }
        JFrame frame = (JFrame) window;
        GameController gameController;
        try {
            gameController = GameController.createNewGame(names, colors, difficulty);
        } catch (IllegalStateException exception) {
            // SRS 3.2.9.3.5: report a missing or invalid question bank without leaving setup.
            showControls(true);
            errorLabel.setForeground(ERROR);
            errorLabel.setText("Unable to start game. Check the question bank.");
            JOptionPane.showMessageDialog(this, exception.getMessage(),
                    "Question Bank Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int skipped = gameController.getQuestionLoadWarnings().size();
        if (skipped > 0) {
            JOptionPane.showMessageDialog(this,
                    "The question bank contains invalid records. Skipped: " + skipped
                            + ". The game will use the valid questions.",
                    "Question Bank Warning", JOptionPane.WARNING_MESSAGE);
        }
        errorLabel.setForeground(Color.WHITE);
        errorLabel.setText("Success! Loading game...");
        frame.setTitle("Ludo - Game");
        RoomSound.fadeOut();                // the game has its own sounds
        frame.setMinimumSize(null);         // the game has a size of its own
        WorldTheme world = theme == null ? Themes.defaultTheme() : theme;
        boolean threeDimensional = threeD;
        if (threeDimensional) {
            // 3D: a short transition screen of the world, while the 3D board is built behind it
            WorldIntroScreen intro = new WorldIntroScreen(world);
            GameScreen.switchContentPane(frame, intro, 1150, 800);
            frame.setVisible(true);
            SwingUtilities.invokeLater(() -> {
                GameScreen game = new GameScreen(gameController, difficulty, true, world);
                intro.whenGameReady(() -> {
                    GameScreen.switchContentPane(frame, game, 1150, 800);
                });
            });
            return;
        }
        GameScreen.switchContentPane(frame, new GameScreen(gameController, difficulty, threeD, world), 1150, 800);
        frame.setVisible(true);
    }
}
