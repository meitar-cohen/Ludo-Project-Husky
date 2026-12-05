package Model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

import Enums.SurpriseEventType;

/**
 * Context של תבנית Strategy:
 * אחראי להגרלת סוג ההפתעה ולהפעלת האסטרטגיה המתאימה (תכנון וביצוע).
 */
public final class SurpriseEngine {
    private final Random random;
    private final Map<SurpriseEventType, SurpriseStrategy> strategies;

    public SurpriseEngine() {
        this(new Random());
    }

    public SurpriseEngine(Random random) {
        this.random = Objects.requireNonNull(random, "Random generator is required");
        EnumMap<SurpriseEventType, SurpriseStrategy> map = new EnumMap<>(SurpriseEventType.class);
        register(map, new SurpriseStrategies.FinishPiece());
        register(map, new SurpriseStrategies.MoveOpponent());
        register(map, new SurpriseStrategies.ReturnToCastle());
        register(map, new SurpriseStrategies.MoveBackThree());
        register(map, new SurpriseStrategies.SkipNextTurn());
        register(map, new SurpriseStrategies.ExtraTurnUltraBoost());
        strategies = Map.copyOf(map);

        int total = 0;
        for (SurpriseEventType type : SurpriseEventType.values()) {
            total += type.getProbabilityPercent();
            if (!strategies.containsKey(type)) {
                throw new IllegalStateException("No strategy for " + type);
            }
        }
        if (total != 100) {
            throw new IllegalStateException("Surprise probabilities must total 100");
        }
    }

    private static void register(Map<SurpriseEventType, SurpriseStrategy> map,
                                 SurpriseStrategy strategy) {
        if (map.put(strategy.getType(), strategy) != null) {
            throw new IllegalStateException("Duplicate strategy: " + strategy.getType());
        }
    }

    // הגרלה אחת בטווח 0..99; כל סוג מקבל טווח לפי האחוזים שלו.
    public SurprisePlan draw(SurpriseContext context) {
        Objects.requireNonNull(context, "context");
        int roll = random.nextInt(100);
        int cumulative = 0;
        for (SurpriseEventType type : SurpriseEventType.values()) {
            cumulative += type.getProbabilityPercent();
            if (roll < cumulative) {
                return resolve(type, context);
            }
        }
        throw new IllegalStateException("No surprise selected for roll " + roll);
    }

    public SurprisePlan resolve(SurpriseEventType type, SurpriseContext context) {
        if (type == null) {
            throw new IllegalArgumentException("Surprise type is required");
        }
        if (context == null) {
            throw new IllegalArgumentException("Surprise context is required");
        }
        return strategyFor(type).createPlan(context);
    }

    public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
            int startStep, int routeSize, int opponentIndex, int normalDie,
            SurpriseActionHandler actions) {
        return execute(plan, actor, pieceIndex, startStep, routeSize,
                opponentIndex, -1, normalDie, actions);
    }

    public SurpriseOutcome execute(SurprisePlan plan, int actor, int pieceIndex,
            int startStep, int routeSize, int opponentIndex, int opponentPieceIndex,
            int normalDie, SurpriseActionHandler actions) {
        if (plan == null) {
            throw new IllegalArgumentException("Missing surprise plan");
        }
        Objects.requireNonNull(actions, "Surprise action handler is required");
        return strategyFor(plan.getType()).execute(
                plan, actor, pieceIndex, startStep, routeSize,
                opponentIndex, opponentPieceIndex, normalDie, actions);
    }

    private SurpriseStrategy strategyFor(SurpriseEventType type) {
        SurpriseStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new IllegalStateException("No strategy for " + type);
        }
        return strategy;
    }
}