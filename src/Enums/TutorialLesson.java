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
    QUESTION_HARD(2,"hard");

    private final int rings;
    private final String questionDifficulty;
    TutorialLesson() { this(0,""); }
    TutorialLesson(int rings) { this(rings,""); }
    TutorialLesson(int rings,String questionDifficulty) {
        this.rings=rings;
        this.questionDifficulty=questionDifficulty;
    }
    public int rings(){return rings;}
    public String questionDifficulty(){return questionDifficulty;}
    public boolean hasQuestion(){return !questionDifficulty.isEmpty();}
}
