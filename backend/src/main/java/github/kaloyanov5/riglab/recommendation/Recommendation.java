package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.performance.Estimate;

import java.util.List;

/**
 * The advisor's answer.
 *
 * @param minimum price of the cheapest build that suits this use, for when nothing fits the budget
 */
public record Recommendation(List<Suggested> builds, Double minimum) {

    public enum Kind { BEST_VALUE, BALANCED, FASTEST }

    /**
     * @param kinds more than one if the same build won several of them
     * @param parts in the form the API takes for checking and saving a build
     */
    public record Suggested(List<Kind> kinds, BuildRequest parts, double price, List<GameFps> games,
                            List<Message> reasons, List<Message> drawbacks) {}

    public record GameFps(String id, String name, int fps, Estimate.Limit limitedBy, int target) {}

    /** A ready question with one build of its answer, for the home page. */
    public record Example(RecommendationRequest request, Suggested build) {}
}
