package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.recommendation.BuildRules.Needs;
import github.kaloyanov5.riglab.recommendation.Suggestion.Change;
import github.kaloyanov5.riglab.recommendation.Suggestion.FpsChange;
import github.kaloyanov5.riglab.service.CompatibilityService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static github.kaloyanov5.riglab.recommendation.BuildRules.*;

/**
 * Looks for swaps in the visitor's own build. If parts do not fit together, swaps that fix it. Otherwise a faster
 * processor or graphics card for the same money, paid for by a cheaper part elsewhere if need be.
 * Works on loaded parts, without a database.
 */
class Suggester {

    /** A place in the build. All memory sticks count as one, because they should be the same. */
    enum Slot {
        CPU, GPU, MOTHERBOARD, RAM, STORAGE_1, STORAGE_2, PSU, CASE, COOLER;

        ComponentType type() {
            return this == STORAGE_1 || this == STORAGE_2 ? ComponentType.STORAGE : ComponentType.valueOf(name());
        }

        List<Component> in(Build b) {
            return switch (this) {
                case CPU -> one(b.getCpu());
                case GPU -> one(b.getGpu());
                case MOTHERBOARD -> one(b.getMotherboard());
                case RAM -> b.getRamSticks();
                case STORAGE_1 -> one(b.getStorage1());
                case STORAGE_2 -> one(b.getStorage2());
                case PSU -> one(b.getPsu());
                case CASE -> one(b.getPcCase());
                case COOLER -> one(b.getCooler());
            };
        }

        private static List<Component> one(Component part) {
            return part == null ? List.of() : List.of(part);
        }

        void put(Build b, Component part) {
            switch (this) {
                case CPU -> b.setCpu(part);
                case GPU -> b.setGpu(part);
                case MOTHERBOARD -> b.setMotherboard(part);
                case RAM -> b.setRamSticks(Collections.nCopies(sticks(b), part));
                case STORAGE_1 -> b.setStorage1(part);
                case STORAGE_2 -> b.setStorage2(part);
                case PSU -> b.setPsu(part);
                case CASE -> b.setPcCase(part);
                case COOLER -> b.setCooler(part);
            }
        }

        /** As many as now, unless the motherboard has no room for them. */
        private static int sticks(Build b) {
            int now = b.getRamSticks().size();
            Component board = b.getMotherboard();
            Integer room = board == null || board.getMotherboardDetails() == null ? null : board.getMotherboardDetails().getRamSlots();
            return room == null ? now : Math.clamp(room, 1, now);
        }
    }

    private record Swap(Slot slot, Component to) {}

    /** The build after some swaps. The first swap is the one that makes it faster. */
    private record Option(Build build, List<Swap> swaps, int cents, double score) {}

    private final Map<ComponentType, List<Component>> parts;
    private final CompatibilityService compatibility;

    Suggester(List<Component> catalog, CompatibilityService compatibility) {
        this.compatibility = compatibility;
        this.parts = catalog.stream().filter(BuildGenerator::recommendable)
                .sorted(Comparator.comparingInt(Candidate::price)).collect(Collectors.groupingBy(Component::getType));
    }

    List<Suggestion> suggest(Build build, Goal goal) {
        List<Message> problems = problems(build);
        return problems.isEmpty() ? improvements(build, goal) : fixes(build, goal, problems);
    }

    /** A missing display output is a problem only once everything required has been chosen. */
    private List<Message> problems(Build b) {
        boolean complete = b.getCpu() != null && b.getMotherboard() != null && !b.getRamSticks().isEmpty()
                && b.getPsu() != null && b.getPcCase() != null;
        return complete ? compatibility.checkCompleteBuild(b) : compatibility.checkBuildCompatibility(b);
    }

    // Faster for the same money

    private List<Suggestion> improvements(Build build, Goal goal) {
        if (!canScore(build, goal)) return List.of();
        List<Option> found = new ArrayList<>();
        for (Slot main : List.of(Slot.CPU, Slot.GPU)) {
            Component now = main.in(build).stream().findFirst().orElse(null);
            if (now == null || now.getPrice() == null) continue;
            for (Component faster : of(main)) {
                if (faster.getId().equals(now.getId())) continue;
                Swap swap = new Swap(main, faster);
                // Swaps elsewhere can only slow this down, so if it is no faster by itself, nothing helps
                if (!isFaster(build, after(build, swap), goal)) continue;
                int extra = Candidate.price(faster) - Candidate.price(now);
                if (extra <= 0) {
                    addIfGood(found, build, goal, swap);
                } else {
                    for (Slot donor : Slot.values()) {
                        if (donor != main) addPaidFor(found, build, goal, swap, extra, donor);
                    }
                }
            }
        }
        return best(found).stream().map(o -> describe(build, o, goal, List.of())).toList();
    }

    /** Adds the swap together with each cheaper part in another place that saves enough for it. */
    private void addPaidFor(List<Option> found, Build build, Goal goal, Swap swap, int extra, Slot donor) {
        List<Component> now = donor.in(build);
        if (now.isEmpty() || now.stream().anyMatch(p -> p.getPrice() == null)) return;
        for (Component cheaper : of(donor)) {
            if (cents(now) - now.size() * Candidate.price(cheaper) < extra) break;
            addIfGood(found, build, goal, swap, new Swap(donor, cheaper));
        }
    }

    private void addIfGood(List<Option> found, Build build, Goal goal, Swap... swaps) {
        Build after = after(build, swaps);
        if (isFaster(build, after, goal) && isSound(build, after, goal.use()) && problems(after).isEmpty()) {
            found.add(option(after, goal, List.of(swaps)));
        }
    }

    private static boolean isFaster(Build before, Build after, Goal goal) {
        return goal.score(after.getCpu(), after.getGpu()) >= goal.score(before.getCpu(), before.getGpu()) * WORTH_SWAPPING
                && (!goal.use().playsGames() || goal.averageFps(after.getCpu(), after.getGpu())
                >= goal.averageFps(before.getCpu(), before.getGpu()) * WORTH_SWAPPING);
    }

    /** For each faster part the way to pay for it that costs least elsewhere, then the fastest, then cheaper ones. */
    private static List<Option> best(List<Option> found) {
        Map<Component, Option> byPart = new HashMap<>();
        Comparator<Option> better = Comparator.comparingDouble(Option::score)
                .thenComparing(o -> -o.swaps().size()).thenComparingInt(Option::cents);
        for (Option option : found) {
            byPart.merge(option.swaps().getFirst().to(), option, (a, b) -> better.compare(a, b) >= 0 ? a : b);
        }
        List<Option> chosen = new ArrayList<>();
        byPart.values().stream().sorted(Comparator.comparingDouble(Option::score).reversed().thenComparingInt(Option::cents))
                .forEach(option -> {
                    boolean cheaperThanAll = chosen.stream().allMatch(c -> option.cents() < c.cents());
                    if (chosen.size() < MAX_SUGGESTIONS && cheaperThanAll) chosen.add(option);
                });
        return chosen;
    }

    // Fixing what does not fit

    private List<Suggestion> fixes(Build build, Goal goal, List<Message> problems) {
        Set<MessageCode> codes = codes(problems);
        List<Option> whole = new ArrayList<>(), partial = new ArrayList<>();
        for (Slot slot : Slot.values()) {
            // An empty place needs filling only when there is nothing to plug the monitor into
            if (slot.in(build).isEmpty() && !(slot == Slot.GPU && codes.contains(MessageCode.NO_DISPLAY_OUTPUT))) continue;
            List<Component> solving = new ArrayList<>(), helping = new ArrayList<>();
            for (Component part : of(slot)) {
                List<Message> left = problems(after(build, new Swap(slot, part)));
                if (left.isEmpty()) solving.add(part);
                else if (left.size() < problems.size() && codes.containsAll(codes(left))) helping.add(part);
            }
            if (!solving.isEmpty()) whole.add(replacement(build, goal, slot, solving));
            else if (!helping.isEmpty()) partial.add(replacement(build, goal, slot, helping));
        }
        double before = canScore(build, goal) ? goal.score(build.getCpu(), build.getGpu()) : 0;
        // Those that cost no speed first, then the cheapest
        return (whole.isEmpty() ? partial : whole).stream()
                .sorted(Comparator.<Option, Boolean>comparing(o -> o.score() < before * SAME_SCORE)
                        .thenComparingInt(o -> o.cents() - cents(allOf(build))))
                .limit(MAX_SUGGESTIONS)
                .map(o -> describe(build, o, goal, problems)).toList();
    }

    /** Of the parts that would fit, the cheapest that is no step down. */
    private Option replacement(Build build, Goal goal, Slot slot, List<Component> fitting) {
        List<Component> sound = fitting.stream().filter(p -> isSound(build, after(build, new Swap(slot, p)), goal.use())).toList();
        List<Component> pool = sound.isEmpty() ? fitting : sound;
        List<Component> now = slot.in(build);
        Component chosen = pool.getFirst();
        if (!now.isEmpty() && now.getFirst().getType() == slot.type()) {
            double limit = now.getFirst().getPrice() == null ? Double.MAX_VALUE : cents(now) * FIX_PRICE_LIMIT;
            List<Component> affordable = pool.stream()
                    .filter(p -> cents(slot.in(after(build, new Swap(slot, p)))) <= limit).toList();
            chosen = affordable.stream()
                    .filter(p -> isNoStepDown(slot, now, slot.in(after(build, new Swap(slot, p))))).findFirst()
                    .or(() -> affordable.stream().max(Comparator.comparingDouble(Suggester::speed)
                            .thenComparing(Comparator.comparingInt(Candidate::price).reversed())))
                    .orElse(chosen);
        }
        Swap swap = new Swap(slot, chosen);
        return option(after(build, swap), goal, List.of(swap));
    }

    private static boolean isNoStepDown(Slot slot, List<Component> before, List<Component> after) {
        return switch (slot) {
            case CPU, GPU -> speed(after.getFirst()) >= speed(before.getFirst()) * SAME_SCORE;
            case RAM -> gigabytes(after) >= gigabytes(before);
            case STORAGE_1, STORAGE_2 -> gigabytes(after) >= gigabytes(before)
                    && (isHardDisk(before.getFirst()) || !isHardDisk(after.getFirst()));
            default -> true;
        };
    }

    // Shared

    /**
     * The compatibility check allows what works on paper. A suggestion also keeps the reserves that the advisor
     * keeps, unless the visitor's own choice already went without them.
     */
    private boolean isSound(Build before, Build after, Use use) {
        int watts = watts(after.getCpu()), wattsBefore = watts(before.getCpu());
        boolean calmer = watts <= wattsBefore;

        Component cooler = after.getCooler();
        if (cooler != null && !(calmer && cooler == before.getCooler())) {
            Integer max = cooler.getCoolerDetails() == null ? null : cooler.getCoolerDetails().getMaxTdp();
            if (max == null || max < watts * COOLER_HEADROOM) return false;
        }
        Component board = after.getMotherboard();
        if (board != null && !(calmer && board == before.getMotherboard()) && board.getMotherboardDetails() != null) {
            String chipset = board.getMotherboardDetails().getChipset();
            if (chipset != null && ENTRY_CHIPSETS.contains(chipset.toUpperCase()) && watts > ENTRY_BOARD_MAX_WATTS) return false;
        }
        Needs needs = minimum(use, (cents(Slot.CPU.in(after)) + cents(Slot.GPU.in(after))) / 100.0);
        Component psu = after.getPsu();
        int draw = compatibility.calculateTotalPowerConsumption(after);
        if (psu != null && !(psu == before.getPsu() && draw <= compatibility.calculateTotalPowerConsumption(before))) {
            Integer wattage = psu.getPsuDetails() == null ? null : psu.getPsuDetails().getWattage();
            if (wattage == null || wattage < draw * needs.psuHeadroom()) return false;
        }
        if (gigabytes(after.getRamSticks()) < Math.min(needs.ramGb(), gigabytes(before.getRamSticks()))) return false;
        if (!keepsStorage(before.getStorageDevices(), after.getStorageDevices(), needs)) return false;
        return isPaired(after) || !isPaired(before);
    }

    /** One drive may shrink to what the use needs. With two, the visitor wanted the space. */
    private static boolean keepsStorage(List<Component> before, List<Component> after, Needs needs) {
        for (int i = 0; i < before.size(); i++) {
            Component was = before.get(i), is = after.get(i);
            if (was == is) continue;
            if (isHardDisk(is) && !isHardDisk(was)) return false;
            int wanted = gigabytes(List.of(was));
            if (gigabytes(List.of(is)) < (before.size() == 1 ? Math.min(needs.storageGb(), wanted) : wanted)) return false;
        }
        return true;
    }

    private static boolean isPaired(Build b) {
        return b.getCpu() == null || b.getGpu() == null
                || cents(Slot.CPU.in(b)) >= cents(Slot.GPU.in(b)) * MIN_CPU_TO_GPU_PRICE;
    }

    /** An admin may have added parts without scores. */
    private static boolean canScore(Build b, Goal goal) {
        if (b.getCpu() == null || b.getCpu().getCpuDetails() == null || b.getCpu().getCpuDetails().getGamingScore() == null
                || b.getCpu().getCpuDetails().getMultiCoreScore() == null) return false;
        if (b.getGpu() == null) return !goal.use().playsGames();
        return b.getGpu().getGpuDetails() != null && b.getGpu().getGpuDetails().getPerformanceScore() != null;
    }

    private static Option option(Build after, Goal goal, List<Swap> swaps) {
        return new Option(after, swaps, cents(allOf(after)), canScore(after, goal) ? goal.score(after.getCpu(), after.getGpu()) : 0);
    }

    private Suggestion describe(Build before, Option option, Goal goal, List<Message> problems) {
        Build after = option.build();
        List<Change> changes = option.swaps().stream().map(s -> {
            List<Component> was = s.slot().in(before), is = s.slot().in(after);
            // Unlike sticks are named by the first one
            return new Change(s.slot().type(), was.isEmpty() ? null : was.getFirst().getName(), was.size(),
                    is.getFirst().getName(), is.size());
        }).toList();
        boolean priced = option.swaps().stream().flatMap(s -> s.slot().in(before).stream()).allMatch(p -> p.getPrice() != null);
        Double priceChange = priced ? (option.cents() - cents(allOf(before))) / 100.0 : null;

        FpsChange fps = null;
        Integer percent = null;
        if (canScore(before, goal) && canScore(after, goal)) {
            if (goal.use().playsGames()) {
                fps = new FpsChange((int) Math.round(goal.averageFps(before.getCpu(), before.getGpu())),
                        (int) Math.round(goal.averageFps(after.getCpu(), after.getGpu())));
            } else {
                percent = (int) Math.round(100 * (option.score() / goal.score(before.getCpu(), before.getGpu()) - 1));
            }
        }
        List<Message> left = problems(after);
        List<Message> solved = problems.stream().filter(p -> !codes(left).contains(p.code())).toList();
        return new Suggestion(changes, request(after), priceChange, fps, percent, solved, left.isEmpty());
    }

    private static BuildRequest request(Build b) {
        return new BuildRequest(null, id(b.getCpu()), id(b.getGpu()), id(b.getMotherboard()), ids(b.getRamSticks()),
                id(b.getPsu()), id(b.getPcCase()), ids(b.getStorageDevices()), ids(b.getCoolers()));
    }

    private static Long id(Component part) {
        return part == null ? null : part.getId();
    }

    private static List<Long> ids(List<Component> parts) {
        return parts.isEmpty() ? null : parts.stream().map(Component::getId).toList();
    }

    private static Build after(Build build, Swap... swaps) {
        Build copy = new Build();
        copy.setCpu(build.getCpu());
        copy.setGpu(build.getGpu());
        copy.setMotherboard(build.getMotherboard());
        copy.setRamSticks(build.getRamSticks());
        copy.setStorageDevices(build.getStorageDevices());
        copy.setPsu(build.getPsu());
        copy.setPcCase(build.getPcCase());
        copy.setCooler(build.getCooler());
        for (Swap swap : swaps) swap.slot().put(copy, swap.to());
        return copy;
    }

    private List<Component> of(Slot slot) {
        return parts.getOrDefault(slot.type(), List.of());
    }

    private static List<Component> allOf(Build b) {
        List<Component> all = new ArrayList<>();
        for (Slot slot : Slot.values()) all.addAll(slot.in(b));
        return all;
    }

    private static Set<MessageCode> codes(List<Message> messages) {
        return messages.stream().map(Message::code).collect(Collectors.toSet());
    }

    private static int cents(List<Component> parts) {
        return parts.stream().filter(p -> p.getPrice() != null).mapToInt(Candidate::price).sum();
    }

    private static int watts(Component part) {
        return part == null || part.getPowerConsumption() == null ? 0 : part.getPowerConsumption();
    }

    private static double speed(Component part) {
        Integer speed = part.getCpuDetails() != null ? part.getCpuDetails().getGamingScore()
                : part.getGpuDetails() != null ? part.getGpuDetails().getPerformanceScore() : null;
        return speed == null ? 0 : speed;
    }

    /** Of memory or of drives. */
    private static int gigabytes(List<Component> parts) {
        return parts.stream().map(p -> p.getRamDetails() != null ? p.getRamDetails().getCapacityGb()
                : p.getStorageDetails() != null ? p.getStorageDetails().getCapacityGb() : null)
                .filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
    }

    private static boolean isHardDisk(Component drive) {
        return drive.getStorageDetails() != null && "HDD".equalsIgnoreCase(drive.getStorageDetails().getStorageType());
    }
}
