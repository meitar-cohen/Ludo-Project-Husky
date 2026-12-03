
package Tests;

import java.io.IOException;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;

import Model.Question;
import Model.QuestionRepository;

/**
 * בדיקות לטעינת מאגר השאלות מקובץ CSV.
 */
public class QuestionRepositoryCheck {

    // אימות תנאי בדיקה
    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) throws IOException {

    	List<Question> questions =
    	        QuestionRepository.loadProjectQuestions();

        // בדיקה שכל השאלות הקיימות נטענו
        check(questions.size() >= 30,
                "Expected at least 30 questions");

        System.out.println("PASS - Questions loaded: "
                + questions.size());

        int easy = 0;
        int medium = 0;
        int hard = 0;

        // בדיקת תקינות כל השאלות
        for (Question question : questions) {

            check(!question.getText().isBlank(),
                    "Question text is empty");

            check(question.getOptions().length == 4,
                    "Question must have four options");

            check(question.getCorrectIndex() >= 0
                    && question.getCorrectIndex() < 4,
                    "Invalid correct answer index");

            // ספירת שאלות לפי רמת קושי
            switch (question.getDifficulty().toLowerCase()) {
                case "easy" -> easy++;
                case "medium" -> medium++;
                case "hard" -> hard++;
                default -> throw new AssertionError(
                        "Unknown difficulty: "
                                + question.getDifficulty());
            }
        }

        // אימות כמות השאלות בכל רמה במאגר הנוכחי
        check(easy >= 3, "Missing easy questions");
        check(medium >= 4, "Missing medium questions");
        check(hard >= 4, "Missing hard questions");

        System.out.println("PASS - Easy: " + easy);
        System.out.println("PASS - Medium: " + medium);
        System.out.println("PASS - Hard: " + hard);

        checkAnswerIndexAndQuotedFields();

        checkMalformedRecords();

        System.out.println(
                "All question repository checks passed.");
    }
    // בדיקות פענוח על נתונים קבועים, ללא תלות בסדר השאלות במאגר האמיתי.
    private static void checkAnswerIndexAndQuotedFields() throws IOException {
        Path file = Files.createTempFile("questions-parser-", ".csv");
        try {
            Files.writeString(file,
                    "Difficulty,Question,Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4)\n"
                    + "Easy,First question,\"A, with comma\",B,C,D,1\n"
                    + "Medium,Second question,A,B,C,D,2\n"
                    + "Hard,Third question,A,B,C,D,3\n"
                    + "Easy,Fourth question,A,B,C,D,4\n");
            List<Question> questions = QuestionRepository.loadFromCsv(file);
            check(questions.size() == 4, "Expected four fixture questions");
            for (int i = 0; i < 4; i++) {
                check(questions.get(i).getCorrectIndex() == i,
                        "Incorrect answer index conversion: " + (i + 1));
            }
            check(questions.get(0).getOptions()[0].equals("A, with comma"),
                    "CSV quoted field was not parsed correctly");
            System.out.println("PASS - Answer index conversion (1-4)");
            System.out.println("PASS - CSV quoted fields");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    // בדיקת רשומות פגומות לצד רשומות תקינות, ללא שינוי במאגר האמיתי.
    private static void checkMalformedRecords() throws IOException {
        Path file = Files.createTempFile("questions-invalid-", ".csv");
        try {
            Files.writeString(file,
                    "Difficulty,Question,Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4)\n"
                    + "Easy,First valid question,A,B,C,D,1\n"
                    + "Easy,Missing columns,A,B\n"
                    + "Medium,Invalid answer,A,B,C,D,5\n"
                    + "Unknown,Invalid difficulty,A,B,C,D,1\n"
                    + "Hard,Empty option,A,,C,D,1\n"
                    + "Hard,Last valid question,A,B,C,D,2\n");

            List<String> warnings = new ArrayList<>();
            List<Question> questions = QuestionRepository.loadFromCsv(file, warnings);
            check(questions.size() == 2, "Only valid questions should be loaded");
            check(warnings.size() == 4, "Every invalid record should be reported");
            check(questions.get(0).getText().equals("First valid question"),
                    "First valid question was lost");
            check(questions.get(1).getText().equals("Last valid question"),
                    "Loading did not continue after invalid records");
            try {
                QuestionRepository.loadFromCsv(file);
                throw new AssertionError("Strict loading must reject invalid records");
            } catch (IOException expected) {
                // מסלול הטעינה הקיים נשאר מחמיר עד שילוב הדיווח בבקר המשחק.
            }
            Files.writeString(file,
                    "Difficulty,Question,Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4)\n"
                    + "Easy,\"Unclosed quoted field,A,B,C,D,1\n");
            try {
                QuestionRepository.loadFromCsv(file, new ArrayList<>());
                throw new AssertionError("Unclosed CSV quote must not be silently ignored");
            } catch (IOException expected) {
                // אי אפשר לבודד רשומות כשהמבנה התחבירי של הקובץ אינו תקין.
            }
            System.out.println("PASS - Malformed records skipped and reported");
            System.out.println("PASS - Strict loading and broken CSV structure rejected");
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
