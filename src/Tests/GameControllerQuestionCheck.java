
package Tests;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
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
        runIsolatedStartupChecks();

        System.out.println(
                "All game controller question checks passed.");
    }
    // מעתיקים רק את המחלקות המקומפלות למיקום זמני, כדי שנתיב ה-CSV
    // של תהליך הבדיקה לא יצביע בטעות על קובץ השאלות של הפרויקט.
    private static void runIsolatedStartupChecks() throws Exception {
        Path temporary = Files.createTempDirectory("ludo-question-startup-");
        Process process = null;
        try {
            Path original = Path.of(GameControllerQuestionCheck.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI());
            Path testClasspath;
            if (Files.isDirectory(original)) {
                testClasspath = Files.createDirectory(temporary.resolve("bin"));
                try (var paths = Files.walk(original)) {
                    for (Path file : paths.filter(Files::isRegularFile)
                            .filter(path -> path.toString().endsWith(".class")).toList()) {
                        Path target = testClasspath.resolve(original.relativize(file));
                        Files.createDirectories(target.getParent());
                        Files.copy(file, target);
                    }
                }
            } else {
                testClasspath = Files.copy(original, temporary.resolve("test.jar"));
            }
            String executable = System.getProperty("os.name").startsWith("Windows")
                    ? "java.exe" : "java";
            Path java = Path.of(System.getProperty("java.home"), "bin", executable);
            process = new ProcessBuilder(java.toString(), "-Djava.awt.headless=true",
                    "-cp", testClasspath.toString(),
                    GameControllerQuestionCheck.class.getName(), "startup-fixtures")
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
        expectStartupFailure("Unable to load");
        check(!controller.hasGame(), "Missing CSV left an initialized game");
        System.out.println("PASS - Missing CSV rejected before game initialization");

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
        expectStartupFailure("Unable to load");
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
    }
}
