
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.Field;
import javax.swing.*;
import View.PlayerSetupPanel;
import View.GameScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.io.File;
import java.util.List;
import java.util.concurrent.TimeUnit;

import Controller.GameController;
import Controller.MovementController;
import Model.Game;
import Model.Player;
import Model.Question;
import Model.QuestionRepository;

/**
 * בדיקת החיבור בין בקר המשחק למאגר השאלות הקיים.
 */
public class GameControllerQuestionCheck {

    // בדיקת תנאי והצגת שגיאה במקרה של כישלון
    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "startup-fixtures".equals(args[0])) {
            checkStartupFixtures();
            return;
        }

        if (args.length == 1 && "ui-startup-fixtures".equals(args[0])) {
            try {
                checkUiStartupFixtures();
            } finally {
                SwingUtilities.invokeAndWait(() -> {
                    for (Window window : Window.getWindows()) window.dispose();
                });
            }
            System.exit(0);
        }
        if (args.length == 1 && "ui".equals(args[0])) {
            runIsolatedStartupChecks(true);
            return;
        }

        // טעינת מאגר השאלות האמיתי לצורך השוואה
        List<Question> questions =
                QuestionRepository.loadProjectQuestions();

        // יצירת משחק בדיקה עם שני משתתפים
        Player[] players = {
                new Player("A", "Red"),
                new Player("B", "Blue")
        };

        Game game = new Game(players, "Easy");

        GameController controller = TestPlayers.controllerFor(
                game, new MovementController(game));

        // בדיקה שהשאלה הראשונית מגיעה ממאגר ה-CSV
        check(questions.stream().anyMatch(q ->
                q.getText().equals(controller.getQuestionText())),
                "Initial question was not loaded from CSV");

        System.out.println("PASS - Initial question comes from CSV");

        // בדיקת בחירת שאלות בכל שלוש רמות הקושי
        String[] difficulties = {"easy", "medium", "hard"};

        for (String difficulty : difficulties) {

            // בחירת 100 שאלות בכל רמת קושי
            for (int i = 0; i < 100; i++) {

                controller.selectQuestion(difficulty);

                // איתור השאלה שנבחרה במאגר המקורי
                Question matching = questions.stream()
                        .filter(q -> q.getText()
                                .equals(controller.getQuestionText()))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError(
                                "Selected question not found in CSV"));

                // אימות שרמת השאלה מתאימה לרמה המבוקשת
                check(matching.getDifficulty()
                                .equalsIgnoreCase(difficulty),
                        "Incorrect question difficulty: " + difficulty);

                // אימות מספר אפשרויות התשובה
                check(controller.getQuestionOptions().length == 4,
                        "Each question must have four options");

                // אימות אינדקס התשובה הנכונה מול הקובץ
                check(controller.getCorrectQuestionAnswerIndex()
                                == matching.getCorrectIndex(),
                        "Correct answer index does not match CSV");

                // אימות שתשובה נכונה מזוהה כתקינה
                check(controller.isCorrectQuestionAnswer(
                                matching.getCorrectIndex()),
                        "Correct answer was rejected");

                // אימות שאינדקסים לא חוקיים נדחים
                check(!controller.isCorrectQuestionAnswer(-1)
                                && !controller.isCorrectQuestionAnswer(4),
                        "Out-of-range answer was accepted");
            }
        }

        System.out.println(
                "PASS - 300 selections match CSV, level and answer");

        // בדיקת תקלות על עותק מבודד, בלי לשנות את המאגר האמיתי.
        runIsolatedStartupChecks(false);

        System.out.println(
                "All game controller question checks passed.");
    }
    // מעתיקים רק את המחלקות המקומפלות למיקום זמני, כדי שנתיב ה-CSV
    // של תהליך הבדיקה לא יצביע בטעות על קובץ השאלות של הפרויקט.
    private static void runIsolatedStartupChecks(boolean ui) throws Exception {
        Path temporary = Files.createTempDirectory("ludo-question-startup-");
        Process process = null;
        try {
            // אחרי הפרדת תיקיות הבנייה, מחלקות המשחק והבדיקות נמצאות במיקומים שונים.
            // מעתיקים את שתיהן לסביבה זמנית כדי שלא לגשת למאגר האמיתי.
            var origins = new LinkedHashSet<Path>();
            origins.add(Path.of(GameControllerQuestionCheck.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI()));
            origins.add(Path.of(GameController.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI()));
            Path classes = Files.createDirectory(temporary.resolve("bin"));
            var classpath = new ArrayList<String>();
            classpath.add(classes.toString());
            int jarIndex = 0;
            for (Path original : origins) {
                if (Files.isDirectory(original)) {
                    try (var paths = Files.walk(original)) {
                        for (Path file : paths.filter(Files::isRegularFile)
                                .filter(path -> path.toString().endsWith(".class")).toList()) {
                            Path target = classes.resolve(original.relativize(file));
                            Files.createDirectories(target.getParent());
                            Files.copy(file, target);
                        }
                    }
                } else {
                    classpath.add(Files.copy(original,
                            temporary.resolve("test-" + jarIndex++ + ".jar")).toString());
                }
            }
            String testClasspath = String.join(File.pathSeparator, classpath);
            String executable = System.getProperty("os.name").startsWith("Windows")
                    ? "java.exe" : "java";
            Path java = Path.of(System.getProperty("java.home"), "bin", executable);
            process = new ProcessBuilder(java.toString(), "-Djava.awt.headless=" + !ui,
                    "-cp", testClasspath,
                    GameControllerQuestionCheck.class.getName(),
                    ui ? "ui-startup-fixtures" : "startup-fixtures")
                    .directory(temporary.toFile()).inheritIO().start();
            check(process.waitFor(30, TimeUnit.SECONDS), "Startup checks timed out");
            check(process.exitValue() == 0, "Isolated startup checks failed");
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                process.waitFor();
            }
            try (var paths = Files.walk(temporary)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static String fixture(int count, boolean includeHard) {
        StringBuilder csv = new StringBuilder("QuestionID,Difficulty,Architectural pattern,Question,Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4),Advantages / disadvantages covered,Source\n");
        String[] levels = includeHard ? new String[]{"easy", "medium", "hard"}
                : new String[]{"easy", "medium"};
        for (int i = 0; i < count; i++) {
            csv.append(i + 1).append(',').append(levels[i % levels.length])
                    .append(",MVC,Question ").append(i + 1)
                    .append(",A,B,C,D,1,coverage,source\n");
        }
        return csv.toString();
    }

    private static void expectStartupFailure(String expectedMessage) {
        try {
            GameController.createNewGame(new String[]{"C", "D", "E"},
                    new String[]{"Green", "Blue", "Red"}, "Medium");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains(expectedMessage),
                    "Unexpected startup error: " + expected.getMessage());
            return;
        }
        throw new AssertionError("Invalid bank accepted: " + expectedMessage);
    }

    private static void checkStartupFixtures() throws Exception {
        // כל הפעולות בקובץ זמני של תהליך הבדיקה בלבד.
        Path csv = QuestionRepository.getProjectCsvPath();
        Files.createDirectories(csv.getParent());
        GameController controller = GameController.getInstance();
        // A missing question file is created with only its header row, and a Medium game,
        // which has question squares, is still rejected because the new bank is empty.
        expectStartupFailure("at least 30 valid questions");
        check(!controller.hasGame(), "Missing CSV left an initialized game");
        check(Files.isRegularFile(csv) && QuestionRepository.loadFromCsv(csv).isEmpty(),
                "Missing CSV was not created with only its header row");
        System.out.println("PASS - Missing CSV is created empty and Medium is rejected before game initialization");

        Files.writeString(csv, fixture(30, true) + "31,broken\n");
        GameController started = GameController.createNewGame(new String[]{"A", "B"},
                new String[]{"Red", "Blue"}, "Easy");
        check(started == controller && controller.hasGame(), "Valid bank rejected");
        check(controller.getQuestionLoadWarnings().size() == 1,
                "Malformed record was not reported");
        for (String level : new String[]{"easy", "medium", "hard"}) {
            controller.selectQuestion(level);
            check(level.equalsIgnoreCase(controller.getQuestionDifficulty()), "Missing level");
        }
        System.out.println("PASS - Valid questions loaded and malformed record reported");

        String previousQuestion = controller.getQuestionText();
        Files.writeString(csv, fixture(29, true));
        expectStartupFailure("at least 30 valid questions");
        Files.writeString(csv, fixture(30, false));
        expectStartupFailure("no valid hard questions");
        Files.writeString(csv, fixture(30, true) + "\"unclosed quote");
        expectStartupFailure("Unable to load");
        Files.delete(csv);
        expectStartupFailure("at least 30 valid questions");
        check(controller.getPlayerCount() == 2 && "Easy".equals(controller.getDifficulty())
                && previousQuestion.equals(controller.getQuestionText())
                && controller.getQuestionLoadWarnings().size() == 1,
                "Failed startup changed the previous game");
        System.out.println("PASS - Insufficient, incomplete and broken banks rejected without resetting previous game");

        Files.writeString(csv, fixture(31, true));
        GameController.createNewGame(new String[]{"C", "D", "E"},
                new String[]{"Green", "Blue", "Red"}, "Medium");
        check(controller.getPlayerCount() == 3 && controller.getQuestionLoadWarnings().isEmpty(),
                "Valid restart failed or warnings were not cleared");
        System.out.println("PASS - Valid restart clears previous warnings and accepts more than 30 questions");

        checkEasyNeedsNoQuestions(csv, controller);
    }

    // SRS 3.2.2.3.2: an Easy board has no question squares, so the question bank never blocks it.
    private static void checkEasyNeedsNoQuestions(Path csv, GameController controller) throws Exception {
        Files.delete(csv);
        GameController easy = GameController.createNewGame(new String[]{"F", "G"},
                new String[]{"Red", "Blue"}, "Easy");
        check(easy == controller && controller.hasGame() && "Easy".equals(controller.getDifficulty()),
                "Easy game without a question file was rejected");
        check(Files.isRegularFile(csv) && QuestionRepository.loadFromCsv(csv).isEmpty(),
                "Easy game did not create the missing question file");
        try {
            controller.selectQuestion("easy");
            throw new AssertionError("A question was selected without a question bank");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("No questions"), "Unexpected error: " + expected.getMessage());
        }
        System.out.println("PASS - Easy starts without a question file and creates it");

        Files.writeString(csv, fixture(30, true) + "\"unclosed quote");
        GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Easy");
        check(controller.hasGame() && controller.getQuestionLoadWarnings().isEmpty(),
                "Easy game was blocked by an unreadable question file");
        check(Files.readString(csv).endsWith("\"unclosed quote"), "Unreadable question file was overwritten");
        System.out.println("PASS - Easy starts with an unreadable question file and leaves it unchanged");

        // A file that was emptied in a text editor (only a BOM, spaces or empty lines) counts as empty.
        Files.write(csv, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, '\n', ' ', '\n'});
        GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Easy");
        check(controller.hasGame() && QuestionRepository.loadFromCsv(csv).isEmpty(),
                "Easy game with a blank question file failed or the header row was not written");
        Files.write(csv, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        try {
            GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Medium");
            throw new AssertionError("Medium game started with a blank question file");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("at least 30 valid questions"),
                    "Blank file was reported as damaged: " + expected.getMessage());
        }
        System.out.println("PASS - Blank question file (BOM, spaces) is treated as empty, not as damaged");

        Files.writeString(csv, fixture(30, true) + "\"unclosed quote");
        try {
            GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Medium");
            throw new AssertionError("Medium game started with a damaged question file");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("Unable to load") && expected.getMessage().contains("damaged"),
                    "Damaged file message is unclear: " + expected.getMessage());
        }
        System.out.println("PASS - Damaged question file: Medium shows a clear message");

        Files.writeString(csv, fixture(12, true));
        GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Easy");
        check(controller.hasGame() && "Easy".equals(controller.getDifficulty()), "Easy rejected a small bank");
        try {
            GameController.createNewGame(new String[]{"F", "G"}, new String[]{"Red", "Blue"}, "Hard");
            throw new AssertionError("Hard game started with 12 questions");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("at least 30 valid questions"),
                    "Unexpected Hard error: " + expected.getMessage());
        }
        check("Easy".equals(controller.getDifficulty()), "Rejected Hard game replaced the Easy game");
        System.out.println("PASS - Small bank: Easy starts, Hard is rejected without resetting the game");
    }

    // בדיקת ממשק אמיתית: הקובץ הזמני מבודד מהמאגר המקורי כמו בבדיקות הבקר.
    private static void checkUiStartupFixtures() throws Exception {
        Path csv = QuestionRepository.getProjectCsvPath();
        Files.createDirectories(csv.getParent());
        verifySetupDialog("Medium", "Question Bank Error", "at least 30 valid questions", false);
        System.out.println("PASS - Missing CSV: Medium shows error and keeps player setup open");
        Files.deleteIfExists(csv);
        verifySetupDialog("Easy", null, null, true);
        check(Files.isRegularFile(csv), "Easy setup did not create the missing question file");
        System.out.println("PASS - Missing CSV: Easy starts without a dialog and the file is created");
        Files.write(csv, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        verifySetupDialog("Medium", "Question Bank Error", "at least 30 valid questions", false);
        System.out.println("PASS - Blank question file: Medium shows the 30-question message");
        Files.writeString(csv, fixture(29, true));
        verifySetupDialog("Medium", "Question Bank Error", "at least 30 valid questions", false);
        System.out.println("PASS - Insufficient bank: Medium shows error and keeps player setup open");
        Files.writeString(csv, fixture(30, true) + "31,broken\n");
        verifySetupDialog("Easy", "Question Bank Warning", "Skipped: 1", true);
        System.out.println("PASS - Malformed record shows warning and valid game starts");
        Files.writeString(csv, fixture(30, true));
        verifySetupDialog("Easy", null, null, true);
        System.out.println("PASS - Valid bank starts without warning");
    }

    private static void verifySetupDialog(String difficulty, String title, String message, boolean starts)
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame("Setup Test");
            PlayerSetupPanel setup = new PlayerSetupPanel(2, difficulty);
            frame.setContentPane(setup);
            frame.pack();
            frame.setVisible(true);
            boolean[] seen = {false};
            String[] observed = {null};
            Timer timer = new Timer(50, event -> {
                for (Window window : Window.getWindows()) {
                    if (!(window instanceof JDialog dialog) || !dialog.isShowing()) continue;
                    if ("Ludo - Choose Version".equals(dialog.getTitle())) {
                        dialog.getRootPane().getDefaultButton().doClick(0);
                    } else {
                        JOptionPane pane = findOptionPane(dialog);
                        seen[0] = true;
                        observed[0] = dialog.getTitle() + ": "
                                + (pane == null ? "" : pane.getMessage());
                        dialog.dispose();
                    }
                }
            });
            try {
                Field names = PlayerSetupPanel.class.getDeclaredField("nameFields");
                names.setAccessible(true);
                JTextField[] fields = (JTextField[]) names.get(setup);
                fields[0].setText("Alice");
                fields[1].setText("Bob");
                JButton start = findButton(setup, "Start Game");
                check(start != null, "Start Game button missing");
                timer.start();
                start.doClick(0);
                check(seen[0] == (title != null), "Unexpected dialog: " + observed[0]);
                if (title != null) {
                    check(observed[0].startsWith(title + ":") && observed[0].contains(message),
                            "Unexpected dialog content: " + observed[0]);
                }
                check(starts ? frame.getContentPane() instanceof GameScreen
                        : frame.getContentPane() == setup && "Setup Test".equals(frame.getTitle()),
                        "Unexpected screen after starting game");
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            } finally {
                timer.stop();
                frame.dispose();
            }
        });
    }

    private static JOptionPane findOptionPane(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JOptionPane pane) return pane;
            if (child instanceof Container nested) {
                JOptionPane pane = findOptionPane(nested);
                if (pane != null) return pane;
            }
        }
        return null;
    }

    private static JButton findButton(Container container, String text) {
        for (Component child : container.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) return button;
            if (child instanceof Container nested) {
                JButton button = findButton(nested, text);
                if (button != null) return button;
            }
        }
        return null;
    }
}
