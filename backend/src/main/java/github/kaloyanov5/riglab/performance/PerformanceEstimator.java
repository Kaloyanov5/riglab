package github.kaloyanov5.riglab.performance;

import github.kaloyanov5.riglab.performance.Estimate.Limit;

import java.util.Collection;

/**
 * Estimates FPS from two scores. Each frame is prepared by the processor and drawn by the graphics card,
 * so the slower of the two decides: FPS = the lower of what each could reach alone, up to the game's own limit.
 */
public final class PerformanceEstimator {

    /** One part is called the limit only if the other could reach over 25% more. */
    static final double NOTICEABLE_GAP = 1.25;

    private PerformanceEstimator() {}

    public static Estimate estimate(Game game, int gamingScore, int performanceScore, Resolution resolution) {
        double cpu = game.cpu() * gamingScore / 1000;
        double gpu = game.gpu().get(resolution) * performanceScore / 1000;
        if (game.maxFps() != null && Math.min(cpu, gpu) >= game.maxFps()) return new Estimate(game.maxFps(), Limit.GAME);
        Limit limit = gpu > cpu * NOTICEABLE_GAP ? Limit.CPU
                : cpu > gpu * NOTICEABLE_GAP ? Limit.GPU
                : Limit.BALANCED;
        return new Estimate((int) Math.round(Math.min(cpu, gpu)), limit);
    }

    /** The part that is the limit in more than half of the games, otherwise balanced. */
    public static Limit overall(Collection<Estimate> estimates) {
        for (Limit part : new Limit[]{Limit.CPU, Limit.GPU}) {
            if (estimates.stream().filter(e -> e.limitedBy() == part).count() * 2 > estimates.size()) return part;
        }
        return Limit.BALANCED;
    }
}
