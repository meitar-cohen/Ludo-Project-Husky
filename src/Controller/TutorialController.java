package Controller;

import Enums.RollAction;
import Enums.Stage;
import Enums.SquareType;
import Enums.SurpriseEventType;
import Model.SurprisePlan;
import Model.BoardGeometry;
import Model.Square;
import Model.Question;
import Model.QuestionBank;
import Model.QuestionEvent;
import Model.QuestionEventCreator;
import java.awt.Point;
import Enums.TutorialLesson;
import Model.Game;
import Model.Piece;
import Model.Player;
import Model.TutorialSnapshot;
import Model.TutorialSnapshot.Action;
import Model.TutorialSnapshot.Outcome;
import Model.TutorialSnapshot.Pawn;

import java.util.ArrayList;
import java.util.List;

/**
 * Guides scripted, hands-on practice using the production turn and movement rules.
 * Practice owns its model in memory; it never starts or resets the GameController
 * singleton, draws from the real question CSV, or writes game history.
 */
public final class TutorialController {
    private static final int STUDENT = 0;
    private static final TutorialLesson[] LESSONS = TutorialLesson.values();

    private int index;
    private Game game;
    private MovementController movement;
    private TurnController turns;
    private Action action;
    private Outcome outcome;
    private int stepDie;
    private int eligiblePawn;
    private int destinationStep;
    private List<Point> route;
    private int boostDie;
    private int rolledSteps;
    private int eventStep;
    private QuestionEvent question;
    private String eventFeedback;
    private SurpriseController surprises;
    private SurprisePlan revealedSurprise;
    private int opponentPawn, opponentDie;
    private boolean ultraBoostUsed;


    public TutorialController() {
        loadLesson(0);
    }

    /** Every lesson starts in its own repeatable position. */
    private void loadLesson(int lessonIndex) {
        index = lessonIndex;
        TutorialLesson lesson=LESSONS[index];
        int rings=lesson.rings();
        route=rings==0?BoardGeometry.innerPath(0):BoardGeometry.ringPath(15+2*rings,0);
        game = new Game(new Player[] {
            new Player("You", "Red"), new Player("Practice partner", "Blue")
        }, rings==0?"Easy":rings==1?"Medium":"Hard");
        movement = new MovementController(game);
        turns = new TurnController(game, movement);
        surprises = new SurpriseController(game,movement,turns);
        action = Action.ROLL;
        outcome = Outcome.NONE;
        stepDie = 0;
        eligiblePawn = -1;
        destinationStep = -1;
        boostDie=0;rolledSteps=0;eventStep=-1;question=null;eventFeedback="";
        revealedSurprise=null;opponentPawn=-1;opponentDie=0;ultraBoostUsed=false;
        for (int corner = 0; corner < 4; corner++) {
            int start=corner*(route.size()/4);
            game.getBoard().putSpecialSquare(route.get(start),new Square(SquareType.START,null,corner));
            game.getBoard().putSpecialSquare(route.get((start+(rings==0?8:11))%route.size()),new Square(SquareType.STAR,null,corner));
        }
        for (int corner=0;corner<4;corner++) {
            int start=corner*(route.size()/4);
            game.getBoard().putSpecialSquare(route.get(Math.floorMod(start-(rings==0?2:7),route.size())),new Square(SquareType.ARROW,null,corner));
        }

        switch (LESSONS[index]) {
            case MOVE_PAWN, THREE_SIXES -> placePawn(STUDENT,0,0);
            case CAPTURE -> { placePawn(STUDENT,0,1); placePawn(1,0,18); }
            case STAR_PROTECTION -> { placePawn(STUDENT,0,4); placePawn(1,0,21); }
            case OWN_ARROW_PROTECTION -> { placePawn(STUDENT,0,33); placePawn(1,0,50); }
            case OTHER_ARROW_CAPTURE -> { placePawn(STUDENT,0,7); placePawn(1,0,24); }
            case DOUBLE_BLOCK, BLOCK_CHOOSE_ANOTHER -> {
                placePawn(STUDENT,0,1); placePawn(1,0,16); placePawn(1,1,16);
                if(LESSONS[index]==TutorialLesson.BLOCK_CHOOSE_ANOTHER) placePawn(STUDENT,1,15);
            }
            case MEDIUM_BOOST, HARD_BOOST, ZERO_BOOST -> placePawn(STUDENT,0,1);
            case QUESTION_EASY, QUESTION_MEDIUM, QUESTION_HARD -> {
                placePawn(STUDENT,0,1);
                eventStep=5;
                game.getBoard().putSpecialSquare(squareAt(STUDENT,eventStep),
                        new Square(SquareType.QUESTION,null,0,lesson.questionDifficulty()));
                question=practiceQuestion(lesson.questionDifficulty());
            }
            case SURPRISE_FINISH,SURPRISE_OPPONENT,SURPRISE_CASTLE,SURPRISE_BACK_THREE,SURPRISE_SKIP,SURPRISE_ULTRABOOST -> {
                placePawn(STUDENT,0,1);
                eventStep=5;
                game.getBoard().putSpecialSquare(squareAt(STUDENT,eventStep),
                        new Square(SquareType.SURPRISE,null,0));
                if(lesson==TutorialLesson.SURPRISE_OPPONENT) {
                    placePawn(1,0,8);
                    placePawn(1,1,12);
                }
            }
            default -> { /* starting with all pawns in the castle */ }
        }
    }

    private void placePawn(int player,int slot,int step) {
        Piece pawn=game.getPlayer(player).getPiece(slot);
        pawn.setOnBoard(true);
        pawn.setSteps(step);
        game.setPiecesInCastle(player,game.getPiecesInCastle(player)-1);
    }

    private static int corner(int player) { return player==0?3:2; }

    private Point squareAt(int player,int step) {
        if(step<0 || step>=route.size()) return null;
        return route.get(Math.floorMod(corner(player)*(route.size()/4)+step,route.size()));
    }

    private Point[][] boardPositions() {
        Point[][] positions=new Point[game.getPlayerCount()][Game.PIECES_PER_PLAYER];
        for(int player=0;player<positions.length;player++) {
            for(int slot=0;slot<Game.PIECES_PER_PLAYER;slot++) {
                Piece pawn=game.getPlayer(player).getPiece(slot);
                if(pawn.isOnBoard() && !pawn.isInHomePath())
                    positions[player][slot]=squareAt(player,pawn.getSteps());
            }
        }
        return positions;
    }

    private boolean protectedFor(Point position,int player) {
        Square square=game.getBoard().getSpecialSquare(position);
        return square!=null && BoardCollisionRules.protectedFor(square.getType(),
                square.getDirection(),corner(player));
    }

    private Outcome resolveLanding(int slot) {
        return resolveLanding(STUDENT,slot);
    }

    private Outcome resolveLanding(int player,int slot) {
        Point position=boardPositions()[player][slot];
        if(position==null) return Outcome.MOVE_COMPLETE;
        int opponent=1-player;
        int victim=BoardCollisionRules.singlePawnAt(boardPositions()[opponent],position);
        if(victim<0) return Outcome.MOVE_COMPLETE;
        if(protectedFor(position,player) || protectedFor(position,opponent)) return Outcome.PROTECTED;
        return movement.sendPieceToCastle(opponent,victim)?Outcome.CAPTURED:Outcome.MOVE_COMPLETE;
    }

    /** Rolls the fixed exercise die only when the instruction calls for it. */
    public boolean roll() {
        if (action != Action.ROLL) return false;

        ultraBoostUsed=turns.isUltraBoostRollPending();
        if(ultraBoostUsed) eventFeedback="UltraBoost applies to this roll only.";
        stepDie = switch (LESSONS[index]) {
            case ROLL_DICE, MOVE_PAWN, CAPTURE, STAR_PROTECTION, OWN_ARROW_PROTECTION, OTHER_ARROW_CAPTURE, DOUBLE_BLOCK, BLOCK_CHOOSE_ANOTHER -> 4;
            case LEAVE_CASTLE, THREE_SIXES -> 6;
            case MEDIUM_BOOST,HARD_BOOST,ZERO_BOOST -> 3;
            case QUESTION_EASY,QUESTION_MEDIUM,QUESTION_HARD,
                    SURPRISE_FINISH,SURPRISE_OPPONENT,SURPRISE_CASTLE,SURPRISE_BACK_THREE,SURPRISE_SKIP -> 4;
            case SURPRISE_ULTRABOOST -> ultraBoostUsed?2:4;
        };
        boostDie=switch(LESSONS[index]) {
            case MEDIUM_BOOST -> 3;
            case HARD_BOOST -> 5;
            case ZERO_BOOST -> 1;
            case QUESTION_EASY,QUESTION_MEDIUM,QUESTION_HARD,
                    SURPRISE_FINISH,SURPRISE_OPPONENT,SURPRISE_CASTLE,SURPRISE_BACK_THREE,SURPRISE_SKIP -> 2;
            case SURPRISE_ULTRABOOST -> ultraBoostUsed?5:2;
            default -> 0;
        };
        rolledSteps=turns.calculateSteps(stepDie,boostDie);

        if (turns.registerRollAndCheckThirdSix(stepDie)) {
            turns.passTurn(); // just as in GameScreen, do not apply the cancelled roll
            complete(Outcome.THIRD_SIX_CANCELLED);
            return true;
        }
        RollAction result = turns.finishRoll(stepDie, boostDie);
        if (result == RollAction.NEED_SIX) {
            turns.passTurn();
            complete(LESSONS[index]==TutorialLesson.ZERO_BOOST?Outcome.ZERO_BOOST:Outcome.NEED_SIX);
            return true;
        }

        // In the three-sixes exercise the learner explicitly practises moving
        // the highlighted on-board pawn instead of bringing another pawn out.
        if (LESSONS[index] == TutorialLesson.THREE_SIXES && result == RollAction.TAKE_OUT) {
            if (!movement.chooseBoardMoveInsteadOfTakeOut()) {
                throw new IllegalStateException("Practice pawn cannot move");
            }
            result = RollAction.MOVE;
        }
        action = Action.SELECT_PAWN;
        eligiblePawn = 0;
        if(result==RollAction.TAKE_OUT) destinationStep=0;
        else {
            // If a full rolled move is available, the live game does not allow a
            // shortened move toward an opponent's Double Block.
            for(int slot=0;slot<Game.PIECES_PER_PLAYER;slot++) {
                int candidate=movement.validatePieceMove(slot,route.size());
                if(candidate<0) continue;
                int origin=game.getPlayer(STUDENT).getPiece(slot).getSteps();
                if(BoardCollisionRules.lastFreeStep(boardPositions(),STUDENT,origin,candidate,
                        step->squareAt(STUDENT,step))==candidate) {
                    eligiblePawn=slot;
                    break;
                }
            }
            int from=game.getPlayer(STUDENT).getPiece(eligiblePawn).getSteps();
            int wanted=movement.validatePieceMove(eligiblePawn,route.size());
            destinationStep=BoardCollisionRules.lastFreeStep(boardPositions(),STUDENT,from,wanted,
                    step->squareAt(STUDENT,step));
        }
        outcome = result == RollAction.TAKE_OUT
                ? Outcome.SELECT_CASTLE_PAWN : Outcome.SELECT_BOARD_PAWN;
        return true;
    }

    /** Rejects wrong players, pawns and out-of-order input without changing the model. */
    public boolean selectPawn(int player, int slot) {
        if (action != Action.SELECT_PAWN || player != STUDENT || slot != eligiblePawn) {
            return false;
        }
        Outcome moveOutcome=Outcome.MOVE_COMPLETE;
        if (game.getStage() == Stage.TAKE_OUT) {
            if (!movement.takeOutActivePiece(slot)) return false;
        } else if (game.getStage() == Stage.MOVE) {
            int target=movement.validatePieceMove(slot,route.size());
            int from=game.getPlayer(STUDENT).getPiece(slot).getSteps();
            if(target<0) return false;
            int reachable=BoardCollisionRules.lastFreeStep(boardPositions(),STUDENT,from,target,
                    step->squareAt(STUDENT,step));
            if(reachable==from || !movement.movePiece(slot,reachable,route.size())) return false;
            moveOutcome=reachable<target?Outcome.BLOCK_STOP:resolveLanding(slot);
            if(question!=null && reachable==eventStep) {
                action=Action.ANSWER_QUESTION;
                outcome=Outcome.NONE;
                eligiblePawn=-1;destinationStep=-1;
                return true;
            }
            if(LESSONS[index].hasSurprise() && revealedSurprise==null && reachable==eventStep) {
                action=Action.REVEAL_SURPRISE;
                outcome=Outcome.NONE;
                eligiblePawn=-1;destinationStep=-1;
                return true;
            }
        } else {
            return false;
        }

        eligiblePawn = -1;
        destinationStep = -1;
        if (turns.hasExtraTurn()) {
            turns.grantExtraTurn();
            if (LESSONS[index] == TutorialLesson.THREE_SIXES) {
                action = Action.ROLL;
                outcome = Outcome.EXTRA_ROLL;
            } else {
                complete(Outcome.EXTRA_ROLL);
            }
        } else {
            turns.passTurn();
            if(ultraBoostUsed) {
                eventFeedback="Moved "+rolledSteps+" squares. UltraBoost is spent; normal Medium Boost (1–3) returns.";
                complete(Outcome.ULTRABOOST_COMPLETE);
            } else complete(moveOutcome);
        }
        return true;
    }

    /** A deterministic result teaches every strategy without altering the live game's probabilities. */
    public boolean revealSurprise() {
        if(action!=Action.REVEAL_SURPRISE) return false;
        revealedSurprise=surprises.resolveForPiece(LESSONS[index].surpriseType(),0,route.size());
        if(revealedSurprise.getType()==SurpriseEventType.MOVE_OPPONENT_BACK
                && !surprises.eligibleOpponentPieces(1).isEmpty()) {
            action=Action.SELECT_OPPONENT;
            eventFeedback="Two blue pawns can be moved.";
            return true;
        }
        return applySurprise(-1,-1,0);
    }

    public boolean chooseOpponentPawn(int player,int slot) {
        if(action!=Action.SELECT_OPPONENT || player!=1
                || !surprises.eligibleOpponentPieces(player).contains(slot)) return false;
        opponentPawn=slot;
        action=Action.ROLL_OPPONENT_DIE;
        eventFeedback="Selected: Blue pawn "+(slot+1)+".";
        return true;
    }

    public boolean rollOpponentDie() {
        if(action!=Action.ROLL_OPPONENT_DIE) return false;
        opponentDie=5;
        return applySurprise(1,opponentPawn,opponentDie);
    }

    private boolean applySurprise(int opponent,int slot,int dieValue) {
        SurpriseResolution result=surprises.apply(revealedSurprise,0,route.size(),opponent,slot,dieValue);
        eventFeedback=result.getDescription();
        if(result.hasAnimatedMovement()) resolveLanding(result.getAffectedPlayer(),result.getAffectedPiece());
        if(result.getType()==SurpriseEventType.MOVE_OPPONENT_BACK && opponent>=0) {
            eventFeedback="Rolled "+dieValue+". Round up "+dieValue+"/2: move Blue back "
                    +(result.getBeforeStep()-result.getAfterStep())+" squares.";
        }
        if(turns.hasExtraTurn()) {
            turns.grantExtraTurn();
            outcome=Outcome.ULTRABOOST_READY;
            action=Action.ROLL;
            stepDie=0;boostDie=0;rolledSteps=0;
        } else {
            turns.passTurn();
            if(result.getType()==SurpriseEventType.LOSE_NEXT_TURN) {
                action=Action.PLAY_PARTNER_TURN;
                outcome=Outcome.SURPRISE_RESULT;
                stepDie=0;boostDie=0;rolledSteps=0;
            } else complete(Outcome.SURPRISE_RESULT);
        }
        return true;
    }

    /** The partner has only castle pawns. Fixed non-six rolls let the learner observe the actual skip logic. */
    public boolean playPartnerTurn() {
        if(action!=Action.PLAY_PARTNER_TURN || game.getCurrentPlayer()!=1) return false;
        stepDie=4;boostDie=1;rolledSteps=turns.calculateSteps(stepDie,boostDie);
        turns.registerRollAndCheckThirdSix(stepDie);
        turns.finishRoll(stepDie,boostDie);
        turns.passTurn();
        if(game.getCurrentPlayer()==1) {
            eventFeedback="Blue rolled 4. Red's next turn was skipped, so Blue rolls again.";
        } else {
            eventFeedback="Blue finished its second turn. Red can play again; the penalty is used up.";
            complete(Outcome.SURPRISE_RESULT);
        }
        return true;
    }

    private static QuestionEvent practiceQuestion(String difficulty) {
        Question q=switch(difficulty) {
            case "easy" -> new Question("Which roll lets a pawn leave its castle?",
                    new String[]{"1","3","6","Any roll"},2,"easy");
            case "medium" -> new Question("Which square protects a pawn from capture?",
                    new String[]{"Regular square","Star square","Any arrow","Question square"},1,"medium");
            case "hard" -> new Question("Step die 3 and Boost 4: how many steps?",
                    new String[]{"7","12","9","3"},2,"hard");
            default -> throw new IllegalArgumentException("Unknown practice difficulty");
        };
        QuestionBank bank=new QuestionBank(List.of(q));
        return switch(difficulty) {
            case "easy" -> new QuestionEventCreator.Easy(bank).create();
            case "medium" -> new QuestionEventCreator.Medium(bank).create();
            default -> new QuestionEventCreator.Hard(bank).create();
        };
    }

    /** A real Factory Method event; either answer advances the lesson with authentic consequences. */
    public boolean answerQuestion(int option) {
        if(action!=Action.ANSWER_QUESTION || question==null || option<0 || option>=4) return false;
        boolean correct=question.isCorrectAnswer(option);
        int from=game.getPlayer(STUDENT).getPiece(0).getSteps();
        int target=movement.getAnswerMoveTarget(correct,question.getMoveSteps(),route.size());
        if(!movement.applyEventMovement(0,target,route.size())) return false;
        resolveLanding(0);
        int distance=Math.abs(target-from);
        eventFeedback=(correct?"Correct! Advance ":"Incorrect. Move back ")+distance+
                " square(s). Answer: "+question.getQuestion().getOptions()[question.getQuestion().getCorrectIndex()]+".";
        turns.passTurn();
        complete(correct?Outcome.QUESTION_CORRECT:Outcome.QUESTION_WRONG);
        return true;
    }

    private void complete(Outcome result) {
        outcome = result;
        action = Action.CONTINUE;
        eligiblePawn = -1;
        destinationStep = -1;
    }

    /** The learner cannot skip an exercise using Next. */
    public boolean next() {
        if (action != Action.CONTINUE) return false;
        if (index + 1 == LESSONS.length) {
            action = Action.FINISHED;
        } else {
            loadLesson(index + 1);
        }
        return true;
    }

    /** Revisiting an exercise resets its scenario rather than restoring partial moves. */
    public boolean previous() {
        if (index == 0) return false;
        loadLesson(index - 1);
        return true;
    }

    public void retry() {
        loadLesson(index);
    }

    public TutorialSnapshot snapshot() {
        List<Pawn> pawns = new ArrayList<>();
        for (int player = 0; player < game.getPlayerCount(); player++) {
            for (int slot = 0; slot < Game.PIECES_PER_PLAYER; slot++) {
                Piece piece = game.getPlayer(player).getPiece(slot);
                pawns.add(new Pawn(player, slot, piece.getState(), piece.getSteps()));
            }
        }
        return new TutorialSnapshot(LESSONS[index], index, LESSONS.length,
                action, outcome, stepDie, game.getCurrentPlayer(),
                game.getConsecutiveSixes(), eligiblePawn, destinationStep, boostDie, rolledSteps,
                eventStep, action==Action.ANSWER_QUESTION
                    ?new TutorialSnapshot.PracticeQuestion(question.getQuestion().getText(),
                        question.getQuestion().getDifficulty(),List.of(question.getQuestion().getOptions()))
                    :null,eventFeedback,revealedSurprise==null?null:revealedSurprise.getType(),
                action==Action.SELECT_OPPONENT?surprises.eligibleOpponentPieces(1):List.of(),
                opponentDie,game.isSkipNextTurnPending(STUDENT),turns.isUltraBoostRollPending(),
                ultraBoostUsed,pawns);
    }
}
