import Controller.TutorialController;
import Controller.TutorialSnapshot;
import Controller.TutorialSnapshot.Action;
import Controller.TutorialSnapshot.Outcome;
import Enums.PieceState;
import Enums.SurpriseEventType;
import Enums.TutorialLesson;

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
            completeExercise(tutorial);
            assertTrue(tutorial.next());
        }
        return tutorial;
    }

    private void completeExercise(TutorialController tutorial) {
        for(int i=0;i<12 && tutorial.snapshot().action()!=Action.CONTINUE;i++) {
            assertTrue(switch(tutorial.snapshot().action()) {
                case ROLL -> tutorial.roll();
                case SELECT_PAWN -> tutorial.selectPawn(0,tutorial.snapshot().eligiblePawn());
                case ANSWER_QUESTION -> tutorial.answerQuestion(0);
                case REVEAL_SURPRISE -> tutorial.revealSurprise();
                case SELECT_OPPONENT -> tutorial.chooseOpponentPawn(1,0);
                case ROLL_OPPONENT_DIE -> tutorial.rollOpponentDie();
                case PLAY_PARTNER_TURN -> tutorial.playPartnerTurn();
                default -> false;
            });
        }
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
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

    private TutorialController landedOnSurprise(TutorialLesson lesson) {
        TutorialController tutorial=advanced(lesson);
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(Action.REVEAL_SURPRISE,tutorial.snapshot().action());
        assertEquals(5,tutorial.snapshot().pawns().get(0).step());
        assertNull(tutorial.snapshot().revealedSurprise());
        return tutorial;
    }

    @Test public void surpriseFinishMovesPawnToGoalAndPassesTurn() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_FINISH);
        assertTrue(tutorial.revealSurprise());
        assertEquals(SurpriseEventType.GO_TO_FINISH,tutorial.snapshot().revealedSurprise());
        assertEquals(PieceState.FINISHED,tutorial.snapshot().pawns().get(0).state());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
    }

    @Test public void surpriseReturnsOnlyActivePawnToCastle() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_CASTLE);
        assertTrue(tutorial.revealSurprise());
        assertEquals(PieceState.CASTLE,tutorial.snapshot().pawns().get(0).state());
        assertEquals(0,tutorial.snapshot().pawns().get(0).step());
        assertEquals(Outcome.SURPRISE_RESULT,tutorial.snapshot().outcome());
        assertEquals(1,tutorial.snapshot().currentPlayer());
    }

    @Test public void surpriseMovesActivePawnBackExactlyThree() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_BACK_THREE);
        assertTrue(tutorial.revealSurprise());
        assertEquals(2,tutorial.snapshot().pawns().get(0).step());
        assertEquals(PieceState.BOARD,tutorial.snapshot().pawns().get(0).state());
        assertEquals(1,tutorial.snapshot().currentPlayer());
    }

    @Test public void opponentSurpriseRequiresEligiblePawnAndNormalDie() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_OPPONENT);
        assertTrue(tutorial.revealSurprise());
        TutorialSnapshot before=tutorial.snapshot();
        assertEquals(java.util.List.of(0,1),before.opponentChoices());
        assertThrows(UnsupportedOperationException.class,()->before.opponentChoices().clear());
        assertFalse(tutorial.chooseOpponentPawn(0,0));
        assertFalse(tutorial.chooseOpponentPawn(1,2));
        assertFalse(tutorial.chooseOpponentPawn(1,-1));
        assertFalse(tutorial.rollOpponentDie());
        assertFalse(tutorial.next());
        assertEquals(before,tutorial.snapshot());
        assertTrue(tutorial.chooseOpponentPawn(1,1));
        assertEquals(Action.ROLL_OPPONENT_DIE,tutorial.snapshot().action());
        assertFalse(tutorial.chooseOpponentPawn(1,0));
        assertTrue(tutorial.rollOpponentDie());
        assertEquals(5,tutorial.snapshot().opponentDie());
        assertEquals(8,tutorial.snapshot().pawns().get(4).step());
        assertEquals(9,tutorial.snapshot().pawns().get(5).step());
        assertEquals(5,tutorial.snapshot().pawns().get(0).step());
        assertFalse(tutorial.rollOpponentDie());
    }

    @Test public void otherOpponentPawnCanBeChosenIndependently() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_OPPONENT);
        assertTrue(tutorial.revealSurprise());
        assertTrue(tutorial.chooseOpponentPawn(1,0));
        assertTrue(tutorial.rollOpponentDie());
        assertEquals(5,tutorial.snapshot().pawns().get(4).step());
        assertEquals(12,tutorial.snapshot().pawns().get(5).step());
        assertEquals(1,tutorial.snapshot().currentPlayer());
    }

    @Test public void skipSurpriseConsumesExactlyOneTurnAndThenReturnsControl() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_SKIP);
        assertTrue(tutorial.revealSurprise());
        assertTrue(tutorial.snapshot().skipPending());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertEquals(Action.PLAY_PARTNER_TURN,tutorial.snapshot().action());
        assertFalse(tutorial.next());
        assertTrue(tutorial.playPartnerTurn());
        assertFalse(tutorial.snapshot().skipPending());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertEquals(Action.PLAY_PARTNER_TURN,tutorial.snapshot().action());
        assertFalse(tutorial.next());
        assertTrue(tutorial.playPartnerTurn());
        assertEquals(0,tutorial.snapshot().currentPlayer());
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
        assertFalse(tutorial.playPartnerTurn());
    }

    @Test public void ultraBoostGrantsImmediateExtraRollAndIsConsumedByIt() {
        TutorialController tutorial=landedOnSurprise(TutorialLesson.SURPRISE_ULTRABOOST);
        assertTrue(tutorial.revealSurprise());
        assertTrue(tutorial.snapshot().ultraBoostPending());
        assertEquals(0,tutorial.snapshot().currentPlayer());
        assertEquals(Action.ROLL,tutorial.snapshot().action());
        assertFalse(tutorial.next());
        assertTrue(tutorial.roll());
        assertFalse(tutorial.snapshot().ultraBoostPending());
        assertTrue(tutorial.snapshot().ultraBoostUsed());
        assertEquals(5,tutorial.snapshot().boostDie());
        assertEquals(8,tutorial.snapshot().rolledSteps());
        assertEquals(13,tutorial.snapshot().destinationStep());
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(13,tutorial.snapshot().pawns().get(0).step());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertEquals(Outcome.ULTRABOOST_COMPLETE,tutorial.snapshot().outcome());
        assertFalse(tutorial.roll());
    }

    @Test public void surpriseCannotBeRevealedBeforeLandingOrTwice() {
        TutorialController tutorial=advanced(TutorialLesson.SURPRISE_FINISH);
        assertFalse(tutorial.revealSurprise());
        assertTrue(tutorial.roll());
        assertFalse(tutorial.revealSurprise());
        assertTrue(tutorial.selectPawn(0,0));
        TutorialSnapshot landed=tutorial.snapshot();
        assertFalse(tutorial.next());
        assertFalse(tutorial.roll());
        assertFalse(tutorial.answerQuestion(0));
        assertFalse(tutorial.playPartnerTurn());
        assertEquals(landed,tutorial.snapshot());
        assertTrue(tutorial.revealSurprise());
        TutorialSnapshot completed=tutorial.snapshot();
        assertFalse(tutorial.revealSurprise());
        assertEquals(completed,tutorial.snapshot());
    }

    @Test public void retryClearsPendingSurpriseTurnEffects() {
        for(TutorialLesson lesson:new TutorialLesson[]{TutorialLesson.SURPRISE_SKIP,TutorialLesson.SURPRISE_ULTRABOOST}) {
            TutorialController tutorial=landedOnSurprise(lesson);
            assertTrue(tutorial.revealSurprise());
            tutorial.retry();
            assertEquals(advanced(lesson).snapshot(),tutorial.snapshot());
        }
    }

    @Test public void tutorialIncludesEachProductionSurpriseExactlyOnce() {
        java.util.EnumSet<SurpriseEventType> covered=java.util.EnumSet.noneOf(SurpriseEventType.class);
        for(TutorialLesson lesson:TutorialLesson.values()) {
            if(lesson.hasSurprise()) assertTrue(covered.add(lesson.surpriseType()));
        }
        assertEquals(java.util.EnumSet.allOf(SurpriseEventType.class),covered);
    }

    @Test public void completedLastLessonCannotAdvanceTwice() {
        TutorialController tutorial=advanced(TutorialLesson.HOME_EXACT_FINISH);
        completeExercise(tutorial);
        assertTrue(tutorial.next());
        assertEquals(Action.FINISHED,tutorial.snapshot().action());
        assertFalse(tutorial.next());
        assertFalse(tutorial.roll());
    }

    private TutorialSnapshot.Cell cell(java.awt.Point point){
        return new TutorialSnapshot.Cell(point.x,point.y);
    }

    @Test public void mediumArrowUsesRemainingStepsOnInnerRoute(){
        TutorialController tutorial=advanced(TutorialLesson.MEDIUM_ARROW);
        assertTrue(tutorial.roll());
        var s=tutorial.snapshot();
        assertEquals(4,s.rolledSteps());
        assertEquals(2,s.destinationStep());
        assertEquals(5,s.movePreview().size());
        assertEquals(cell(Controller.BoardGeometry.innerPath(1).get(40)),s.movePreview().get(4));
        assertTrue(tutorial.selectPawn(0,0));
        assertEquals(Outcome.ARROW_CROSSED,tutorial.snapshot().outcome());
        assertEquals(2,tutorial.snapshot().pawns().get(0).step());
        assertEquals(cell(Controller.BoardGeometry.innerPath(1).get(40)),tutorial.snapshot().pawns().get(0).cell());
        assertEquals(1,tutorial.snapshot().currentPlayer());
    }

    @Test public void hardOuterArrowEntersMiddleRoute(){
        TutorialController tutorial=advanced(TutorialLesson.HARD_OUTER_ARROW);
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,0));
        var s=tutorial.snapshot();
        assertEquals(Outcome.ARROW_CROSSED,s.outcome());
        assertEquals(2,s.pawns().get(0).step());
        assertEquals(cell(Controller.BoardGeometry.ringPath(19,1).get(44)),s.pawns().get(0).cell());
    }

    @Test public void hardMiddleArrowEntersInnerRoute(){
        TutorialController tutorial=advanced(TutorialLesson.HARD_MIDDLE_ARROW);
        assertEquals(61,tutorial.snapshot().pawns().get(0).step());
        assertTrue(tutorial.roll());
        assertTrue(tutorial.selectPawn(0,0));
        var s=tutorial.snapshot();
        assertEquals(Outcome.ARROW_CROSSED,s.outcome());
        assertEquals(2,s.pawns().get(0).step());
        assertEquals(cell(Controller.BoardGeometry.innerPath(2).get(40)),s.pawns().get(0).cell());
    }

    @Test public void innerRouteEntersPrivateHomePath(){
        TutorialController tutorial=advanced(TutorialLesson.ENTER_HOME);
        assertTrue(tutorial.roll());
        assertEquals(new TutorialSnapshot.Cell(8,13),tutorial.snapshot().movePreview().get(2));
        assertTrue(tutorial.selectPawn(0,0));
        TutorialSnapshot s=tutorial.snapshot();
        assertEquals(Outcome.HOME_ENTERED,s.outcome());
        assertEquals(PieceState.HOME_PATH,s.pawns().get(0).state());
        assertEquals(1,s.pawns().get(0).step());
        assertEquals(new TutorialSnapshot.Cell(8,13),s.pawns().get(0).cell());
    }

    @Test public void excessiveHomeRollLeavesPawnUnchanged(){
        TutorialController tutorial=advanced(TutorialLesson.HOME_OVERSHOOT);
        var pawn=tutorial.snapshot().pawns().get(0);
        assertTrue(tutorial.roll());
        assertEquals(Outcome.HOME_TOO_FAR,tutorial.snapshot().outcome());
        assertEquals(pawn,tutorial.snapshot().pawns().get(0));
        assertEquals(Action.CONTINUE,tutorial.snapshot().action());
        assertEquals(1,tutorial.snapshot().currentPlayer());
        assertFalse(tutorial.selectPawn(0,0));
    }

    @Test public void exactHomeRollIgnoresBoostAndCompletesGame(){
        TutorialController tutorial=advanced(TutorialLesson.HOME_EXACT_FINISH);
        assertEquals(3,tutorial.snapshot().pawns().stream().filter(p->p.player()==0 && p.state()==PieceState.FINISHED).count());
        assertTrue(tutorial.roll());
        assertEquals(2,tutorial.snapshot().stepDie());
        assertEquals(1,tutorial.snapshot().boostDie());
        assertEquals(0,tutorial.snapshot().rolledSteps());
        assertEquals(Action.SELECT_PAWN,tutorial.snapshot().action());
        assertEquals(new TutorialSnapshot.Cell(8,8),tutorial.snapshot().movePreview().get(1));
        assertTrue(tutorial.selectPawn(0,0));
        var s=tutorial.snapshot();
        assertEquals(Outcome.GOAL_REACHED,s.outcome());
        assertEquals(PieceState.FINISHED,s.pawns().get(0).state());
        assertEquals(4,s.pawns().stream().filter(p->p.player()==0 && p.state()==PieceState.FINISHED).count());
        assertTrue(s.gameComplete());
    }

    @Test public void retryRestoresRingAndHomeScenarioWithoutPreview(){
        for(TutorialLesson lesson:new TutorialLesson[]{TutorialLesson.HARD_MIDDLE_ARROW,TutorialLesson.HOME_EXACT_FINISH}){
            TutorialController tutorial=advanced(lesson);
            var original=tutorial.snapshot();
            assertTrue(tutorial.roll());
            assertFalse(tutorial.snapshot().movePreview().isEmpty());
            assertThrows(UnsupportedOperationException.class,()->tutorial.snapshot().movePreview().clear());
            assertTrue(tutorial.selectPawn(0,0));
            tutorial.retry();
            assertEquals(original,tutorial.snapshot());
        }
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
