package github.kaloyanov5.riglab.performance;

import java.util.Map;

/**
 * How demanding one game is.
 *
 * @param quality the graphics preset the numbers are for
 * @param cpu     the most FPS the processor allows, per 1000 points of its gaming score
 * @param gpu     the most FPS the graphics card allows, per 1000 points of its performance score
 * @param maxFps  the limit built into the game, or null if it has none
 * @param source  where the measurements come from
 */
public record Game(String id, String name, String quality, double cpu, Map<Resolution, Double> gpu, Integer maxFps, String source) {

    /** What to aim for in this game: more than its own limit is impossible on any PC. */
    public int reachable(int target) {
        return maxFps == null ? target : Math.min(target, maxFps);
    }
}
