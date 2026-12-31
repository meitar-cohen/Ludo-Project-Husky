package View;

import Enums.HomeDestination;

import java.awt.Font;
import java.awt.Rectangle;
import javax.swing.JFrame;

/** First page of a new game, over the Ludo board of the igloo: how many players, and how hard. */
public class GameSetupScreen extends JFrame {

    private static final String[] CROWD_NOTES = {"DUEL", "TRIO", "PARTY"};
    private static final String[] DIFFICULTIES = {"Easy", "Medium", "Hard"};
    private static final String[] DIFFICULTY_NOTES = {"RELAXED", "BALANCED", "CHALLENGE"};

    private int selectedPlayerCount = 2;
    private String selectedDifficulty = "Easy";
    private final GlassButton[] playerCards = new GlassButton[CROWD_NOTES.length];
    private final GlassButton[] difficultyCards = new GlassButton[DIFFICULTIES.length];

    public GameSetupScreen() {
        setTitle("Ludo - New Game");
        MainMenuScreen.applyAppIcon(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        LudoBoardPanel page = new LudoBoardPanel("STEP 01  /  GAME SETUP", "Make it your game",
                "A few quick choices, then you're off!");
        page.addWords("HOW MANY PLAYERS?", Font.BOLD, 15, new Rectangle(60, 176, 1160, 26));
        page.addWords("CHOOSE YOUR DIFFICULTY", Font.BOLD, 15, new Rectangle(60, 386, 1160, 26));
        for (int i = 0; i < CROWD_NOTES.length; i++) {
            int count = i + 2;
            playerCards[i] = new GlassButton(String.valueOf(count), CROWD_NOTES[i], 34, null);
            playerCards[i].addActionListener(e -> {
                selectedPlayerCount = count;
                refreshSelectedCards();
            });
            playerCards[i].getAccessibleContext().setAccessibleName(count + " players");
            playerCards[i].getAccessibleContext().setAccessibleDescription("Choose a " + count + "-player game");
            page.addControl(playerCards[i], new Rectangle(325 + i * 215, 212, 200, 122));
        }
        for (int i = 0; i < DIFFICULTIES.length; i++) {
            String choice = DIFFICULTIES[i];
            difficultyCards[i] = new GlassButton(choice, DIFFICULTY_NOTES[i], 26, null);
            difficultyCards[i].addActionListener(e -> {
                selectedDifficulty = choice;
                refreshSelectedCards();
            });
            difficultyCards[i].getAccessibleContext().setAccessibleName(choice + " difficulty");
            difficultyCards[i].getAccessibleContext().setAccessibleDescription("Choose " + choice + " game difficulty");
            page.addControl(difficultyCards[i], new Rectangle(325 + i * 215, 422, 200, 122));
        }
        GlassButton backButton = new GlassButton("Back to Menu", 17);
        backButton.addActionListener(e -> MainMenuScreen.returnFrom(this, HomeDestination.LUDO_BOARD));
        page.addControl(backButton, new Rectangle(390, 636, 240, 54));
        GlassButton continueButton = new GlassButton("Continue", 17);
        continueButton.setChosen(true);
        continueButton.addActionListener(e -> openPlayerDetails());
        page.addControl(continueButton, new Rectangle(650, 636, 240, 54));
        refreshSelectedCards();
        setContentPane(page);
        MainMenuScreen.fitToRoom(this);
    }

    /**
     * SRS 3.2.1.3.1 -
     * Opens the player setup panel using the selected player count
     * and difficulty.
     */
    private void openPlayerDetails() {
        JFrame detailsFrame = new JFrame("Ludo - Player Setup");
        MainMenuScreen.applyAppIcon(detailsFrame);
        detailsFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        detailsFrame.setContentPane(new PlayerSetupPanel(selectedPlayerCount, selectedDifficulty));
        MainMenuScreen.fitToRoom(detailsFrame);
        MainMenuScreen.changeWindow(this, detailsFrame);
    }

    private void refreshSelectedCards() {
        for (int i = 0; i < playerCards.length; i++) {
            playerCards[i].setChosen(selectedPlayerCount == i + 2);
        }
        for (int i = 0; i < difficultyCards.length; i++) {
            difficultyCards[i].setChosen(DIFFICULTIES[i].equals(selectedDifficulty));
        }
    }
}
