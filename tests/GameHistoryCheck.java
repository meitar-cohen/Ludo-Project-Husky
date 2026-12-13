import Controller.GameController;
import Controller.HistoryController;
import Controller.MovementController;
import Enums.Stage;
import Model.Game;
import Model.GameRecord;
import Model.Player;
import View.GameScreen;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/**
 * SRS 3.2.8.3.1 - 3.2.8.3.4 - saving and reading the game history file.
 * Uses a temporary copy of the file, so the project's history file is not changed.
 */
public class GameHistoryCheck {

    private static void check(String label, boolean ok) {
        if (!ok) {
            throw new AssertionError(label);
        }
        System.out.println("PASS - " + label);
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static JButton findButton(Container container, String text) {
        for (Component child : container.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) {
                return button;
            }
            if (child instanceof Container nested) {
                JButton found = findButton(nested, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean hasLabel(Container container, String text) {
        for (Component child : container.getComponents()) {
            if (child instanceof JLabel label && label.getText() != null
                    && label.getText().contains(text)) {
                return true;
            }
            if (child instanceof Container nested && hasLabel(nested, text)) {
                return true;
            }
        }
        return false;
    }

    /** Waits for a shown "Game not saved" dialog other than {@code previous}. */
    private static JDialog waitForRetryDialog(JDialog previous) throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog dialog && dialog != previous && dialog.isShowing()
                        && findButton(dialog, "Try again") != null) {
                    return dialog;
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("the dialog to try saving again was not shown");
    }

    private static void waitUntil(boolean[] flag) throws InterruptedException {
        for (int i = 0; i < 200 && !flag[0]; i++) {
            Thread.sleep(50);
        }
        check("the end of the game was handled", flag[0]);
    }

    /**
     * Ends a two-player game on a game screen whose history file cannot be written (a folder is in
     * its place). handleGameOver runs on the Swing thread and waits in the dialog; the caller
     * answers the dialog. Returns {game, screen, handled flag}.
     */
    private static Object[] endGameWithBlockedHistory(File historyFile) throws Exception {
        Game game = new Game(TestPlayers.of(new String[] {"Ann", "Bob"},
                new String[] {"Red", "Blue"}), "Easy");
        GameController turns = TestPlayers.controllerFor(game, new MovementController(game));
        GameScreen[] screen = new GameScreen[1];
        SwingUtilities.invokeAndWait(() -> {
            screen[0] = new GameScreen(turns, "Easy");
            new JFrame().setContentPane(screen[0]);
        });
        Field history = GameScreen.class.getDeclaredField("history");
        history.setAccessible(true);
        history.set(screen[0], TestPlayers.historyFor(historyFile));
        Method handleGameOver = GameScreen.class.getDeclaredMethod("handleGameOver");
        handleGameOver.setAccessible(true);
        turns.startGameClock();
        game.setPlayerFinished(0, true);
        boolean[] handled = {false};
        SwingUtilities.invokeLater(() -> {
            try {
                turns.getTurnController().passTurn();
                handleGameOver.invoke(screen[0]);
                handled[0] = true;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        return new Object[] {game, screen[0], handled};
    }

    private static String historyNote(GameScreen screen) throws ReflectiveOperationException {
        Field note = GameScreen.class.getDeclaredField("historyNote");
        note.setAccessible(true);
        return (String) note.get(screen);
    }

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("ludo-history").toFile();

        // 1. הקובץ נוצר עם שורת הכותרת של התבנית אם אינו קיים
        File missing = new File(new File(dir, "data"), HistoryController.HISTORY_FILE_NAME);
        HistoryController historyController = TestPlayers.historyFor(missing);
        check("missing file means no games", historyController.readGames().isEmpty());
        historyController.appendRecord(new GameRecord(1, "easy", "01/11/2026;10:00:00",
                new String[] {"Dana", "Avi", "", ""}, "00:12:30"));
        String content = read(missing);
        check("file created with the template header",
                content.startsWith(HistoryController.HISTORY_HEADER + "\r\n"));
        check("row written in template column order",
                content.contains("1,easy,01/11/2026;10:00:00,Dana,Avi,,,00:12:30\r\n"));

        // 2. הוספה לקובץ התבנית של הקורס (שאינו מסתיים בירידת שורה)
        File template = new File(dir, "template.csv");
        Files.write(template.toPath(), (HistoryController.HISTORY_HEADER
                + "\r\n1,hard,19/10/2026;12:01:00 ,Mor,Noy,Safa,Muhammed,01:05:04")
                .getBytes(StandardCharsets.UTF_8));
        HistoryController templateController = TestPlayers.historyFor(template);
        GameRecord added = new GameRecord(2, "medium", "02/11/2026;18:30:05",
                new String[] {"Noa", "Tal", "Maor", ""}, "00:40:00");
        templateController.appendRecord(added);
        check("next game ID is a running number", added.getGameId() == 2);
        List<GameRecord> games = templateController.readGames();
        check("template row and new row are both read", games.size() == 2);
        check("template sample row is kept", "Mor".equals(games.get(0).getWinner())
                && "hard".equals(games.get(0).getDifficulty()));
        check("new row is on its own line", "Noa".equals(games.get(1).getWinner())
                && games.get(1).getPlaceNames()[3].isEmpty());

        // 3. שורות פגומות מדולגות
        Files.write(template.toPath(), "\r\nnot,a,valid,row\r\nx,easy,a,b,c,d,e,f\r\n"
                .getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
        List<GameRecord> read = templateController.readGames();
        check("damaged rows are skipped and counted",
                read.size() == 2 && templateController.getSkippedRows() == 2);

        // 4. שם עם פסיק נשמר ונקרא נכון
        GameRecord comma = new GameRecord(3, "easy", "03/11/2026;09:00:00",
                new String[] {"Cohen, Dana", "Avi", "", ""}, "00:05:00");
        templateController.appendRecord(comma);
        List<GameRecord> afterComma = templateController.readGames();
        check("name with a comma is kept",
                "Cohen, Dana".equals(afterComma.get(afterComma.size() - 1).getWinner())
                && comma.getGameId() == 3);

        // 5. דירוג לפי סדר הסיום, והמשתתף האחרון במקום האחרון
        Game game = new Game(TestPlayers.of(new String[] {"A", "B", "C"},
                new String[] {"Red", "Blue", "Green"}), "Medium");
        game.setPlayerFinished(2, true);
        game.setPlayerFinished(0, true);
        GameController turns = TestPlayers.controllerFor(
                game, new MovementController(game));
        Player[] ranking = turns.getRanking();
        check("ranking follows the finish order",
                "C".equals(ranking[0].getName()) && "A".equals(ranking[1].getName())
                && "B".equals(ranking[2].getName()));

        // 6. שמירת משחק שהסתיים דרך הבקר, פעם אחת בלבד
        File gameFile = new File(dir, "games.csv");
        HistoryController gameHistory = TestPlayers.historyFor(gameFile);
        turns.startGameClock();
        turns.getTurnController().passTurn();
        check("game is over", game.getStage() == Stage.DONE);
        turns.stopGameClock();
        check("save succeeds", gameHistory.saveFinishedGame(game, turns) == null
                && game.isSavedToHistory());
        gameHistory.saveFinishedGame(game, turns);
        List<GameRecord> saved = TestPlayers.historyFor(gameFile).readGames();
        check("game saved exactly once", saved.size() == 1);
        GameRecord row = saved.get(0);
        check("saved row: medium, places by ranking, empty 4th place",
                "medium".equals(row.getDifficulty()) && "C".equals(row.getPlaceNames()[0])
                && "B".equals(row.getPlaceNames()[2]) && row.getPlaceNames()[3].isEmpty());
        check("saved timestamp and duration formats",
                row.getTimestamp().matches("\\d{2}/\\d{2}/\\d{4};\\d{2}:\\d{2}:\\d{2}")
                && row.getDuration().matches("\\d{2}:\\d{2}:\\d{2}"));

        // 7. משחק בלי אף הטלה לא נשמר
        Game unplayed = new Game(TestPlayers.of(new String[] {"A", "B"},
                new String[] {"Red", "Blue"}), "Easy");
        File unplayedFile = new File(dir, "unplayed.csv");
        GameController unplayedTurns = TestPlayers.controllerFor(
                unplayed, new MovementController(unplayed));
        TestPlayers.historyFor(unplayedFile).saveFinishedGame(
                unplayed, unplayedTurns);
        check("a game without any roll is not saved", !unplayedFile.exists());

        // 8. כשל בכתיבה מחזיר הודעת שגיאה במקום קריסה
        File blocked = new File(dir, "blocked");
        check("create blocking folder", blocked.mkdir());
        Game failing = new Game(TestPlayers.of(new String[] {"A", "B"},
                new String[] {"Red", "Blue"}), "Easy");
        GameController failingTurns = TestPlayers.controllerFor(
                failing, new MovementController(failing));
        failingTurns.startGameClock();
        String error = TestPlayers.historyFor(blocked).saveFinishedGame(
                failing, failingTurns);
        check("write failure returns an error message", error != null && !failing.isSavedToHistory());

        // 9. טעינת ההיסטוריה למסך: המשחק החדש ראשון
        HistoryController loadedHistory = TestPlayers.historyFor(template);
        List<GameRecord> result = loadedHistory.loadHistory();
        check("history is loaded newest first",
                result.get(0).getGameId() == 3
                && loadedHistory.getSkippedRows() == 2);

        // 10. SRS 3.2.8.3.4 - שורה עם רמת קושי, תאריך, משך או שמות לא תקינים מדולגת
        File invalid = new File(dir, "invalid.csv");
        Files.write(invalid.toPath(), (HistoryController.HISTORY_HEADER + "\r\n"
                + "1,Hard,19/10/2026; 12:01:00,Mor,Noy,,,01:05:04\r\n"     // valid: capital letter, space after ';'
                + "20,expert,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n"   // no such difficulty
                + "3,,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n"          // empty difficulty
                + "4,easy,29/02/2026;12:01:00,Mor,Noy,,,01:05:04\r\n"      // 2026 has no 29 February
                + "5,easy,19/10/2026;25:00:00,Mor,Noy,,,01:05:04\r\n"      // no such hour
                + "6,easy,2026-10-19 12:01:00,Mor,Noy,,,01:05:04\r\n"      // another date format
                + "7,easy,19/10/2026;12:01:00,Mor,Noy,,,01:65:04\r\n"      // 65 minutes
                + "8,easy,19/10/2026;12:01:00,Mor,Noy,,,abc\r\n"           // duration is not a time
                + "9,easy,19/10/2026;12:01:00,Mor,,,,01:05:04\r\n"         // one player only
                + "10,easy,19/10/2026;12:01:00,Mor,,Safa,,01:05:04\r\n"    // empty 2nd place before the 3rd
                + "0,easy,19/10/2026;12:01:00,Mor,Noy,,,01:05:04\r\n"      // gameID 0
                + "11,medium,01/01/2026;00:00:00,A,B,C,D,00:00:00\r\n"     // valid
                + "12,hard,29/02/2028;23:59:59,A,B,C,,100:00:00\r\n")      // valid: leap day, long game
                .getBytes(StandardCharsets.UTF_8));
        HistoryController invalidHistory = TestPlayers.historyFor(invalid);
        List<GameRecord> valid = invalidHistory.loadHistory();
        check("rows with a wrong difficulty, date, duration or names are skipped",
                valid.size() == 3 && invalidHistory.getSkippedRows() == 10
                && invalidHistory.getLoadedHistorySize() == 3);
        check("only the valid rows reach the history screen, newest first",
                invalidHistory.getLoadedGameId(0) == 12 && invalidHistory.getLoadedGameId(1) == 11
                && invalidHistory.getLoadedGameId(2) == 1
                && "Hard".equals(HistoryController.toDisplayDifficulty(
                        invalidHistory.getLoadedGameDifficulty(2))));

        // 11. משחק חדש לא מקבל gameID של שורה שדולגה
        Game afterInvalid = new Game(TestPlayers.of(new String[] {"A", "B"},
                new String[] {"Red", "Blue"}), "Easy");
        GameController afterInvalidTurns = TestPlayers.controllerFor(
                afterInvalid, new MovementController(afterInvalid));
        afterInvalidTurns.startGameClock();
        check("save next to damaged rows succeeds",
                invalidHistory.saveFinishedGame(afterInvalid, afterInvalidTurns) == null);
        List<GameRecord> afterSave = invalidHistory.readGames();
        GameRecord newest = afterSave.get(afterSave.size() - 1);
        check("a new game does not reuse the gameID of a skipped row",
                afterSave.size() == 4 && newest.getGameId() == 21
                && "easy".equals(newest.getDifficulty()));

        // 12. SRS 3.2.8.3.4 - שמירה שנכשלה בסוף המשחק: הודעת שגיאה, ואפשר לנסות שוב
        File retryFile = new File(new File(dir, "retry"), "history.csv");
        check("block the history file with a folder", retryFile.mkdirs());
        Object[] first = endGameWithBlockedHistory(retryFile);
        Game retryGame = (Game) first[0];
        JDialog failed = waitForRetryDialog(null);
        check("the failed save shows the error and keeps the results",
                hasLabel(failed, "could not be saved") && !retryGame.isSavedToHistory()
                && retryGame.getStage() == Stage.DONE);
        check("remove the blocking folder", retryFile.delete());
        JButton tryAgain = findButton(failed, "Try again");
        SwingUtilities.invokeLater(tryAgain::doClick);
        waitUntil((boolean[]) first[2]);
        List<GameRecord> retried = TestPlayers.historyFor(retryFile).readGames();
        check("try again saves the same game once",
                retryGame.isSavedToHistory() && retried.size() == 1
                && "Ann".equals(retried.get(0).getWinner()) && "Bob".equals(retried.get(0).getPlaceNames()[1]));
        check("the end screen says the game was saved",
                "This game was saved to the game history.".equals(historyNote((GameScreen) first[1])));

        // 13. ניסיון חוזר שנכשל שוב מציג את ההודעה שוב; אפשר להמשיך בלי לשמור
        File stillBlocked = new File(new File(dir, "blocked-again"), "history.csv");
        check("block the second history file", stillBlocked.mkdirs());
        Object[] second = endGameWithBlockedHistory(stillBlocked);
        JDialog firstTry = waitForRetryDialog(null);
        JButton againButton = findButton(firstTry, "Try again");
        SwingUtilities.invokeLater(againButton::doClick);
        JDialog secondTry = waitForRetryDialog(firstTry);
        check("a retry that fails again asks again", !((boolean[]) second[2])[0]);
        JButton skip = findButton(secondTry, "Continue without saving");
        SwingUtilities.invokeLater(skip::doClick);
        waitUntil((boolean[]) second[2]);
        String note = historyNote((GameScreen) second[1]);
        check("continue without saving keeps the error for the end screen",
                !((Game) second[0]).isSavedToHistory() && stillBlocked.isDirectory()
                && note.startsWith("The game could not be saved"));

        System.out.println("All game history checks passed.");
        System.exit(0);
    }
}
