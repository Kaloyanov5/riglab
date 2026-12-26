package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.recommendation.BuildRules.Needs;
import github.kaloyanov5.riglab.service.CompatibilityService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;

import static github.kaloyanov5.riglab.entity.ComponentType.*;
import static github.kaloyanov5.riglab.recommendation.BuildRules.*;

/**
 * Pairs every processor with every graphics card and completes each pair with the cheapest parts that
 * suit it. What fits what is decided only by {@link CompatibilityService}.
 */
class BuildGenerator {

    /** The parts that depend on the processor but not on the graphics card, except for its length. */
    private record Base(Component board, Component ram, Component pcCase, Component cooler, int cents) {}

    private final CompatibilityService compatibility;
    /** Cheapest first; of equally priced parts, the faster one first. */
    private final Map<ComponentType, List<Component>> parts = new EnumMap<>(ComponentType.class);

    BuildGenerator(List<Component> catalog, CompatibilityService compatibility) {
        this.compatibility = compatibility;
        for (ComponentType type : ComponentType.values()) parts.put(type, new ArrayList<>());
        catalog.stream().filter(BuildGenerator::recommendable)
                .sorted(Comparator.comparingInt(Candidate::price).thenComparing(BuildGenerator::speed, Comparator.reverseOrder()))
                .forEach(part -> parts.get(part.getType()).add(part));
    }

    /**
     * One build per pair, as cheap as it can be made. Pairs that cannot be completed are left out.
     *
     * @param needsFor what a pair of the given price in euro needs around it
     */
    List<Candidate> candidates(Use use, DoubleFunction<Needs> needsFor) {
        List<Component> cards = new ArrayList<>(parts.get(GPU));
        if (use == Use.OFFICE) cards.addFirst(null);
        Map<Component, List<Component>> casesFor = new HashMap<>();
        for (Component gpu : cards) {
            casesFor.put(gpu, parts.get(CASE).stream()
                    .filter(c -> gpu == null || fits(b -> { b.setGpu(gpu); b.setPcCase(c); })).toList());
        }

        List<Candidate> found = new ArrayList<>();
        for (Component cpu : parts.get(CPU)) {
            Map<Needs, List<Base>> bases = new HashMap<>();
            for (Component gpu : cards) {
                if (Candidate.price(cpu) < Candidate.price(gpu) * MIN_CPU_TO_GPU_PRICE) continue;
                Needs needs = needsFor.apply((Candidate.price(cpu) + Candidate.price(gpu)) / 100.0);
                Base base = bases.computeIfAbsent(needs, n -> bases(cpu, n)).stream().filter(b -> casesFor.get(gpu).contains(b.pcCase())).findFirst().orElse(null);
                if (base == null) continue;
                Component storage = storage(needs);
                Candidate candidate = storage == null ? null : complete(cpu, gpu, base, storage, needs);
                if (candidate != null) found.add(candidate);
            }
        }
        return found;
    }

    /** The cheapest board, memory and cooler for each case, cheapest set first. */
    private List<Base> bases(Component cpu, Needs needs) {
        List<Component> coolers = parts.get(COOLER).stream()
                .filter(c -> c.getCoolerDetails().getMaxTdp() >= cpu.getPowerConsumption() * COOLER_HEADROOM)
                .filter(c -> fits(b -> { b.setCpu(cpu); b.setCoolers(List.of(c)); })).toList();
        record BoardAndRam(Component board, Component ram, int cents) {}
        List<BoardAndRam> boards = parts.get(MOTHERBOARD).stream()
                .filter(m -> needs.entryBoard() && cpu.getPowerConsumption() <= ENTRY_BOARD_MAX_WATTS
                        || !ENTRY_CHIPSETS.contains(m.getMotherboardDetails().getChipset().toUpperCase()))
                .filter(m -> fits(b -> { b.setCpu(cpu); b.setMotherboard(m); }))
                .map(m -> {
                    Component ram = first(RAM, r -> r.getRamDetails().getCapacityGb() * 2 >= needs.ramGb()
                            && fits(b -> { b.setMotherboard(m); b.setRamSticks(List.of(r, r)); }));
                    return ram == null ? null : new BoardAndRam(m, ram, Candidate.price(m) + 2 * Candidate.price(ram));
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(BoardAndRam::cents)).toList();

        List<Base> bases = new ArrayList<>();
        for (Component pcCase : parts.get(CASE)) {
            var board = boards.stream()
                    .filter(m -> fits(b -> { b.setMotherboard(m.board()); b.setPcCase(pcCase); })).findFirst();
            var cooler = coolers.stream()
                    .filter(c -> fits(b -> { b.setCoolers(List.of(c)); b.setPcCase(pcCase); })).findFirst();
            if (board.isEmpty() || cooler.isEmpty()) continue;
            bases.add(new Base(board.get().board(), board.get().ram(), pcCase, cooler.get(),
                    board.get().cents() + Candidate.price(pcCase) + Candidate.price(cooler.get())));
        }
        bases.sort(Comparator.comparingInt(Base::cents));
        return bases;
    }

    private Component storage(Needs needs) {
        return first(STORAGE, s -> !"HDD".equalsIgnoreCase(s.getStorageDetails().getStorageType())
                && s.getStorageDetails().getCapacityGb() >= needs.storageGb()
                && (!needs.nvme() || "NVMe".equalsIgnoreCase(s.getStorageDetails().getStorageType())));
    }

    private Candidate complete(Component cpu, Component gpu, Base base, Component storage, Needs needs) {
        Candidate noPsu = new Candidate(cpu, gpu, base.board(), base.ram(), storage, null, base.pcCase(), base.cooler());
        double watts = compatibility.calculateTotalPowerConsumption(noPsu.toBuild()) * needs.psuHeadroom();
        for (Component psu : parts.get(PSU)) {
            if (psu.getPsuDetails().getWattage() < watts) continue;
            Candidate whole = new Candidate(cpu, gpu, base.board(), base.ram(), storage, psu, base.pcCase(), base.cooler());
            if (compatibility.checkCompleteBuild(whole.toBuild()).isEmpty()) return whole;
        }
        return null;
    }

    private Component first(ComponentType type, Predicate<Component> suits) {
        return parts.get(type).stream().filter(suits).findFirst().orElse(null);
    }

    private boolean fits(Consumer<Build> put) {
        Build build = new Build();
        put.accept(build);
        return compatibility.checkBuildCompatibility(build).isEmpty();
    }

    private static int speed(Component part) {
        Integer speed = switch (part.getType()) {
            case RAM -> part.getRamDetails().getSpeedMhz();
            case STORAGE -> part.getStorageDetails().getReadSpeedMbps();
            default -> null;
        };
        return speed == null ? 0 : speed;
    }

    /**
     * The compatibility check lets unknown values pass, because the visitor can look them up. The advisor
     * must not guess, so it skips parts an admin has added without the values it decides by.
     */
    private static boolean wellKnown(Component p) {
        if (p.getPrice() == null) return false;
        return switch (p.getType()) {
            case CPU -> p.getPowerConsumption() != null && p.getCpuDetails() != null && known(p.getCpuDetails().getSocket(),
                    p.getCpuDetails().getGamingScore(), p.getCpuDetails().getMultiCoreScore(), p.getCpuDetails().getIntegratedGraphics());
            case GPU -> p.getPowerConsumption() != null && p.getGpuDetails() != null && known(p.getGpuDetails().getLengthMm(),
                    p.getGpuDetails().getRecommendedPsu(), p.getGpuDetails().getPerformanceScore());
            case MOTHERBOARD -> p.getMotherboardDetails() != null && known(p.getMotherboardDetails().getSocket(),
                    p.getMotherboardDetails().getChipset(), p.getMotherboardDetails().getFormFactor(),
                    p.getMotherboardDetails().getSupportedRamType(), p.getMotherboardDetails().getRamSlots(),
                    p.getMotherboardDetails().getM2Slots(), p.getMotherboardDetails().getSataConnectors());
            case RAM -> p.getRamDetails() != null && known(p.getRamDetails().getType(), p.getRamDetails().getCapacityGb());
            case STORAGE -> p.getStorageDetails() != null && known(p.getStorageDetails().getStorageType(),
                    p.getStorageDetails().getInterfaceType(), p.getStorageDetails().getCapacityGb());
            case PSU -> p.getPsuDetails() != null && known(p.getPsuDetails().getWattage());
            case CASE -> p.getCaseDetails() != null && known(p.getCaseDetails().getSupportedFormFactor(),
                    p.getCaseDetails().getMaxGpuLengthMm(), p.getCaseDetails().getMaxCoolerHeightMm());
            case COOLER -> p.getCoolerDetails() != null && known(p.getCoolerDetails().getSupportedSockets(), p.getCoolerDetails().getMaxTdp())
                    && (p.getCoolerDetails().getHeightMm() != null || !"Air".equalsIgnoreCase(p.getCoolerDetails().getCoolerType()));
        };
    }

    /** Whether to put this part into a build ourselves. */
    static boolean recommendable(Component p) {
        return wellKnown(p) && !(p.getType() == GPU
                && NOT_RECOMMENDED_GPU_BRANDS.stream().anyMatch(brand -> brand.equalsIgnoreCase(p.getBrand())));
    }

    private static boolean known(Object... values) {
        for (Object value : values) if (value == null) return false;
        return true;
    }
}
