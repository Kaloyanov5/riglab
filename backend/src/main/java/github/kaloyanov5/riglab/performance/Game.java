package github.kaloyanov5.riglab.performance;

import java.util.Map;

/**
 * How demanding one game is.
 *
 * @param quality the graphics preset the numbers are for
 * @param cpu     the most FPS the processor allows, per 1000 points of its gaming score
 * @param gpu     the most FPS the graphics card allows, per 1000 points of its performance score
 * @param source  where the measurements come from
 */
public record Game(String id, String name, String quality, double cpu, Map<Resolution, Double> gpu, String source) {}
