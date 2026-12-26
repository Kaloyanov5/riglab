package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.config.CatalogSeeder;
import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.performance.Games;
import github.kaloyanov5.riglab.performance.Resolution;
import github.kaloyanov5.riglab.recommendation.Recommendation.Kind;
import github.kaloyanov5.riglab.recommendation.Recommendation.Suggested;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.CompatibilityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** The advisor's promises, checked on the real starter catalog. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdvisorTest {

    private static final List<String> CPU_HEAVY = List.of("gta-5", "apex-legends");
    private static final List<String> GPU_HEAVY = List.of("ac-shadows", "arc-raiders");

    @Autowired ComponentRepository components;
    @Autowired CatalogSeeder seeder;
    @Autowired CompatibilityService compatibility;
    @Autowired Games games;

    private Map<Long, Component> parts;
    private Advisor advisor;

    @BeforeEach
    void load() {
        seeder.seedIfEmpty();
        List<Component> catalog = components.findAll();
        parts = catalog.stream().collect(Collectors.toMap(Component::getId, Function.identity()));
        advisor = new Advisor(catalog, games.all(), compatibility);
    }

    private static RecommendationRequest ask(int budget, Use use, Resolution resolution, List<String> games, Integer target) {
        return new RecommendationRequest(budget, use, resolution, games, target);
    }

    private List<Suggested> gaming(int budget, Resolution resolution, List<String> games, int target) {
        return advisor.recommend(ask(budget, Use.GAMING, resolution, games, target)).builds();
    }

    private static Suggested pick(List<Suggested> builds, Kind kind) {
        return builds.stream().filter(b -> b.kinds().contains(kind)).findFirst().orElseThrow();
    }

    private static Suggested fastest(List<Suggested> builds) {
        return pick(builds, Kind.FASTEST);
    }

    private Component cpu(Suggested build) {
        return parts.get(build.parts().cpuId());
    }

    private Component gpu(Suggested build) {
        return parts.get(build.parts().gpuId());
    }

    private int ramGb(Suggested build) {
        return build.parts().ramIds().stream().mapToInt(id -> parts.get(id).getRamDetails().getCapacityGb()).sum();
    }

    private static List<MessageCode> codes(List<Message> messages) {
        return messages.stream().map(Message::code).toList();
    }

    private List<Component> all(BuildRequest r) {
        List<Long> ids = new ArrayList<>(List.of(r.cpuId(), r.motherboardId(), r.psuId(), r.caseId()));
        if (r.gpuId() != null) ids.add(r.gpuId());
        Stream.of(r.ramIds(), r.storageIds(), r.coolerIds()).forEach(ids::addAll);
        return ids.stream().map(parts::get).toList();
    }

    @Test
    void intelGraphicsCardsAreNotRecommended() {
        assertThat(parts.values()).anyMatch(p -> p.getName().startsWith("Arc"));
        for (Use use : Use.values()) {
            for (int budget = 600; budget <= 3000; budget += 200) {
                assertThat(advisor.recommend(ask(budget, use, Resolution.FHD, null, 144)).builds())
                        .allSatisfy(b -> assertThat(b.parts().gpuId() == null ? "" : gpu(b).getBrand()).isNotEqualTo("Intel"));
            }
        }
    }

    @Test
    void everyBuildFitsTogetherAndInTheBudget() {
        for (Use use : Use.values()) {
            for (int budget : new int[]{600, 700, 900, 1200, 1500, 2000, 3000, 6000, 20_000}) {
                for (Resolution resolution : use.playsGames() ? Resolution.values() : new Resolution[]{Resolution.FHD}) {
                    Recommendation answer = advisor.recommend(ask(budget, use, resolution, null, null));
                    String name = use + " " + budget + " " + resolution;
                    assertThat(answer.builds().isEmpty()).as(name).isEqualTo(answer.minimum() > budget);
                    for (Suggested b : answer.builds()) {
                        double sum = all(b.parts()).stream().mapToDouble(Component::getPrice).sum();
                        assertThat(b.price()).as(name).isLessThanOrEqualTo(budget).isCloseTo(sum, org.assertj.core.data.Offset.offset(0.001));
                        assertThat(compatibility.checkCompleteBuild(build(b.parts()))).as(name).isEmpty();
                        assertThat(b.reasons()).as(name).isNotEmpty();
                    }
                }
            }
        }
    }

    private Build build(BuildRequest r) {
        Build b = new Build();
        b.setCpu(parts.get(r.cpuId()));
        b.setGpu(r.gpuId() == null ? null : parts.get(r.gpuId()));
        b.setMotherboard(parts.get(r.motherboardId()));
        b.setPsu(parts.get(r.psuId()));
        b.setPcCase(parts.get(r.caseId()));
        b.setRamSticks(r.ramIds().stream().map(parts::get).toList());
        b.setStorageDevices(r.storageIds().stream().map(parts::get).toList());
        b.setCoolers(r.coolerIds().stream().map(parts::get).toList());
        return b;
    }

    @Test
    void theThreeKindsKeepTheirPromises() {
        List<Suggested> builds = gaming(1500, Resolution.QHD, null, 144);
        Suggested value = pick(builds, Kind.BEST_VALUE), balanced = pick(builds, Kind.BALANCED), fastest = fastest(builds);
        assertThat(value.price()).isLessThan(fastest.price());
        assertThat((int) value.reasons().getFirst().params().get("percent")).isBetween(80, 99);
        assertThat(ramGb(balanced)).isEqualTo(32);
        assertThat(ramGb(fastest)).isEqualTo(16);
        assertThat(codes(fastest.drawbacks())).contains(MessageCode.DRAWBACK_RAM);
        assertThat(gpu(fastest).getGpuDetails().getPerformanceScore())
                .isGreaterThan(gpu(value).getGpuDetails().getPerformanceScore());
    }

    @Test
    void moreMoneyIsNeverSlower() {
        int before = 0;
        for (int budget = 700; budget <= 3000; budget += 50) {
            int fps = fastest(gaming(budget, Resolution.UHD, List.of("cyberpunk-2077"), 240)).games().getFirst().fps();
            // Builds within 2% count as equal, so a tiny step back is allowed
            assertThat(fps).as("budget " + budget).isGreaterThanOrEqualTo((int) (before * 0.97));
            before = fps;
        }
        assertThat(before).isGreaterThan(60);
    }

    @Test
    void thePickedGamesMoveTheMoney() {
        Suggested forCpu = fastest(gaming(1300, Resolution.FHD, CPU_HEAVY, 240));
        Suggested forGpu = fastest(gaming(1300, Resolution.FHD, GPU_HEAVY, 240));
        assertThat(cpu(forCpu).getPrice()).isGreaterThan(cpu(forGpu).getPrice());
        assertThat(gpu(forCpu).getPrice()).isLessThanOrEqualTo(gpu(forGpu).getPrice());
        assertThat(codes(forCpu.reasons())).contains(MessageCode.REASON_MORE_CPU);
    }

    @Test
    void reachingTheTargetStopsTheSpending() {
        Suggested build = fastest(gaming(3000, Resolution.FHD, List.of("valorant"), 60));
        assertThat(codes(build.reasons())).contains(MessageCode.REASON_TARGET, MessageCode.REASON_ENOUGH);
        assertThat(build.price()).isLessThan(1000);
    }

    @Test
    void aFarAwayTargetIsAdmitted() {
        Suggested build = fastest(gaming(900, Resolution.UHD, GPU_HEAVY, 144));
        assertThat(build.drawbacks()).contains(Message.of(MessageCode.DRAWBACK_FAR, "game", "Assassin's Creed Shadows", "target", 144));
    }

    @Test
    void aLockedGameDoesNotAskForMoreThanItsLimit() {
        Suggested build = fastest(gaming(3000, Resolution.FHD, List.of("elden-ring"), 144));
        assertThat(build.games().getFirst().fps()).isEqualTo(60);
        assertThat(build.games().getFirst().target()).isEqualTo(60);
        assertThat(build.reasons()).contains(Message.of(MessageCode.REASON_TARGET_OR_LOCK, "target", 144),
                Message.of(MessageCode.REASON_GAME_LIMIT, "game", "Elden Ring", "fps", 60));
        assertThat(codes(build.drawbacks())).doesNotContain(MessageCode.DRAWBACK_FAR);
        assertThat(build.price()).isLessThan(1000);
    }

    @Test
    void anExpensiveBuildHasNoCheapCorners() {
        for (Suggested b : gaming(4000, Resolution.UHD, null, 144)) {
            assertThat(cpu(b).getPrice()).isGreaterThanOrEqualTo(gpu(b).getPrice() * 0.12);
            assertThat(ramGb(b)).isGreaterThanOrEqualTo(32);
            assertThat(parts.get(b.parts().storageIds().getFirst()).getStorageDetails().getCapacityGb()).isGreaterThanOrEqualTo(1000);
            assertThat(parts.get(b.parts().motherboardId()).getMotherboardDetails().getChipset()).isNotIn(BuildRules.ENTRY_CHIPSETS);
        }
    }

    @Test
    void officeNeedsNoGraphicsCard() {
        Suggested build = fastest(advisor.recommend(ask(1000, Use.OFFICE, null, null, null)).builds());
        assertThat(build.parts().gpuId()).isNull();
        assertThat(cpu(build).getCpuDetails().getIntegratedGraphics()).isTrue();
        assertThat(build.games()).isEmpty();
        assertThat(build.price()).isLessThan(700);
    }

    @Test
    void editingGetsMemoryAndManyThreads() {
        Suggested editing = fastest(advisor.recommend(ask(2500, Use.EDITING, null, null, null)).builds());
        Suggested playing = fastest(gaming(2500, Resolution.UHD, null, 144));
        assertThat(ramGb(editing)).isGreaterThanOrEqualTo(32);
        assertThat(cpu(editing).getCpuDetails().getMultiCoreScore())
                .isGreaterThan(cpu(playing).getCpuDetails().getMultiCoreScore());
    }

    @Test
    void aTinyBudgetGetsThePriceThatWouldWork() {
        Recommendation answer = advisor.recommend(ask(300, Use.GAMING, null, null, null));
        assertThat(answer.builds()).isEmpty();
        int enough = (int) Math.ceil(answer.minimum());
        assertThat(advisor.recommend(ask(enough, Use.GAMING, null, null, null)).builds()).hasSize(1)
                .first().satisfies(b -> assertThat(b.kinds()).contains(Kind.BEST_VALUE, Kind.FASTEST));
        assertThat(advisor.recommend(ask(enough - 1, Use.GAMING, null, null, null)).builds()).isEmpty();
    }

    @Test
    void partsWithMissingValuesAreSkippedAndAnEmptyCatalogIsHandled() {
        parts.values().stream().filter(c -> c.getType() == ComponentType.GPU).forEach(c -> c.getGpuDetails().setLengthMm(null));
        Recommendation answer = new Advisor(List.copyOf(parts.values()), games.all(), compatibility)
                .recommend(ask(2000, Use.GAMING, null, null, null));
        assertThat(answer).isEqualTo(new Recommendation(List.of(), null));
        assertThat(new Advisor(List.of(), games.all(), compatibility).recommend(ask(2000, Use.OFFICE, null, null, null)))
                .isEqualTo(new Recommendation(List.of(), null));
    }
}
