package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.exception.ApiException;
import github.kaloyanov5.riglab.performance.Game;
import github.kaloyanov5.riglab.performance.Games;
import github.kaloyanov5.riglab.performance.Resolution;
import github.kaloyanov5.riglab.recommendation.Recommendation.Example;
import github.kaloyanov5.riglab.recommendation.Recommendation.Kind;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.BuildService;
import github.kaloyanov5.riglab.service.CompatibilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final List<Integer> TARGETS = List.of(60, 144, 240);
    private static final List<RecommendationRequest> EXAMPLES = List.of(
            new RecommendationRequest(550, Use.OFFICE, null, null, null),
            new RecommendationRequest(1000, Use.GAMING, Resolution.FHD, null, null),
            new RecommendationRequest(2500, Use.EDITING, null, null, null));

    private static final Duration EXAMPLES_KEPT = Duration.ofMinutes(1);
    private record Kept(List<Example> examples, Instant until) {}
    private Kept kept = new Kept(List.of(), Instant.MIN);

    private final ComponentRepository components;
    private final Games games;
    private final CompatibilityService compatibility;
    private final BuildService builds;

    @Transactional(readOnly = true)
    public Recommendation recommend(RecommendationRequest request) {
        checkGames(request.games(), request.target());
        return advisor().recommend(request);
    }

    /** Swaps that fix the build, or make it faster without making it dearer. */
    @Transactional(readOnly = true)
    public List<Suggestion> suggest(SuggestionRequest request) {
        checkGames(request.games(), request.target());
        List<Component> catalog = components.findAll();
        List<Game> picked = request.games() == null || request.games().isEmpty() ? games.all()
                : games.all().stream().filter(g -> request.games().contains(g.id())).toList();
        return new Suggester(catalog, compatibility).suggest(builds.buildFromRequest(request.build()),
                new Goal(request.use(), request.resolution(), request.target(), picked));
    }

    private void checkGames(List<String> asked, int target) {
        List<String> known = games.all().stream().map(Game::id).toList();
        if (!TARGETS.contains(target) || asked != null && !known.containsAll(asked)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, MessageCode.INVALID_REQUEST);
        }
    }

    /**
     * The balanced build for a few fixed questions, or the fastest one where there is no balanced build.
     * Worked out at most once a minute, because anyone may ask as often as they like.
     */
    public synchronized List<Example> examples() {
        if (Instant.now().isAfter(kept.until())) kept = new Kept(findExamples(), Instant.now().plus(EXAMPLES_KEPT));
        return kept.examples();
    }

    private List<Example> findExamples() {
        Advisor advisor = advisor();
        List<Example> examples = new ArrayList<>();
        for (RecommendationRequest request : EXAMPLES) {
            var builds = advisor.recommend(request).builds();
            if (builds.isEmpty()) continue;
            examples.add(new Example(request, builds.stream()
                    .filter(b -> b.kinds().contains(Kind.BALANCED)).findFirst().orElse(builds.getLast())));
        }
        return examples;
    }

    private Advisor advisor() {
        return new Advisor(components.findAll(), games.all(), compatibility);
    }
}
