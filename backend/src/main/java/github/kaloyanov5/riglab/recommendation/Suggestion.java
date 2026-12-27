package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.entity.ComponentType;

import java.util.List;

/**
 * One or two swaps to make in a build.
 *
 * @param parts       the whole build after the swaps
 * @param priceChange in euro, negative if it gets cheaper; null if a replaced part has no price
 * @param fps         average over the games; null if no games are played or it cannot be estimated
 * @param percent     change of the score, for uses without games; null if it cannot be estimated
 * @param solves      the problems that go away; empty if the build was fine
 * @param fitsAfter   whether no problems are left
 */
public record Suggestion(List<Change> changes, BuildRequest parts, Double priceChange, FpsChange fps, Integer percent,
                         List<Message> solves, boolean fitsAfter) {

    /** @param from null if the place was empty */
    public record Change(ComponentType type, String from, int fromCount, String to, int toCount) {}

    public record FpsChange(int before, int after) {}
}
