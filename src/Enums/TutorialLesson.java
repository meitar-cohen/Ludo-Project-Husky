package Enums;

/** Deterministic practice exercises. Each starts with an independent game state. */
public enum TutorialLesson {
    ROLL_DICE,
    LEAVE_CASTLE,
    MOVE_PAWN,
    THREE_SIXES,
    CAPTURE,
    STAR_PROTECTION,
    OWN_ARROW_PROTECTION,
    OTHER_ARROW_CAPTURE,
    DOUBLE_BLOCK,
    BLOCK_CHOOSE_ANOTHER,
    MEDIUM_BOOST(1),
    HARD_BOOST(2),
    ZERO_BOOST(1),
    QUESTION_EASY(1,"easy"),
    QUESTION_MEDIUM(1,"medium"),
    QUESTION_HARD(2,"hard"),
    SURPRISE_FINISH(SurpriseEventType.GO_TO_FINISH),
    SURPRISE_OPPONENT(SurpriseEventType.MOVE_OPPONENT_BACK),
    SURPRISE_CASTLE(SurpriseEventType.BACK_TO_CASTLE),
    SURPRISE_BACK_THREE(SurpriseEventType.BACK_3_SQUARES),
    SURPRISE_SKIP(SurpriseEventType.LOSE_NEXT_TURN),
    SURPRISE_ULTRABOOST(SurpriseEventType.EXTRA_ULTRABOOST_TURN),
    MEDIUM_ARROW(1),
    HARD_OUTER_ARROW(2),
    HARD_MIDDLE_ARROW(2),
    ENTER_HOME(1),
    HOME_OVERSHOOT(1),
    HOME_EXACT_FINISH(1);

    private final int rings;
    private final String questionDifficulty;
    private final SurpriseEventType surpriseType;
    TutorialLesson() { this(0,""); }
    TutorialLesson(int rings) { this(rings,""); }
    TutorialLesson(int rings,String questionDifficulty) {
        this(rings,questionDifficulty,null);
    }
    TutorialLesson(SurpriseEventType surpriseType) { this(1,"",surpriseType); }
    TutorialLesson(int rings,String questionDifficulty,SurpriseEventType surpriseType) {
        this.rings=rings;
        this.questionDifficulty=questionDifficulty;
        this.surpriseType=surpriseType;
    }
    public SurpriseEventType surpriseType(){return surpriseType;}
    public boolean hasSurprise(){return surpriseType!=null;}
    public int rings(){return rings;}
    public String questionDifficulty(){return questionDifficulty;}
    public boolean hasQuestion(){return !questionDifficulty.isEmpty();}
    public boolean isArrowExercise(){
        return this==MEDIUM_ARROW || this==HARD_OUTER_ARROW || this==HARD_MIDDLE_ARROW;
    }
    public boolean isHomeExercise(){
        return this==ENTER_HOME || this==HOME_OVERSHOOT || this==HOME_EXACT_FINISH;
    }
    public boolean isRouteExercise(){return isArrowExercise() || isHomeExercise();}
    public String module(){
        if(isRouteExercise())return "ROUTES & GOAL";
        if(hasSurprise())return "SURPRISES";
        if(hasQuestion())return "QUESTION SQUARES";
        if(this==MEDIUM_BOOST || this==HARD_BOOST || this==ZERO_BOOST)return "BOOST DICE";
        if(ordinal()>=CAPTURE.ordinal())return "CAPTURE & PROTECTION";
        return "GETTING STARTED";
    }
}
