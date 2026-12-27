package github.kaloyanov5.riglab.performance;

import github.kaloyanov5.riglab.performance.Estimate.Limit;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static github.kaloyanov5.riglab.performance.PerformanceEstimator.estimate;
import static github.kaloyanov5.riglab.performance.PerformanceEstimator.overall;
import static org.assertj.core.api.Assertions.assertThat;

class PerformanceEstimatorTest {

    /** 100 FPS per 1000 processor points; 10, 5 and 2 per 1000 graphics points. */
    private static final Game GAME = new Game("g", "G", "High", 100,
            Map.of(Resolution.FHD, 10.0, Resolution.QHD, 5.0, Resolution.UHD, 2.0), null, "");

    private final List<Game> games = new Games().all();

    PerformanceEstimatorTest() throws IOException {}

    @Test
    void theSlowerPartDecides() {
        assertThat(estimate(GAME, 1000, 20_000, Resolution.FHD)).isEqualTo(new Estimate(100, Limit.CPU));
        assertThat(estimate(GAME, 1000, 20_000, Resolution.UHD)).isEqualTo(new Estimate(40, Limit.GPU));
    }

    @Test
    void aGapUpTo25PercentIsBalanced() {
        assertThat(estimate(GAME, 1000, 12_500, Resolution.FHD).limitedBy()).isEqualTo(Limit.BALANCED);
        assertThat(estimate(GAME, 1000, 12_600, Resolution.FHD).limitedBy()).isEqualTo(Limit.CPU);
        assertThat(estimate(GAME, 1250, 10_000, Resolution.FHD).limitedBy()).isEqualTo(Limit.BALANCED);
        assertThat(estimate(GAME, 1260, 10_000, Resolution.FHD).limitedBy()).isEqualTo(Limit.GPU);
    }

    @Test
    void aGameCanHaveItsOwnLimit() {
        Game locked = new Game("l", "L", "High", 100, GAME.gpu(), 60, "");
        assertThat(estimate(locked, 1000, 20_000, Resolution.FHD)).isEqualTo(new Estimate(60, Limit.GAME));
        assertThat(estimate(locked, 1000, 20_000, Resolution.UHD)).isEqualTo(new Estimate(40, Limit.GPU));
        assertThat(locked.reachable(144)).isEqualTo(60);
        assertThat(GAME.reachable(144)).isEqualTo(144);
    }

    @Test
    void overallNeedsMoreThanHalfOfTheGames() {
        Estimate cpu = new Estimate(1, Limit.CPU);
        Estimate gpu = new Estimate(1, Limit.GPU);
        assertThat(overall(List.of(cpu, cpu, gpu))).isEqualTo(Limit.CPU);
        assertThat(overall(List.of(gpu, gpu, cpu))).isEqualTo(Limit.GPU);
        assertThat(overall(List.of(cpu, gpu))).isEqualTo(Limit.BALANCED);
        assertThat(overall(List.of())).isEqualTo(Limit.BALANCED);
    }

    @Test
    void everyGameIsCompleteAndHarderAtHigherResolutions() {
        assertThat(games).hasSize(21);
        assertThat(new HashSet<>(games.stream().map(Game::id).toList())).hasSize(21);
        assertThat(games).allSatisfy(g -> {
            assertThat(g.name()).isNotBlank();
            assertThat(g.quality()).isNotBlank();
            assertThat(g.source()).startsWith("https://");
            assertThat(g.cpu()).isPositive();
            assertThat(g.gpu()).containsOnlyKeys(Resolution.values());
            assertThat(g.gpu().get(Resolution.UHD)).isPositive().isLessThan(g.gpu().get(Resolution.QHD));
            assertThat(g.gpu().get(Resolution.QHD)).isLessThanOrEqualTo(g.gpu().get(Resolution.FHD));
        });
    }

    private record Measured(String game, int score, Resolution resolution, double fps) {}

    /**
     * Notebookcheck's and GameGPU's results for cards of very different speed; Notebookcheck's test processor scores 1285. The page
     * promises a typical difference of up to about 10%, so this checks the median. Single results can be
     * far off: the RTX 4070 in The Witcher 3 was measured well below cards of the same speed.
     */
    @Test
    void theTypicalErrorIsWhatThePageSays() {
        List<Double> errors = Stream.of(
                new Measured("cyberpunk-2077", 36676, Resolution.UHD, 76),
                new Measured("cyberpunk-2077", 17557, Resolution.QHD, 73),
                new Measured("cyberpunk-2077", 8263, Resolution.FHD, 59),
                new Measured("cs2", 36676, Resolution.FHD, 340),
                new Measured("cs2", 8263, Resolution.QHD, 85),
                new Measured("hogwarts-legacy", 28910, Resolution.QHD, 128),
                new Measured("hogwarts-legacy", 10596, Resolution.FHD, 63),
                new Measured("far-cry-6", 17967, Resolution.UHD, 69),
                new Measured("far-cry-6", 8637, Resolution.QHD, 68),
                new Measured("elden-ring", 13832, Resolution.UHD, 53),
                new Measured("baldurs-gate-3", 27920, Resolution.QHD, 187),
                new Measured("witcher-3", 17557, Resolution.UHD, 56),
                new Measured("red-dead-redemption-2", 17967, Resolution.UHD, 56),
                new Measured("ea-fc-26", 17557, Resolution.QHD, 179),
                new Measured("marvel-rivals", 19079, Resolution.QHD, 66),
                new Measured("gta-5", 16917, Resolution.UHD, 112),
                new Measured("ac-shadows", 22267, Resolution.QHD, 53)
        ).map(m -> {
            Game game = games.stream().filter(g -> g.id().equals(m.game())).findFirst().orElseThrow();
            return Math.abs(estimate(game, 1285, m.score(), m.resolution()).fps() / m.fps() - 1);
        }).sorted().toList();

        assertThat(errors.get(errors.size() / 2)).isLessThanOrEqualTo(0.10);
        assertThat(errors.getLast()).isLessThan(0.5);
    }
}
