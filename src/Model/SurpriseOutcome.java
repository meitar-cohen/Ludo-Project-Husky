package Model;

import Enums.SurpriseEventType;

/** תוצאת ביצוע אסטרטגיית הפתעה במודל. */
public record SurpriseOutcome(
        SurpriseEventType type,
        int affectedPlayer,
        int affectedPiece,
        int beforeStep,
        int afterStep,
        String title,
        String description) {
}