
package Tests;

import java.io.IOException;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;

import Model.Question;
import Model.QuestionRepository;
import Model.QuestionRecord;

/**
 * בדיקות לטעינת מאגר השאלות מקובץ CSV.
 */
public class QuestionRepositoryCheck {

    private static final String HEADER = "QuestionID,Difficulty,Architectural pattern,Question,Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4),Advantages / disadvantages covered,Source\n";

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
        checkQuestionIdValidation();

        System.out.println(
                "All question repository checks passed.");
    }
    // בדיקות פענוח על נתונים קבועים, ללא תלות בסדר השאלות במאגר האמיתי.
    private static void checkAnswerIndexAndQuotedFields() throws IOException {
        Path file = Files.createTempFile("questions-parser-", ".csv");
        try {
            Files.writeString(file,
                    HEADER
                    + "1,Easy,MVC,First question,\"A, with comma\",B,C,D,1,coverage,source\n"
                    + "2,Medium,MVC,Second question,A,B,C,D,2,coverage,source\n"
                    + "3,Hard,MVC,Third question,A,B,C,D,3,coverage,source\n"
                    + "4,Easy,MVC,Fourth question,A,B,C,D,4,coverage,source\n");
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
                    HEADER
                    + "1,Easy,MVC,First valid question,A,B,C,D,1,coverage,source\n"
                    + "2,Easy,MVC,Missing columns,A,B\n"
                    + "3,Medium,MVC,Invalid answer,A,B,C,D,5,coverage,source\n"
                    + "4,Unknown,MVC,Invalid difficulty,A,B,C,D,1,coverage,source\n"
                    + "5,Hard,MVC,Empty option,A,,C,D,1,coverage,source\n"
                    + "6,Hard,MVC,Last valid question,A,B,C,D,2,coverage,source\n");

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
                // מסלול הטעינה ללא רשימת אזהרות נשאר מחמיר.
            }
            Files.writeString(file,
                    HEADER
                    + "1,Easy,MVC,\"Unclosed quoted field,A,B,C,D,1\n");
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

    // אימות מזהים בשני מסלולי הטעינה על אותו קובץ זמני.
    private static void checkQuestionIdValidation() throws IOException {
        Path file = Files.createTempFile("questions-ids-", ".csv");
        try {
            String csv = HEADER
                    + "1,Easy,MVC,First valid,A,B,C,D,1,coverage,source\n"
                    + "abc,Easy,MVC,Non-numeric ID,A,B,C,D,1,coverage,source\n"
                    + ",Easy,MVC,Missing ID,A,B,C,D,1,coverage,source\n"
                    + "0,Medium,MVC,Zero ID,A,B,C,D,1,coverage,source\n"
                    + "-2,Hard,MVC,Negative ID,A,B,C,D,1,coverage,source\n"
                    + "1,Hard,MVC,Duplicate ID,A,B,C,D,1,coverage,source\n"
                    + "2147483648,Hard,MVC,Overflow ID,A,B,C,D,1,coverage,source\n"
                    + "2,Hard,MVC,Invalid answer,A,B,C,D,5,coverage,source\n"
                    + "2,Hard,MVC,Last valid,A,B,C,D,2,coverage,source\n";
            Files.writeString(file, csv);
            List<String> gameWarnings = new ArrayList<>();
            List<String> managementWarnings = new ArrayList<>();
            List<Question> questions = QuestionRepository.loadFromCsv(file, gameWarnings);
            List<QuestionRecord> records = QuestionRepository.loadRecordsFromCsv(file, managementWarnings);
            check(questions.size() == 2 && records.size() == 2,
                    "Both loaders must retain only the two valid questions");
            check(records.get(0).getId() == 1 && records.get(1).getId() == 2,
                    "Incorrect valid question IDs");
            check(questions.get(0).getText().equals("First valid")
                    && questions.get(1).getText().equals("Last valid"),
                    "Invalid row was accepted or valid row lost");
            check(gameWarnings.size() == 7 && gameWarnings.equals(managementWarnings),
                    "Both loaders must report the same seven invalid records");
            try {
                QuestionRepository.loadFromCsv(file);
                throw new AssertionError("Strict game loading must reject invalid IDs");
            } catch (IOException expected) { }
            try {
                QuestionRepository.loadRecordsFromCsv(file);
                throw new AssertionError("Strict management loading must reject invalid IDs");
            } catch (IOException expected) { }
            check(Files.readString(file).equals(csv), "Loading changed the CSV");
            System.out.println("PASS - Both loaders reject malformed and duplicate question IDs consistently");
            System.out.println("PASS - Both strict loaders reject invalid IDs and preserve the CSV");
            Files.writeString(file, HEADER.substring("QuestionID,".length())
                    + "Easy,MVC,Missing ID column,A,B,C,D,1,coverage,source\n");
            try {
                QuestionRepository.loadFromCsv(file, new ArrayList<>());
                throw new AssertionError("Missing ID column must be rejected");
            } catch (IOException expected) {
                check(expected.getMessage().contains("QuestionID"), "Unexpected schema error");
            }
            System.out.println("PASS - Missing QuestionID column rejected");
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
