package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.performance.Estimate;
import github.kaloyanov5.riglab.performance.Game;
import github.kaloyanov5.riglab.performance.PerformanceEstimator;
import github.kaloyanov5.riglab.performance.Resolution;

import java.util.List;

import static github.kaloyanov5.riglab.recommendation.BuildRules.*;

/**
 * What a PC is for, and how well a processor and a graphics card serve it. The graphics card may be missing
 * only when no games are played.
 */
record Goal(Use use, Resolution resolution, int target, List<Game> games) {

    /** From 0 to 1, where 1 means that a faster part would make no useful difference. */
    double score(Component cpuPart, Component gpuPart) {
        double cpu = cpuPart.getCpuDetails().getMultiCoreScore();
        return switch (use) {
            case GAMING -> gamesScore(cpuPart, gpuPart);
            case STREAMING -> (1 - STREAMING_CPU_WEIGHT) * gamesScore(cpuPart, gpuPart)
                    + STREAMING_CPU_WEIGHT * Math.min(1, cpu / STREAMING_CPU_ENOUGH);
            case EDITING -> {
                double render = Math.min(1, cpu / EDITING_CPU_TOP);
                double effects = gpuPart == null ? 0
                        : Math.min(1, gpuPart.getGpuDetails().getPerformanceScore() / EDITING_GPU_TOP);
                // As with games, the weaker side counts extra, so that a fast one cannot hide it
                yield (EDITING_CPU_WEIGHT * render + (1 - EDITING_CPU_WEIGHT) * effects + Math.min(render, effects)) / 2;
            }
            case OFFICE -> Math.min(1, cpu / OFFICE_CPU_ENOUGH);
        };
    }

    /** Average progress to the target, with the weakest game counted twice so that an easy game cannot hide it. */
    private double gamesScore(Component cpu, Component gpu) {
        double sum = 0, weakest = 1;
        for (Game game : games) {
            double progress = Math.min(1, (double) estimate(game, cpu, gpu).fps() / game.reachable(target));
            sum += progress;
            weakest = Math.min(weakest, progress);
        }
        return (sum + weakest) / (games.size() + 1);
    }

    Estimate estimate(Game game, Component cpu, Component gpu) {
        return PerformanceEstimator.estimate(game, cpu.getCpuDetails().getGamingScore(),
                gpu.getGpuDetails().getPerformanceScore(), resolution);
    }

    double averageFps(Component cpu, Component gpu) {
        return games.stream().mapToInt(g -> estimate(g, cpu, gpu).fps()).average().orElse(0);
    }
}
