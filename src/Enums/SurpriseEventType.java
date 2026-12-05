package Enums;

/**
 * ששת סוגי ההפתעות וההסתברויות שנקבעו בהוראות המשחק.
 */
public enum SurpriseEventType {
	GO_TO_FINISH(10, "INSTANT FINISH"),
    MOVE_OPPONENT_BACK(10, "OPPONENT MOVEMENT"),
    BACK_TO_CASTLE(10, "RETURN TO CASTLE"),
    BACK_3_SQUARES(30, "BACK 3 SQUARES"),
    LOSE_NEXT_TURN(30, "SKIP NEXT TURN"),
    EXTRA_ULTRABOOST_TURN(10, "ULTRA BOOST ROLL");

    private final int probabilityPercent;

    private final String heading;
    SurpriseEventType(int probabilityPercent, String heading) {
        this.probabilityPercent = probabilityPercent;
        this.heading = heading;
    }

    public int getProbabilityPercent() {
        return probabilityPercent;
    }

    public String getHeading() {
        return heading;
    }
}