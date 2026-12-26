package github.kaloyanov5.riglab.performance;

/** Expected average FPS, and the part that holds it back noticeably, if one does. */
public record Estimate(int fps, Limit limitedBy) {

    public enum Limit { CPU, GPU, BALANCED }
}
