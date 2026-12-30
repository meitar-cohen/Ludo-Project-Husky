import Controller.TutorialController;
import Enums.PieceState;
import Enums.TutorialLesson;
import Model.TutorialSnapshot;
import Model.TutorialSnapshot.Action;
import Model.TutorialSnapshot.Outcome;
import org.junit.Test;

import static org.junit.Assert.*;

/** Deterministic practice scenarios use the same turn and movement controllers as the game. */
public class TutorialControllerTest {

    private TutorialController castleLesson() {
        TutorialController tutorial = new TutorialController();
        assertTrue(tutorial.roll());
        assertTrue(tutorial.next());
        return tutorial;
    }

    private TutorialController movementLesson() {
        TutorialController tutorial = castleLesson();
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0, 0));
        assertTrue(tutorial.next());
        return tutorial;
    }

    private TutorialController sixesLesson() {
        TutorialController tutorial = movementLesson();
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0, 0));
        assertTrue(tutorial.next());
        return tutorial;
    }

    @Test
    public void initialRollWithoutSixPassesTurn() {
        TutorialController tutorial = new TutorialController();
        assertTrue(tutorial.roll());
        TutorialSnapshot state = tutorial.snapshot();
        assertEquals(4, state.stepDie());
        assertEquals(Outcome.NEED_SIX, state.outcome());
        assertEquals(1, state.currentPlayer());
        assertEquals(Action.CONTINUE, state.action());
        assertTrue(state.pawns().stream().allMatch(p -> p.state() == PieceState.CASTLE));
    }

    @Test
    public void nextCannotSkipRequiredAction() {
        TutorialController tutorial = new TutorialController();
        TutorialSnapshot before = tutorial.snapshot();
        assertFalse(tutorial.next());
        assertFalse(tutorial.previous());
        assertFalse(tutorial.selectPawn(0, 0));
        assertEquals(before, tutorial.snapshot());
    }

    @Test
    public void sixEnablesHighlightedCastlePawn() {
        TutorialController tutorial = castleLesson();
        assertTrue(tutorial.roll());
        TutorialSnapshot state = tutorial.snapshot();
        assertEquals(TutorialLesson.LEAVE_CASTLE, state.lesson());
        assertEquals(6, state.stepDie());
        assertEquals(0, state.eligiblePawn());
        assertEquals(Action.SELECT_PAWN, state.action());
        assertTrue(tutorial.selectPawn(0, 0));
        assertEquals(PieceState.BOARD, tutorial.snapshot().pawns().get(0).state());
        assertEquals(0, tutorial.snapshot().pawns().get(0).step());
        assertEquals(0, tutorial.snapshot().currentPlayer());
        assertEquals(Outcome.EXTRA_ROLL, tutorial.snapshot().outcome());
    }

    @Test
    public void wrongPawnAndRepeatedRollAreIgnored() {
        TutorialController tutorial = castleLesson();
        assertTrue(tutorial.roll());
        TutorialSnapshot before = tutorial.snapshot();
        assertFalse(tutorial.selectPawn(1, 0));
        assertFalse(tutorial.selectPawn(0, 1));
        assertFalse(tutorial.selectPawn(0, -1));
        assertFalse(tutorial.roll());
        assertFalse(tutorial.next());
        assertEquals(before, tutorial.snapshot());
    }

    @Test
    public void movementUsesActualRolledDistance() {
        TutorialController tutorial = movementLesson();
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0, 0));
        TutorialSnapshot state = tutorial.snapshot();
        assertEquals(4, state.pawns().get(0).step());
        assertEquals(1, state.currentPlayer());
        assertEquals(Outcome.MOVE_COMPLETE, state.outcome());
    }

    @Test
    public void thirdSixCancelsOnlyThirdRollAndPassesTurn() {
        TutorialController tutorial = sixesLesson();
        for (int i = 1; i <= 2; i++) {
            assertTrue(tutorial.roll());
            assertTrue(tutorial.selectPawn(0, 0));
            assertEquals(6 * i, tutorial.snapshot().pawns().get(0).step());
            assertEquals(i, tutorial.snapshot().consecutiveSixes());
            assertEquals(Action.ROLL, tutorial.snapshot().action());
            assertEquals(0, tutorial.snapshot().currentPlayer());
        }
        assertTrue(tutorial.roll());
        TutorialSnapshot cancelled = tutorial.snapshot();
        assertEquals(12, cancelled.pawns().get(0).step());
        assertEquals(1, cancelled.currentPlayer());
        assertEquals(0, cancelled.consecutiveSixes());
        assertEquals(Outcome.THIRD_SIX_CANCELLED, cancelled.outcome());
        assertFalse(tutorial.roll());
        assertFalse(tutorial.selectPawn(0, 0));
        assertEquals(cancelled, tutorial.snapshot());
    }

    @Test
    public void retryRestoresOriginalScenario() {
        TutorialController tutorial = sixesLesson();
        TutorialSnapshot original = tutorial.snapshot();
        tutorial.roll();
        tutorial.selectPawn(0, 0);
        tutorial.retry();
        assertEquals(original, tutorial.snapshot());
    }

    @Test
    public void previousResetsLessonRatherThanUsingStaleState() {
        TutorialController tutorial = movementLesson();
        assertTrue(tutorial.previous());
        assertEquals(castleLesson().snapshot(), tutorial.snapshot());
    }

    @Test
    public void completedLastLessonCannotAdvanceTwice() {
        TutorialController tutorial = sixesLesson();
        tutorial.roll();
        tutorial.selectPawn(0, 0);
        tutorial.roll();
        tutorial.selectPawn(0, 0);
        tutorial.roll();
        assertTrue(tutorial.next());
        assertEquals(Action.FINISHED, tutorial.snapshot().action());
        assertFalse(tutorial.next());
        assertFalse(tutorial.roll());
    }

    @Test
    public void practiceSessionsAreIndependentAndStateIsReadOnly() {
        TutorialController a = new TutorialController();
        TutorialController b = new TutorialController();
        TutorialSnapshot initial = b.snapshot();
        a.roll();
        a.next();
        assertEquals(initial, b.snapshot());
        assertThrows(UnsupportedOperationException.class, () -> initial.pawns().clear());
    }
}
