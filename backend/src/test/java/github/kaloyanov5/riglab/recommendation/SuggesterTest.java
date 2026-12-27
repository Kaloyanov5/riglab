package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.config.CatalogSeeder;
import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.performance.Games;
import github.kaloyanov5.riglab.performance.Resolution;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.BuildService;
import github.kaloyanov5.riglab.service.CompatibilityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

/** What the suggestions promise, checked on the real starter catalog. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SuggesterTest {

    @Autowired ComponentRepository components;
    @Autowired CatalogSeeder seeder;
    @Autowired CompatibilityService compatibility;
    @Autowired BuildService builds;
    @Autowired Games games;

    private List<Component> catalog;
    private Advisor advisor;
    private Suggester suggester;

    @BeforeEach
    void load() {
        seeder.seedIfEmpty();
        catalog = components.findAll();
        advisor = new Advisor(catalog, games.all(), compatibility);
        suggester = new Suggester(catalog, compatibility);
    }

    private Goal goal(Use use, Resolution resolution, int target) {
        return new Goal(use, resolution, target, games.all());
    }

    private final Comparator<Component> byPrice = Comparator.comparing(Component::getPrice);

    private Stream<Component> all(ComponentType type, Predicate<Component> which) {
        return catalog.stream().filter(p -> p.getType() == type).filter(which).sorted(byPrice);
    }

    /** A sensible build from the advisor to spoil in one way. */
    private Build advised(int budget) {
        var request = new RecommendationRequest(budget, Use.GAMING, Resolution.QHD, null, 144);
        return builds.buildFromRequest(advisor.recommend(request).builds().getLast().parts());
    }

    private static double price(Build b) {
        return Stream.of(Stream.of(b.getCpu(), b.getGpu(), b.getMotherboard(), b.getPsu(), b.getPcCase()), b.getRamSticks().stream(),
                        b.getStorageDevices().stream(), b.getCoolers().stream())
                .flatMap(s -> s).filter(p -> p != null).mapToDouble(Component::getPrice).sum();
    }

    /** Puts in the dearest case that fits. */
    private void spoilCase(Build build) {
        build.setPcCase(all(ComponentType.CASE, p -> {
            build.setPcCase(p);
            return compatibility.checkCompleteBuild(build).isEmpty();
        }).toList().getLast());
    }

    /** Whatever is suggested must keep these promises. */
    private void check(Build before, Goal goal, List<Suggestion> suggestions) {
        boolean broken = !compatibility.checkCompleteBuild(before).isEmpty();
        assertThat(suggestions).hasSizeLessThanOrEqualTo(3);
        for (Suggestion s : suggestions) {
            Build after = builds.buildFromRequest(s.parts());
            assertThat(s.fitsAfter()).as(s.toString()).isEqualTo(compatibility.checkCompleteBuild(after).isEmpty());
            assertThat(s.priceChange()).as(s.toString()).isCloseTo(price(after) - price(before), offset(0.005));
            assertThat(s.changes()).hasSizeBetween(1, 2).noneMatch(c -> c.to().startsWith("Arc"));
            if (broken) {
                assertThat(s.solves()).isNotEmpty();
            } else {
                assertThat(s.fitsAfter()).isTrue();
                assertThat(s.solves()).isEmpty();
                assertThat(s.priceChange()).as(s.toString()).isLessThanOrEqualTo(0);
                assertThat(goal.score(after.getCpu(), after.getGpu())).isGreaterThan(goal.score(before.getCpu(), before.getGpu()));
                if (s.fps() != null) assertThat(s.fps().after()).as(s.toString()).isGreaterThan(s.fps().before());
                else assertThat(s.percent()).isPositive();
            }
        }
    }

    @Test
    void promisesHoldForEveryKindOfBuild() {
        for (Use use : Use.values()) {
            for (int budget : new int[]{700, 1200, 2000, 4000}) {
                var request = new RecommendationRequest(budget, use, Resolution.QHD, null, 240);
                Goal goal = goal(use, Resolution.QHD, 240);
                for (var suggested : advisor.recommend(request).builds()) {
                    Build build = builds.buildFromRequest(suggested.parts());
                    check(build, goal, suggester.suggest(build, goal));
                    // The same builds with a poor choice in them
                    all(ComponentType.GPU, p -> true).forEach(gpu -> {
                        build.setGpu(gpu);
                        check(build, goal, suggester.suggest(build, goal));
                    });
                }
            }
        }
    }

    @Test
    void aWorseCardForTheSameMoneyIsReplaced() {
        Build build = advised(1500);
        Component better = build.getGpu();
        Component worse = all(ComponentType.GPU, p -> p.getPrice() >= better.getPrice()
                && p.getGpuDetails().getPerformanceScore() < better.getGpuDetails().getPerformanceScore() * 0.9).findFirst().orElseThrow();
        build.setGpu(worse);
        Goal goal = goal(Use.GAMING, Resolution.QHD, 144);
        var suggestions = suggester.suggest(build, goal);
        check(build, goal, suggestions);
        assertThat(suggestions).anySatisfy(s -> {
            assertThat(s.changes()).hasSize(1);
            assertThat(s.changes().getFirst().from()).isEqualTo(worse.getName());
            assertThat(s.changes().getFirst().type()).isEqualTo(ComponentType.GPU);
        });
    }

    @Test
    void moneyWastedElsewherePaysForAFasterPart() {
        Build build = advised(1200);
        build.setGpu(all(ComponentType.GPU, p -> p.getName().equals("RTX 4060")).findFirst().orElseThrow());
        spoilCase(build);
        Goal goal = goal(Use.GAMING, Resolution.QHD, 144);
        assertThat(compatibility.checkCompleteBuild(build)).isEmpty();
        var suggestions = suggester.suggest(build, goal);
        check(build, goal, suggestions);
        assertThat(suggestions).anySatisfy(s -> {
            assertThat(s.changes()).hasSize(2);
            assertThat(s.changes().getFirst().type()).isIn(ComponentType.CPU, ComponentType.GPU);
            assertThat(s.changes().getLast().type()).isEqualTo(ComponentType.CASE);
        });
    }

    @Test
    void nothingIsSuggestedOnceTheTargetIsReached() {
        Build build = advised(6000);
        assertThat(suggester.suggest(build, goal(Use.GAMING, Resolution.FHD, 60))).isEmpty();
    }

    @Test
    void aBoardWithTheWrongSocketIsReplacedOrTheProcessorIs() {
        Build build = advised(1500);
        String socket = build.getCpu().getCpuDetails().getSocket();
        String memory = build.getRamSticks().getFirst().getRamDetails().getType();
        build.setMotherboard(all(ComponentType.MOTHERBOARD, p -> !p.getMotherboardDetails().getSocket().equals(socket)
                && p.getMotherboardDetails().getSupportedRamType().equals(memory)).findFirst().orElseThrow());
        Goal goal = goal(Use.GAMING, Resolution.QHD, 144);
        var suggestions = suggester.suggest(build, goal);
        check(build, goal, suggestions);
        assertThat(suggestions).isNotEmpty().allMatch(Suggestion::fitsAfter);
        assertThat(suggestions.getFirst().changes().getFirst().type()).isEqualTo(ComponentType.MOTHERBOARD);
        assertThat(suggestions.getFirst().solves()).extracting(m -> m.code()).contains(MessageCode.SOCKET_MISMATCH);
    }

    @Test
    void wrongMemoryIsReplacedWithoutLosingSize() {
        Build build = advised(1500);
        String type = build.getRamSticks().getFirst().getRamDetails().getType();
        int size = build.getRamSticks().stream().mapToInt(r -> r.getRamDetails().getCapacityGb()).sum();
        Component wrong = all(ComponentType.RAM, p -> !p.getRamDetails().getType().equals(type)
                && p.getRamDetails().getCapacityGb() * 2 == size).findFirst().orElseThrow();
        build.setRamSticks(List.of(wrong, wrong));
        var fix = suggester.suggest(build, goal(Use.GAMING, Resolution.QHD, 144)).stream()
                .filter(s -> s.changes().getFirst().type() == ComponentType.RAM).findFirst().orElseThrow();
        assertThat(fix.changes().getFirst().toCount()).isEqualTo(2);
        assertThat(builds.buildFromRequest(fix.parts()).getRamSticks())
                .allSatisfy(r -> assertThat(r.getRamDetails().getType()).isEqualTo(type))
                .extracting(r -> r.getRamDetails().getCapacityGb()).containsOnly(size / 2);
    }

    @Test
    void severalProblemsAreSolvedStepByStep() {
        Build build = advised(2500);
        build.setPsu(all(ComponentType.PSU, p -> true).min(Comparator.comparing(p -> p.getPsuDetails().getWattage())).orElseThrow());
        String socket = build.getCpu().getCpuDetails().getSocket();
        build.setMotherboard(all(ComponentType.MOTHERBOARD, p -> !p.getMotherboardDetails().getSocket().equals(socket)).findFirst().orElseThrow());
        Goal goal = goal(Use.GAMING, Resolution.QHD, 144);
        int steps = 0;
        while (!compatibility.checkCompleteBuild(build).isEmpty()) {
            var suggestions = suggester.suggest(build, goal);
            assertThat(suggestions).isNotEmpty();
            check(build, goal, suggestions);
            build = builds.buildFromRequest(suggestions.getFirst().parts());
            assertThat(++steps).isLessThanOrEqualTo(4);
        }
        assertThat(steps).isGreaterThan(1);
    }

    @Test
    void aBuildWithoutAPictureGetsOne() {
        Build build = advised(1500);
        build.setGpu(null);
        build.setCpu(all(ComponentType.CPU, p -> Boolean.FALSE.equals(p.getCpuDetails().getIntegratedGraphics())
                && p.getCpuDetails().getSocket().equals(advised(1500).getCpu().getCpuDetails().getSocket())).findFirst().orElseThrow());
        var suggestions = suggester.suggest(build, goal(Use.GAMING, Resolution.QHD, 144));
        assertThat(suggestions).isNotEmpty().allMatch(Suggestion::fitsAfter);
        assertThat(suggestions).extracting(s -> s.changes().getFirst().type()).contains(ComponentType.GPU);
        // While the rest is still being chosen, the card may simply come later
        build.setPcCase(null);
        assertThat(suggester.suggest(build, goal(Use.GAMING, Resolution.QHD, 144))).isEmpty();
    }

    @Test
    void unfinishedBuildsAndPartsWithoutValuesDoNoHarm() {
        Goal goal = goal(Use.GAMING, Resolution.QHD, 144);
        assertThat(suggester.suggest(builds.buildFromRequest(new BuildRequest(null, null, null, null, null, null, null, null, null)), goal)).isEmpty();
        for (ComponentType type : ComponentType.values()) {
            Build build = advised(1500);
            Component bare = new Component();
            bare.setId(-1L);
            bare.setName("Bare");
            bare.setType(type);
            for (Suggester.Slot slot : Suggester.Slot.values()) {
                if (slot.type() == type && !slot.in(build).isEmpty()) slot.put(build, bare);
            }
            for (Use use : Use.values()) suggester.suggest(build, goal(use, Resolution.QHD, 240));
            build.setMotherboard(all(ComponentType.MOTHERBOARD, p -> true).findFirst().orElseThrow());
            build.setPsu(all(ComponentType.PSU, p -> true).findFirst().orElseThrow());
            suggester.suggest(build, goal);
        }
    }
}
