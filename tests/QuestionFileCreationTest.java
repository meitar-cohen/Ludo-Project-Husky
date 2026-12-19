import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import Controller.QuestionManagementController;
import Model.Question;
import Model.QuestionRepository;

/**
 * JUnit tests of a missing or empty question file (0 bytes, or only spaces, empty lines or a BOM):
 * the file is created with only its header row, a damaged file is reported clearly,
 * a file with content is never overwritten, and an administrator can build a new bank from the
 * first question. Every test works in its own temporary folder, so data/questions_Husky.csv of
 * the project is not touched.
 * Developer: Daniel (SRS 3.2.9.3.2, 3.2.9.3.5, after the lecturer's instructions).
 */
public class QuestionFileCreationTest {
    private static final String HEADER = "QuestionID,Difficulty,Architectural pattern,Question,"
            + "Answer 1,Answer 2,Answer 3,Answer 4,Correct answer (1-4),"
            + "Advantages / disadvantages covered,Source";

    private Path folder;
    private Path csv;

    @Before
    public void setUp() throws IOException {
        folder = Files.createTempDirectory("ludo-junit-question-file-");
        csv = folder.resolve("data").resolve("questions_Husky.csv");
    }

    @After
    public void tearDown() throws IOException {
        try (var paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static Question question(String text, String difficulty) {
        return new Question(text, new String[]{"A", "B", "C", "D"}, 0, difficulty);
    }

    private int add(QuestionManagementController bank, String text, String difficulty) throws IOException {
        return bank.add(question(text, difficulty), "MVC", "coverage", "source");
    }

    @Test
    public void missingFileIsCreatedWithOnlyTheHeaderRow() throws IOException {
        assertTrue(QuestionRepository.ensureCsvExists(csv));

        assertTrue(Files.isRegularFile(csv));
        String content = Files.readString(csv, StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
        assertEquals(HEADER, content);
        assertTrue(QuestionRepository.loadFromCsv(csv).isEmpty());
    }

    @Test
    public void emptyFileGetsTheHeaderRow() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.createFile(csv);

        assertTrue(QuestionRepository.ensureCsvExists(csv));
        assertTrue(Files.size(csv) > 0);
        assertTrue(QuestionRepository.loadFromCsv(csv).isEmpty());
    }

    @Test
    public void fileWithOnlySpacesAndEmptyLinesGetsTheHeaderRow() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, "\n  \r\n\t\n");

        assertTrue(QuestionRepository.ensureCsvExists(csv));
        assertTrue(QuestionRepository.loadFromCsv(csv).isEmpty());
        QuestionManagementController bank = new QuestionManagementController(csv);
        assertTrue(bank.getQuestions().isEmpty());
        assertEquals(1, add(bank, "First question?", "easy"));
    }

    @Test
    public void fileWithOnlyABomGetsTheHeaderRow() throws IOException {
        // Notepad saves an emptied UTF-8 file as these three bytes.
        Files.createDirectories(csv.getParent());
        Files.write(csv, new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        assertTrue(QuestionRepository.ensureCsvExists(csv));
        String content = Files.readString(csv, StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
        assertEquals(HEADER, content);
        assertTrue(new QuestionManagementController(csv).getQuestions().isEmpty());
    }

    @Test
    public void damagedFileIsReportedClearlyAndNotOverwritten() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, HEADER + "\n1,easy,MVC,\"unclosed quote,A,B,C,D,1,coverage,source\n");
        byte[] before = Files.readAllBytes(csv);

        try {
            new QuestionManagementController(csv);
            fail("A damaged question file was opened");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().startsWith(QuestionManagementController.DAMAGED_FILE));
        }
        assertArrayEquals(before, Files.readAllBytes(csv));
    }

    @Test
    public void fileWithQuestionsIsNotOverwritten() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, HEADER + "\n1,easy,MVC,Question 1,A,B,C,D,1,coverage,source\n");
        byte[] before = Files.readAllBytes(csv);

        assertFalse(QuestionRepository.ensureCsvExists(csv));
        assertArrayEquals(before, Files.readAllBytes(csv));
    }

    @Test
    public void brokenFileIsNotOverwritten() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, "not a question file \"unclosed quote");
        byte[] before = Files.readAllBytes(csv);

        assertFalse(QuestionRepository.ensureCsvExists(csv));
        assertArrayEquals(before, Files.readAllBytes(csv));
    }

    @Test
    public void managementOpensWithMissingFileAndAddsTheFirstQuestion() throws IOException {
        QuestionManagementController bank = new QuestionManagementController(csv);
        assertTrue(bank.wasFileCreated());
        assertTrue(bank.getQuestions().isEmpty());

        assertEquals(1, add(bank, "First question?", "hard"));

        QuestionManagementController reopened = new QuestionManagementController(csv);
        assertFalse(reopened.wasFileCreated());
        assertEquals(1, reopened.getQuestions().size());
        assertEquals("hard", reopened.getQuestions().get(0).getQuestion().getDifficulty());
    }

    @Test
    public void newBankIsBuiltOneLevelAtATime() throws IOException {
        QuestionManagementController bank = new QuestionManagementController(csv);

        add(bank, "Easy question?", "easy");
        add(bank, "Second easy question?", "easy");
        add(bank, "Medium question?", "medium");

        List<Integer> ids = bank.getQuestions().stream().map(r -> r.getId()).toList();
        assertEquals(List.of(1, 2, 3), ids);
        assertEquals(3, QuestionRepository.loadFromCsv(csv).size());
    }

    @Test
    public void changeThatRemovesTheLastQuestionOfALevelIsRejected() throws IOException {
        QuestionManagementController bank = new QuestionManagementController(csv);
        add(bank, "Easy question?", "easy");
        int medium = add(bank, "Medium question?", "medium");
        byte[] before = Files.readAllBytes(csv);

        try {
            bank.update(medium, question("Medium question?", "easy"), "MVC", "coverage", "source");
            fail("The last medium question was changed to easy");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("medium"));
        }
        assertArrayEquals(before, Files.readAllBytes(csv));
    }
}
