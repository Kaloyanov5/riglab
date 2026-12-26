package github.kaloyanov5.riglab.performance;

import java.util.List;
import java.util.Map;

/** Estimates for one processor and graphics card. Empty when either has no score. */
public record PerformanceReport(List<GameEstimates> games, Map<Resolution, Estimate.Limit> overall) {

    public record GameEstimates(String id, String name, String quality, Map<Resolution, Estimate> estimates) {}
}
