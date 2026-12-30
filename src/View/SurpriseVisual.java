package View;

import Controller.SurpriseResolution;
import Enums.SurpriseEventType;

import java.awt.Color;
import java.util.Objects;

/**
 * Immutable presentation data for a resolved surprise. All game facts (type,
 * affected pawn, actual movement and description) come from the controller.
 * Nothing in this class rolls a die or modifies the game.
 */
public record SurpriseVisual(SurpriseEventType type, String title, String description,
        Color pawnColor, String affectedName, int normalDie, int stepsBack, boolean hasTarget) {

    public SurpriseVisual {
        Objects.requireNonNull(type, "Surprise type");
        Objects.requireNonNull(title, "Surprise title");
        Objects.requireNonNull(description, "Surprise description");
        Objects.requireNonNull(pawnColor, "Pawn colour");
        Objects.requireNonNull(affectedName, "Affected player name");
        if (normalDie < 0 || normalDie > 6 || stepsBack < 0)
            throw new IllegalArgumentException("Invalid visual movement data");
    }

    public static SurpriseVisual fromResolution(SurpriseResolution result,
            Color pawnColor, String affectedName, int normalDie) {
        Objects.requireNonNull(result);
        boolean target = result.getBeforeStep() >= 0 && result.getAfterStep() >= 0;
        int steps = target ? Math.max(0, result.getBeforeStep() - result.getAfterStep()) : 0;
        return new SurpriseVisual(result.getType(), result.getTitle(), result.getDescription(),
                pawnColor, affectedName, normalDie, steps, target);
    }

    /** Compatibility for the existing standalone dialog preview constructor. */
    static SurpriseVisual legacy(String title, String effect, String description) {
        SurpriseEventType kind = SurpriseEventType.BACK_3_SQUARES;
        for (SurpriseEventType candidate : SurpriseEventType.values())
            if (candidate.getHeading().equalsIgnoreCase(effect)) kind = candidate;
        return new SurpriseVisual(kind, title, description,
                new Color(220, 55, 55), "", 0, 0, false);
    }

    public Color accent() {
        return switch (type) {
            case GO_TO_FINISH -> new Color(255, 207, 103);
            case EXTRA_ULTRABOOST_TURN -> new Color(172, 117, 255);
            case MOVE_OPPONENT_BACK -> new Color(105, 192, 255);
            case BACK_TO_CASTLE -> new Color(255, 166, 106);
            case BACK_3_SQUARES -> new Color(255, 115, 134);
            case LOSE_NEXT_TURN -> new Color(142, 219, 244);
        };
    }

    public String resultLabel() {
        return switch (type) {
            case GO_TO_FINISH -> "INSTANT FINISH";
            case EXTRA_ULTRABOOST_TURN -> "EXTRA ROLL";
            case BACK_TO_CASTLE -> "RETURN TO CASTLE";
            case LOSE_NEXT_TURN -> "SKIP 1 TURN";
            case MOVE_OPPONENT_BACK -> !hasTarget ? "NO TARGET" : backwardLabel();
            case BACK_3_SQUARES -> backwardLabel();
        };
    }

    private String backwardLabel() {
        return stepsBack == 0 ? "NO MOVEMENT"
                : "−" + stepsBack + (stepsBack == 1 ? " STEP" : " STEPS");
    }
}
