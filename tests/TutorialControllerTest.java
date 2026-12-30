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

    private TutorialController advanced(TutorialLesson lesson) {
        TutorialController tutorial=sixesLesson();
        for(int i=0;i<2;i++) {
            assertTrue(tutorial.roll());
            assertTrue(tutorial.selectPawn(0,0));
        }
        assertTrue(tutorial.roll());
        assertTrue(tutorial.next());
        while(tutorial.snapshot().lesson()!=lesson) {
            assertTrue(tutorial.roll());
            assertTrue(tutorial.selectPawn(0,tutorial.snapshot().eligiblePawn()));
            assertTrue(tutorial.next());
        }
        return tutorial;
    }

    private TutorialSnapshot playAdvanced(TutorialLesson lesson) {
        TutorialController tutorial=advanced(lesson);
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,tutorial.snapshot().eligiblePawn()));
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        return tutorial.snapshot();
    }

    @Test public void landingOnRegularSquareCapturesBlue() {
        TutorialSnapshot result=playAdvanced(TutorialLesson.CAPTURE);
        assertEquals(Outcome.CAPTURED,result.outcome());
        assertEquals(5,result.pawns().get(0).step());
        assertEquals(PieceState.CASTLE,result.pawns().get(4).state());
        assertEquals(0,result.pawns().get(4).step());
    }

    @Test public void starProtectsOpponent() {
        TutorialSnapshot result=playAdvanced(TutorialLesson.STAR_PROTECTION);
        assertEquals(Outcome.PROTECTED,result.outcome());
        assertEquals(8,result.pawns().get(0).step());
        assertEquals(PieceState.BOARD,result.pawns().get(4).state());
        assertEquals(21,result.pawns().get(4).step());
    }

    @Test public void arrowProtectsMatchingColor() {
        TutorialSnapshot result=playAdvanced(TutorialLesson.OWN_ARROW_PROTECTION);
        assertEquals(Outcome.PROTECTED,result.outcome());
        assertEquals(37,result.pawns().get(0).step());
        assertEquals(50,result.pawns().get(4).step());
        assertEquals(PieceState.BOARD,result.pawns().get(4).state());
    }

    @Test public void arrowOfThirdColorDoesNotPreventCapture() {
        TutorialSnapshot result=playAdvanced(TutorialLesson.OTHER_ARROW_CAPTURE);
        assertEquals(Outcome.CAPTURED,result.outcome());
        assertEquals(11,result.pawns().get(0).step());
        assertEquals(PieceState.CASTLE,result.pawns().get(4).state());
    }

    @Test public void doubleBlockLimitsMovementAndPreview() {
        TutorialController tutorial=advanced(TutorialLesson.DOUBLE_BLOCK);
        assertTrue(tutorial.roll());
        assertEquals(2,tutorial.snapshot().destinationStep());
        assertTrue(tutorial.selectPawn(0,0));
        TutorialSnapshot result=tutorial.snapshot();
        assertEquals(Outcome.BLOCK_STOP,result.outcome());
        assertEquals(2,result.pawns().get(0).step());
        assertEquals(16,result.pawns().get(4).step());
        assertEquals(16,result.pawns().get(5).step());
        assertEquals(PieceState.BOARD,result.pawns().get(4).state());
        assertEquals(PieceState.BOARD,result.pawns().get(5).state());
    }

    @Test public void freePawnMustBeChosenInsteadOfBlockedPawn() {
        TutorialController tutorial=advanced(TutorialLesson.BLOCK_CHOOSE_ANOTHER);
        assertTrue(tutorial.roll());
        TutorialSnapshot before=tutorial.snapshot();
        assertEquals(1,before.eligiblePawn());
        assertFalse(tutorial.selectPawn(0,0));
        assertEquals(before,tutorial.snapshot());
        assertTrue(tutorial.selectPawn(0,1));
        assertEquals(1,tutorial.snapshot().pawns().get(0).step());
        assertEquals(19,tutorial.snapshot().pawns().get(1).step());
    }

    @Test public void retryRestoresCapturedOpponent() {
        TutorialController tutorial=advanced(TutorialLesson.CAPTURE);
        TutorialSnapshot before=tutorial.snapshot();
        tutorial.roll();tutorial.selectPawn(0,0);
        tutorial.retry();
        assertEquals(before,tutorial.snapshot());
    }

    @Test public void completedLastLessonCannotAdvanceTwice() {
        TutorialController tutorial=advanced(TutorialLesson.BLOCK_CHOOSE_ANOTHER);
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,1));
        assertTrue(tutorial.next());
        assertEquals(Action.FINISHED,tutorial.snapshot().action());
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
