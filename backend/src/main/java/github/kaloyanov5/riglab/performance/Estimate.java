package github.kaloyanov5.riglab.performance;

/** Expected average FPS, and what holds it back noticeably, if anything does. GAME means the game itself allows no more. */
public record Estimate(int fps, Limit limitedBy) {

    public enum Limit { CPU, GPU, BALANCED, GAME }
}
