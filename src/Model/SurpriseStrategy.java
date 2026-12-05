package Model;

import Enums.SurpriseEventType;

/**
 * Strategy: כל סוג הפתעה מתכנן ומבצע את ההשפעה שלו באופן עצמאי.
 */
public interface SurpriseStrategy {
    SurpriseEventType getType();

    SurprisePlan createPlan(SurpriseContext context);

    default SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
            int startStep, int routeSize, int opponentIndex, int normalDie,
            SurpriseActionHandler actions) {
        return execute(plan, actor, pieceIndex, startStep, routeSize,
                opponentIndex, -1, normalDie, actions);
    }

    SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
            int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
            int normalDie, SurpriseActionHandler actions);
}