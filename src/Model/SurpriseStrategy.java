package Model;

import Enums.SurpriseEventType;

/**
 * Strategy: כל סוג הפתעה מתכנן ומבצע את ההשפעה שלו באופן עצמאי.
 */
public interface SurpriseStrategy {
    SurpriseEventType getType();

    SurprisePlan createPlan(SurpriseContext context);

    SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
            int startStep, int routeSize, int opponentIndex, int normalDie,
            SurpriseActionHandler actions);
}