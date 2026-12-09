import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import Controller.MovementController;
import Controller.QuestionController;
import Controller.QuestionManagementController;
import Model.AdminCredentials;
import Model.Game;
import Model.Question;
import Model.QuestionBank;

/**
 * JUnit tests of the question square: the steps of each difficulty, the answer check,
 * the movement after a right or a wrong answer, and the admin login.
 * Developer: Meitar (SRS 3.2.6.3.2, 3.2.9.3.1).
 */
public class QuestionControllerTest {
    private static final int ROUTE_SIZE = 52;
    private static final String PASSWORD = "LocalAdmin!2026";

    private QuestionController questions;
    private Question question;
    private Game game;
    private MovementController movement;
    private Path folder;

    @Before
    public void setUp() throws IOException {
        question = new Question("2 + 2 = ?", new String[]{"3", "4", "5", "6"}, 1, "Easy");
        questions = new QuestionController(new QuestionBank(List.of(question)));
        game = new Game(TestPlayers.of(new String[]{"Dana", "Omer"},
                new String[]{"Green", "Red"}), "Easy");
        game.getPlayer(0).getPiece(0).setOnBoard(true);
        game.selectPiece(0);
        movement = new MovementController(game);
        folder = Files.createTempDirectory("ludo-junit-admin-");
    }

    @After
    public void tearDown() throws IOException {
        Files.deleteIfExists(folder.resolve("admin-auth.properties"));
        Files.deleteIfExists(folder.resolve("questions_Husky.csv"));
        Files.deleteIfExists(folder);
    }

    /** A credentials file in the temporary folder, so the real admin account is not touched. */
    private AdminCredentials createdStore() throws IOException {
        AdminCredentials store = new AdminCredentials(folder.resolve("admin-auth.properties"));
        store.create(PASSWORD.toCharArray());
        return store;
    }

    private int answerTarget(int startStep, boolean correct, String difficulty) {
        game.getSelectedPiece().setSteps(startStep);
        return movement.getAnswerMoveTarget(correct, questions.getMoveSteps(difficulty), ROUTE_SIZE);
    }

    @Test
    public void easyQuestionMovesOneStep() {
        assertEquals(1, questions.getMoveSteps("Easy"));
    }

    @Test
    public void mediumQuestionMovesTwoSteps() {
        assertEquals(2, questions.getMoveSteps("Medium"));
    }

    @Test
    public void hardQuestionMovesThreeSteps() {
        assertEquals(3, questions.getMoveSteps("Hard"));
    }

    @Test
    public void difficultyIgnoresCaseAndSpaces() {
        assertEquals(3, questions.getMoveSteps("  hARD "));
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingDifficultyIsRejected() {
        questions.getMoveSteps(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownDifficultyIsRejected() {
        questions.getMoveSteps("Expert");
    }

    @Test
    public void rightAnswerIsAccepted() {
        assertTrue(questions.isCorrectAnswer(question, 1));
    }

    @Test
    public void wrongAnswerIsNotAccepted() {
        assertFalse(questions.isCorrectAnswer(question, 2));
    }

    @Test(expected = IllegalArgumentException.class)
    public void answerWithoutQuestionIsRejected() {
        questions.isCorrectAnswer(null, 1);
    }

    @Test
    public void rightMediumAnswerMovesTwoForward() {
        assertEquals(12, answerTarget(10, true, "Medium"));
    }

    @Test
    public void wrongEasyAnswerMovesOneBack() {
        assertEquals(9, answerTarget(10, false, "Easy"));
    }

    @Test
    public void wrongHardAnswerStopsAtTheStartSquare() {
        assertEquals(0, answerTarget(1, false, "Hard"));
    }

    @Test
    public void rightAnswerPastTheRouteEndKeepsThePiece() {
        assertEquals(50, answerTarget(50, true, "Hard"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void questionMoveOfFourStepsIsRejected() {
        movement.getAnswerMoveTarget(true, 4, ROUTE_SIZE);
    }

    @Test
    public void adminLogsInWithTheRightPassword() throws IOException {
        assertTrue(QuestionManagementController.authenticateAdmin(
                createdStore(), "admin", PASSWORD.toCharArray()));
    }

    @Test
    public void wrongPasswordIsNotAccepted() throws IOException {
        assertFalse(QuestionManagementController.authenticateAdmin(
                createdStore(), "admin", "WrongPassword123".toCharArray()));
    }

    @Test
    public void upperCaseUserNameIsNotAccepted() throws IOException {
        assertFalse(QuestionManagementController.authenticateAdmin(
                createdStore(), "Admin", PASSWORD.toCharArray()));
    }

    @Test
    public void questionWithoutTextIsInvalid() {
        assertEquals("Question text cannot be empty",
                questions.validateQuestion(" ", new String[]{"1", "2", "3", "4"}, 0, "Easy"));
    }

    // SRS 3.2.9.3.3: identify the missing field and reject incomplete questions.
    private String[] validOptions() {
        return new String[]{"One", "Two", "Three", "Four"};
    }

    private void assertMissingAnswer(int index, String missingValue) {
        String[] options = validOptions();
        options[index] = missingValue;
        assertEquals("Answer " + (index + 1) + " cannot be empty",
                questions.validateQuestion("Validation question", options, 0, "easy"));
    }

    @Test
    public void missingAnswerOneIsIdentified() {
        assertMissingAnswer(0, "");
    }

    @Test
    public void missingAnswerTwoIsIdentified() {
        assertMissingAnswer(1, " ");
    }

    @Test
    public void missingAnswerThreeIsIdentified() {
        assertMissingAnswer(2, null);
    }

    @Test
    public void missingAnswerFourIsIdentified() {
        assertMissingAnswer(3, "\t");
    }

    @Test
    public void missingCorrectAnswerIsIdentified() {
        assertEquals("Correct answer is required",
                questions.validateQuestion("Validation question", validOptions(), -1, "easy"));
    }

    @Test
    public void missingQuestionDifficultyIsIdentified() {
        assertEquals("Question difficulty cannot be empty",
                questions.validateQuestion("Validation question", validOptions(), 0, " "));
    }

    @Test
    public void completeQuestionPassesValidation() {
        assertEquals("", questions.validateQuestion("Validation question", validOptions(), 0, "easy"));
    }

    @Test
    public void incompleteQuestionIsNotAddedOrUpdated() throws IOException {
        Path csv = folder.resolve("questions_Husky.csv");
        Files.copy(Model.QuestionRepository.getProjectCsvPath(), csv);
        QuestionController admin = new QuestionController(csv, createdStore());
        byte[] before = Files.readAllBytes(csv);
        int id = Integer.parseInt(admin.getQuestionRows().get(0)[QuestionController.ROW_ID]);
        String[] options = validOptions();
        options[1] = "";
        assertEquals("Answer 2 cannot be empty", assertThrows(IllegalArgumentException.class,
                () -> admin.saveQuestion(null, "Validation question", options, 0, "easy", "", "", ""))
                .getMessage());
        assertArrayEquals(before, Files.readAllBytes(csv));
        assertEquals("Answer 2 cannot be empty", assertThrows(IllegalArgumentException.class,
                () -> admin.saveQuestion(id, "Validation question", options, 0, "easy", "", "", ""))
                .getMessage());
        assertArrayEquals(before, Files.readAllBytes(csv));
    }

}
