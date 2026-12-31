package Controller;

import Enums.SquareType;
import java.awt.Point;
import java.util.function.IntFunction;

/** Shared, side-effect-free collision rules for live games and isolated practice. */
final class BoardCollisionRules {
    private BoardCollisionRules() { }

    static int blockOwner(Point[][] positions, Point square) {
        if (square == null) return -1;
        for (int player = 0; player < positions.length; player++) {
            int count = 0;
            for (Point position : positions[player]) {
                if (square.equals(position)) count++;
            }
            if (count >= 2) return player;
        }
        return -1;
    }

    static int lastFreeStep(Point[][] positions, int movingPlayer, int from, int target,
                            IntFunction<Point> squareAtStep) {
        if (from == target) return target;
        int direction = target > from ? 1 : -1;
        for (int step = from + direction; step != target + direction; step += direction) {
            Point square = squareAtStep.apply(step);
            if (square == null) break;
            int owner = blockOwner(positions, square);
            if (owner >= 0 && owner != movingPlayer) return step - direction;
        }
        return target;
    }

    static boolean protectedFor(SquareType type, int arrowCorner, int playerCorner) {
        return type == SquareType.STAR || type == SquareType.START
                || type == SquareType.SURPRISE
                || type == SquareType.ARROW && arrowCorner >= 0 && arrowCorner == playerCorner;
    }

    /** A stack of at least two pawns is a block, not a capturable single pawn. */
    static int singlePawnAt(Point[] positions, Point square) {
        if (square == null) return -1;
        int found = -1;
        for (int pawn = 0; pawn < positions.length; pawn++) {
            if (square.equals(positions[pawn])) {
                if (found != -1) return -1;
                found = pawn;
            }
        }
        return found;
    }
}
