package github.kaloyanov5.riglab;

import github.kaloyanov5.riglab.config.CatalogSeeder;
import github.kaloyanov5.riglab.dto.ComponentResponse;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.repository.ComponentRepository;
import github.kaloyanov5.riglab.service.CompatibilityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks the real starter catalog: complete data, no dead-end parts, and affordable builds. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CatalogDataTest {

    @Autowired ComponentRepository components;
    @Autowired CatalogSeeder seeder;
    @Autowired CompatibilityService compatibility;

    private Map<ComponentType, List<Component>> parts;

    @BeforeEach
    void load() {
        seeder.seedIfEmpty();
        parts = components.findAll().stream()
                .sorted(Comparator.comparing(Component::getPrice))
                .collect(Collectors.groupingBy(Component::getType));
    }

    private List<Component> all(ComponentType type) {
        return parts.get(type);
    }

    @Test
    void everyCategoryHasAChoice() {
        assertThat(components.count()).isGreaterThanOrEqualTo(145);
        for (ComponentType type : ComponentType.values()) {
            assertThat(all(type)).as(type.name()).hasSizeGreaterThanOrEqualTo(15);
        }
    }

    @Test
    void theFieldsTheAdvisorNeedsAreFilled() {
        assertThat(all(ComponentType.CPU)).allSatisfy(c -> {
            assertThat(c.getCpuDetails().getGamingScore()).isPositive();
            assertThat(c.getCpuDetails().getMultiCoreScore()).isPositive();
            assertThat(c.getCpuDetails().getIntegratedGraphics()).isNotNull();
        });
        assertThat(all(ComponentType.GPU)).allSatisfy(c -> {
            assertThat(c.getGpuDetails().getPerformanceScore()).isPositive();
            assertThat(c.getGpuDetails().getLengthMm()).isPositive();
            assertThat(c.getGpuDetails().getRecommendedPsu()).isPositive();
        });
        assertThat(all(ComponentType.MOTHERBOARD)).allSatisfy(c -> assertThat(c.getMotherboardDetails()).isNotNull());
        assertThat(all(ComponentType.RAM)).allSatisfy(c -> assertThat(c.getRamDetails().getCapacityGb()).isPositive());
        assertThat(all(ComponentType.PSU)).allSatisfy(c -> assertThat(c.getPsuDetails().getWattage()).isPositive());
        assertThat(all(ComponentType.STORAGE)).allSatisfy(c -> assertThat(c.getStorageDetails().getCapacityGb()).isPositive());
        assertThat(all(ComponentType.CASE)).allSatisfy(c -> assertThat(c.getCaseDetails().getMaxCoolerHeightMm()).isPositive());
        assertThat(all(ComponentType.COOLER)).allSatisfy(c -> {
            assertThat(c.getCoolerDetails().getMaxTdp()).isPositive();
            if (c.getCoolerDetails().getCoolerType().equals("Air")) {
                assertThat(c.getCoolerDetails().getHeightMm()).isPositive();
            }
        });
    }

    @Test
    void everyImageExistsAndEveryPhotoIsCredited() throws Exception {
        String credits = read("/images/credits.txt");
        for (Component c : components.findAll()) {
            String url = ComponentResponse.fromEntity(c).imageUrl();
            assertThat(getClass().getResource("/static" + url)).as(c.getName() + " " + url).isNotNull();
            if (!url.startsWith(ComponentResponse.ILLUSTRATIONS)) {
                assertThat(credits).contains(url.substring(url.lastIndexOf('/') + 1));
            }
        }
    }

    private String read(String path) throws Exception {
        try (var in = getClass().getResourceAsStream("/static" + path)) {
            assertThat(in).as(path).isNotNull();
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test
    void everyPartFitsIntoAtLeastOneBuild() {
        for (Component cpu : all(ComponentType.CPU)) {
            assertThat(cheapest(b -> b.setCpu(cpu), true)).as(cpu.getName()).isPresent();
        }
        for (Component gpu : all(ComponentType.GPU)) {
            assertThat(cheapest(b -> b.setGpu(gpu), true)).as(gpu.getName()).isPresent();
        }
        for (Component board : all(ComponentType.MOTHERBOARD)) {
            assertThat(cheapest(b -> b.setMotherboard(board), true)).as(board.getName()).isPresent();
        }
        for (Component pcCase : all(ComponentType.CASE)) {
            assertThat(cheapest(b -> b.setPcCase(pcCase), true)).as(pcCase.getName()).isPresent();
        }
    }

    @Test
    void lowBudgetsArePossible() {
        double office = cheapest(b -> {}, false).orElseThrow();
        double gaming = cheapest(b -> {}, true).orElseThrow();
        System.out.printf("Cheapest office build: %.2f EUR, cheapest gaming build: %.2f EUR%n", office, gaming);
        assertThat(office).isLessThanOrEqualTo(550);
        assertThat(gaming).isLessThanOrEqualTo(750);
    }

    /** Cheapest build with 16 GB RAM and 500 GB storage around the preset part, or empty if none is compatible. */
    private Optional<Double> cheapest(Consumer<Build> preset, boolean withGpu) {
        Double best = null;
        for (Component cpu : all(ComponentType.CPU)) {
            for (Component board : all(ComponentType.MOTHERBOARD)) {
                Build b = new Build();
                b.setCpu(cpu);
                b.setMotherboard(board);
                preset.accept(b);
                if ((b.getCpu() != cpu && cpu != all(ComponentType.CPU).getFirst())
                        || (b.getMotherboard() != board && board != all(ComponentType.MOTHERBOARD).getFirst())) continue;
                if (!compatible(b)) continue;
                Double price = complete(b, withGpu);
                if (price != null && (best == null || price < best)) best = price;
            }
        }
        return Optional.ofNullable(best);
    }

    private Double complete(Build b, boolean withGpu) {
        if (!withGpu && !b.getCpu().getCpuDetails().getIntegratedGraphics()) return null;
        if (withGpu && b.getGpu() == null) b.setGpu(all(ComponentType.GPU).getFirst());
        boolean done = fill(b, ComponentType.RAM, c -> c.getRamDetails().getCapacityGb() >= 16, c -> b.setRamSticks(List.of(c)))
                && fill(b, ComponentType.STORAGE, c -> c.getStorageDetails().getCapacityGb() >= 500, c -> b.setStorageDevices(List.of(c)))
                && (b.getPcCase() != null || fill(b, ComponentType.CASE, c -> true, b::setPcCase))
                && fill(b, ComponentType.COOLER, c -> true, c -> b.setCoolers(List.of(c)))
                && fill(b, ComponentType.PSU, c -> true, b::setPsu);
        if (!done) return null;
        List<Component> chosen = new ArrayList<>(List.of(b.getCpu(), b.getMotherboard(), b.getPcCase(), b.getPsu()));
        if (b.getGpu() != null) chosen.add(b.getGpu());
        chosen.addAll(b.getRamSticks());
        chosen.addAll(b.getStorageDevices());
        chosen.addAll(b.getCoolers());
        return chosen.stream().mapToDouble(Component::getPrice).sum();
    }

    private boolean fill(Build b, ComponentType type, java.util.function.Predicate<Component> wanted, Consumer<Component> slot) {
        for (Component c : all(type)) {
            if (!wanted.test(c)) continue;
            slot.accept(c);
            if (compatible(b)) return true;
        }
        return false;
    }

    private boolean compatible(Build b) {
        return compatibility.checkBuildCompatibility(b).isEmpty();
    }
}
