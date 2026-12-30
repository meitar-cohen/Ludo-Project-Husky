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
            if(tutorial.snapshot().action()==Action.SELECT_PAWN)
                assertTrue(tutorial.selectPawn(0,tutorial.snapshot().eligiblePawn()));
            if(tutorial.snapshot().action()==Action.ANSWER_QUESTION)
                assertTrue(tutorial.answerQuestion(0));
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

    @Test public void mediumBoostMultipliesStepDieByBoostMinusOne() {
        TutorialController tutorial=advanced(TutorialLesson.MEDIUM_BOOST);
        assertTrue(tutorial.roll());
        assertEquals(3,tutorial.snapshot().stepDie());
        assertEquals(3,tutorial.snapshot().boostDie());
        assertEquals(6,tutorial.snapshot().rolledSteps());
        assertEquals(7,tutorial.snapshot().destinationStep());
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(7,tutorial.snapshot().pawns().get(0).step());
        assertEquals(1,tutorial.snapshot().currentPlayer());
    }

    @Test public void hardBoostAllowsValuesAboveThree() {
        TutorialController tutorial=advanced(TutorialLesson.HARD_BOOST);
        assertTrue(tutorial.roll());
        assertEquals(5,tutorial.snapshot().boostDie());
        assertEquals(12,tutorial.snapshot().rolledSteps());
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(13,tutorial.snapshot().pawns().get(0).step());
    }

    @Test public void boostOnePassesTurnWithoutMoving() {
        TutorialController tutorial=advanced(TutorialLesson.ZERO_BOOST);
        assertTrue(tutorial.roll());
        assertEquals(1,tutorial.snapshot().boostDie());
        assertEquals(0,tutorial.snapshot().rolledSteps());
        assertEquals(1,tutorial.snapshot().pawns().get(0).step());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertEquals(Outcome.ZERO_BOOST,tutorial.snapshot().outcome());
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
    }

    private TutorialController questionLesson(TutorialLesson lesson) {
        TutorialController tutorial=advanced(lesson);
        assertNull(tutorial.snapshot().question());
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(Action.ANSWER_QUESTION,tutorial.snapshot().action());
        assertEquals(5,tutorial.snapshot().pawns().get(0).step());
        assertEquals(lesson.questionDifficulty(),tutorial.snapshot().question().difficulty());
        return tutorial;
    }

    private void checkQuestionMovement(TutorialLesson lesson,int rightAnswer,int distance) {
        TutorialController correct=questionLesson(lesson);
        assertTrue(correct.answerQuestion(rightAnswer));
        assertEquals(Outcome.QUESTION_CORRECT,correct.snapshot().outcome());
        assertEquals(5+distance,correct.snapshot().pawns().get(0).step());
        assertEquals(1,correct.snapshot().currentPlayer());
        assertNull(correct.snapshot().question());
        TutorialController wrong=questionLesson(lesson);
        assertTrue(wrong.answerQuestion(0));
        assertEquals(Outcome.QUESTION_WRONG,wrong.snapshot().outcome());
        assertEquals(5-distance,wrong.snapshot().pawns().get(0).step());
        assertEquals(1,wrong.snapshot().currentPlayer());
        assertEquals(Action.CONTINUE,wrong.snapshot().action());
    }

    @Test public void easyQuestionMovesOneSquareEitherWay() {
        checkQuestionMovement(TutorialLesson.QUESTION_EASY,2,1);
    }

    @Test public void mediumQuestionMovesTwoSquaresEitherWay() {
        checkQuestionMovement(TutorialLesson.QUESTION_MEDIUM,1,2);
    }

    @Test public void hardQuestionMovesThreeSquaresEitherWay() {
        checkQuestionMovement(TutorialLesson.QUESTION_HARD,2,3);
    }

    @Test public void questionRejectsOutOfOrderActionsAndInvalidAnswerIndices() {
        TutorialController tutorial=advanced(TutorialLesson.QUESTION_EASY);
        assertFalse(tutorial.answerQuestion(0));
        assertTrue(tutorial.roll());
        assertFalse(tutorial.answerQuestion(0));
        assertTrue(tutorial.selectPawn(0,0));
        TutorialSnapshot before=tutorial.snapshot();
        assertFalse(tutorial.next());
        assertFalse(tutorial.roll());
        assertFalse(tutorial.selectPawn(0,0));
        assertFalse(tutorial.answerQuestion(-1));
        assertFalse(tutorial.answerQuestion(4));
        assertEquals(before,tutorial.snapshot());
        assertThrows(UnsupportedOperationException.class,()->before.question().options().clear());
        assertTrue(tutorial.answerQuestion(2));
        assertFalse(tutorial.answerQuestion(2));
    }

    @Test public void questionRetryRestoresBoardAndHidesAnswer() {
        TutorialController tutorial=questionLesson(TutorialLesson.QUESTION_HARD);
        assertTrue(tutorial.answerQuestion(2));
        tutorial.retry();
        assertEquals(advanced(TutorialLesson.QUESTION_HARD).snapshot(),tutorial.snapshot());
    }

    @Test public void completedLastLessonCannotAdvanceTwice() {
        TutorialController tutorial=advanced(TutorialLesson.QUESTION_HARD);
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,0));
        assertTrue(tutorial.answerQuestion(2));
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
