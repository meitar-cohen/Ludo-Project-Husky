import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import Controller.GameController;
import Controller.MovementController;
import Controller.TurnController;
import Model.Game;
import Model.Piece;

/**
 * JUnit tests of the turn and the board: the third six in a row, the stop before a Double Block
 * and the validation of the players' names and colors.
 * Developer: Daniel (SRS 3.2.1.3.2, 3.2.3.3.5, 3.2.5.3.3 - 3.2.5.3.4).
 */
public class TurnControllerTest {
    private static final int GREEN = 0;
    private static final int RED = 1;

    private Game game;
    private TurnController turns;
    private GameController board;

    @Before
    public void setUp() {
        game = new Game(TestPlayers.of(new String[]{"Dana", "Omer"},
                new String[]{"Green", "Red"}), "Easy");
        MovementController movement = new MovementController(game);
        turns = new TurnController(game, movement);
        board = TestPlayers.controllerFor(game, movement);
    }

    private void place(int player, int piece, int steps) {
        Piece model = game.getPlayer(player).getPiece(piece);
        model.setOnBoard(true);
        model.setSteps(steps);
        game.setPiecesInCastle(player, game.getPiecesInCastle(player) - 1);
    }

    // Easy board: Green step 10 is the same square as Red step 23 (Green starts at 0, Red at 39).
    private void greenBlockOnRedStep23() {
        place(GREEN, 0, 10);
        place(GREEN, 1, 10);
    }

    @Test
    public void rollThatIsNotSixResetsTheCount() {
        game.setConsecutiveSixes(2);
        assertFalse(turns.registerRollAndCheckThirdSix(4));
        assertEquals(0, game.getConsecutiveSixes());
        assertEquals(4, game.getLastStepDie());
    }

    @Test
    public void firstSixIsCounted() {
        assertFalse(turns.registerRollAndCheckThirdSix(6));
        assertEquals(1, game.getConsecutiveSixes());
    }

    @Test
    public void secondSixIsNotYetAPenalty() {
        turns.registerRollAndCheckThirdSix(6);
        assertFalse(turns.registerRollAndCheckThirdSix(6));
        assertEquals(2, game.getConsecutiveSixes());
    }

    @Test
    public void thirdSixInARowEndsTheTurn() {
        turns.registerRollAndCheckThirdSix(6);
        turns.registerRollAndCheckThirdSix(6);
        assertTrue(turns.registerRollAndCheckThirdSix(6));
        assertEquals(0, game.getConsecutiveSixes());
    }

    @Test
    public void sixesThatAreNotInARowAreNotAPenalty() {
        turns.registerRollAndCheckThirdSix(6);
        turns.registerRollAndCheckThirdSix(6);
        turns.registerRollAndCheckThirdSix(5);
        assertFalse(turns.registerRollAndCheckThirdSix(6));
        assertEquals(1, game.getConsecutiveSixes());
    }

    @Test
    public void ultraBoostRollIsNotCountedAsSix() {
        turns.requestSurpriseExtraTurn();
        turns.grantExtraTurn();
        game.setConsecutiveSixes(2);
        assertFalse(turns.registerRollAndCheckThirdSix(6));
        assertEquals(0, game.getConsecutiveSixes());
    }

    @Test
    public void forwardMoveStopsBeforeTheBlock() {
        greenBlockOnRedStep23();
        place(RED, 0, 20);
        assertEquals(22, board.getStepsBeforeBlock(RED, 0, 20, 25));
    }

    @Test
    public void forwardMoveCannotEndOnTheBlock() {
        greenBlockOnRedStep23();
        place(RED, 0, 20);
        assertEquals(22, board.getStepsBeforeBlock(RED, 0, 20, 23));
    }

    @Test
    public void moveWithoutABlockIsFree() {
        place(GREEN, 0, 10);
        place(RED, 0, 20);
        assertEquals(25, board.getStepsBeforeBlock(RED, 0, 20, 25));
    }

    @Test
    public void ownerIsNotStoppedByItsOwnBlock() {
        greenBlockOnRedStep23();
        place(GREEN, 2, 5);
        assertEquals(14, board.getStepsBeforeBlock(GREEN, 2, 5, 14));
    }

    @Test
    public void backwardMoveStopsAfterTheBlock() {
        greenBlockOnRedStep23();
        place(RED, 0, 26);
        assertEquals(24, board.getStepsBeforeBlock(RED, 0, 26, 21));
    }

    @Test
    public void moveOfZeroStepsStaysInPlace() {
        greenBlockOnRedStep23();
        place(RED, 0, 20);
        assertEquals(20, board.getStepsBeforeBlock(RED, 0, 20, 20));
    }

    @Test
    public void homePathHasNoBlock() {
        greenBlockOnRedStep23();
        place(RED, 0, 3);
        game.getPlayer(RED).getPiece(0).setInHomePath(true);
        assertEquals(5, board.getStepsBeforeBlock(RED, 0, 3, 5));
    }

    @Test
    public void validPlayersAreAccepted() {
        assertNull(GameController.validatePlayers(
                new String[]{"Dana", "Omer"}, new String[]{"Green", "Red"}));
    }

    @Test
    public void emptyNameIsRejected() {
        assertEquals("Enter a name for player 2.", GameController.validatePlayers(
                new String[]{"Dana", "  "}, new String[]{"Green", "Red"}));
    }

    @Test
    public void nameWithoutALetterIsRejected() {
        assertEquals("Player 1's name must contain at least one letter.",
                GameController.validatePlayers(
                        new String[]{"123", "Omer"}, new String[]{"Green", "Red"}));
    }

    @Test
    public void sameNameInAnotherCaseIsRejected() {
        assertEquals("Each player must have a different name.", GameController.validatePlayers(
                new String[]{"Dana", "dana"}, new String[]{"Green", "Red"}));
    }

    @Test
    public void sameColorIsRejected() {
        assertEquals("Each player must have a different color.", GameController.validatePlayers(
                new String[]{"Dana", "Omer"}, new String[]{"Green", "Green"}));
    }

    @Test
    public void missingPlayersAreRejected() {
        assertEquals("Players must be provided.", GameController.validatePlayers(null, null));
    }
}
