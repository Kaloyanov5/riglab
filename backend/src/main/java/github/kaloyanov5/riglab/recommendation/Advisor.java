package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.performance.Estimate;
import github.kaloyanov5.riglab.performance.Game;
import github.kaloyanov5.riglab.performance.PerformanceEstimator;
import github.kaloyanov5.riglab.recommendation.Recommendation.GameFps;
import github.kaloyanov5.riglab.recommendation.Recommendation.Kind;
import github.kaloyanov5.riglab.recommendation.Recommendation.Suggested;
import github.kaloyanov5.riglab.service.CompatibilityService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import static github.kaloyanov5.riglab.recommendation.BuildRules.*;

/** Scores the builds that fit the budget, picks up to three and says why. Works on loaded parts, without a database. */
class Advisor {

    private final BuildGenerator generator;
    private final List<Game> allGames;

    Advisor(List<Component> catalog, List<Game> allGames, CompatibilityService compatibility) {
        this.generator = new BuildGenerator(catalog, compatibility);
        this.allGames = allGames;
    }

    Recommendation recommend(RecommendationRequest request) {
        List<Candidate> basic = generator.candidates(request.use(), pair -> minimum(request.use(), pair));
        List<Candidate> comfortable = generator.candidates(request.use(), pair -> comfort(request.use(), pair));
        Double cheapest = basic.stream().mapToInt(Candidate::cents).min().stream().mapToObj(c -> c / 100.0).findFirst().orElse(null);

        List<Game> picked = !request.use().playsGames() || request.games() == null ? List.of()
                : allGames.stream().filter(g -> request.games().contains(g.id())).toList();
        Map<Kind, Candidate> chosen = choose(request, basic, comfortable, picked.isEmpty() ? allGames : picked);
        // The same question without the picks shows what the picks changed
        Map<Kind, Candidate> usual = picked.isEmpty() ? Map.of() : choose(request, basic, comfortable, allGames);

        Map<Candidate, List<Kind>> kinds = new LinkedHashMap<>();
        chosen.forEach((kind, build) -> kinds.computeIfAbsent(build, b -> new ArrayList<>()).add(kind));
        List<Suggested> builds = kinds.entrySet().stream()
                .map(e -> describe(request, e.getKey(), e.getValue(), chosen, usual, picked)).toList();
        return new Recommendation(builds, cheapest);
    }

    private Map<Kind, Candidate> choose(RecommendationRequest request, List<Candidate> basic,
                                        List<Candidate> comfortable, List<Game> games) {
        ToDoubleFunction<Candidate> score = c -> score(request, c, games);
        Map<Kind, Candidate> chosen = new EnumMap<>(Kind.class);
        List<Candidate> affordable = within(request.budget(), basic);
        if (affordable.isEmpty()) return chosen;

        double top = affordable.stream().mapToDouble(score).max().orElseThrow();
        chosen.put(Kind.FASTEST, cheapestReaching(top * SAME_SCORE, affordable, score));
        chosen.put(Kind.BEST_VALUE, cheapestReaching(top * VALUE_SHARE, affordable, score));

        List<Candidate> affordableComfort = within(request.budget(), comfortable);
        double comfortTop = affordableComfort.stream().mapToDouble(score).max().orElse(0);
        if (!affordableComfort.isEmpty() && comfortTop >= top * BALANCED_SHARE) {
            chosen.put(Kind.BALANCED, cheapestReaching(comfortTop * SAME_SCORE, affordableComfort, score));
        }
        return chosen;
    }

    private static List<Candidate> within(int budget, List<Candidate> builds) {
        return builds.stream().filter(b -> b.cents() <= budget * 100L).toList();
    }

    private static Candidate cheapestReaching(double wanted, List<Candidate> builds, ToDoubleFunction<Candidate> score) {
        return builds.stream().filter(b -> score.applyAsDouble(b) >= wanted)
                .min(Comparator.<Candidate>comparingInt(Candidate::cents).thenComparing(Comparator.comparingDouble(score).reversed()))
                .orElseThrow();
    }

    /** From 0 to 1, where 1 means that a faster part would make no useful difference. */
    private static double score(RecommendationRequest request, Candidate c, List<Game> games) {
        double cpu = c.cpu().getCpuDetails().getMultiCoreScore();
        return switch (request.use()) {
            case GAMING -> gamesScore(request, c, games);
            case STREAMING -> (1 - STREAMING_CPU_WEIGHT) * gamesScore(request, c, games)
                    + STREAMING_CPU_WEIGHT * Math.min(1, cpu / STREAMING_CPU_ENOUGH);
            case EDITING -> {
                double render = Math.min(1, cpu / EDITING_CPU_TOP);
                double effects = Math.min(1, c.gpu().getGpuDetails().getPerformanceScore() / EDITING_GPU_TOP);
                // As with games, the weaker side counts extra, so that a fast one cannot hide it
                yield (EDITING_CPU_WEIGHT * render + (1 - EDITING_CPU_WEIGHT) * effects + Math.min(render, effects)) / 2;
            }
            case OFFICE -> Math.min(1, cpu / OFFICE_CPU_ENOUGH);
        };
    }

    /** Average progress to the target, with the weakest game counted twice so that an easy game cannot hide it. */
    private static double gamesScore(RecommendationRequest request, Candidate c, List<Game> games) {
        double sum = 0, weakest = 1;
        for (Game game : games) {
            double progress = Math.min(1, (double) estimate(request, c, game).fps() / request.target());
            sum += progress;
            weakest = Math.min(weakest, progress);
        }
        return (sum + weakest) / (games.size() + 1);
    }

    private static Estimate estimate(RecommendationRequest request, Candidate c, Game game) {
        return PerformanceEstimator.estimate(game, c.cpu().getCpuDetails().getGamingScore(),
                c.gpu().getGpuDetails().getPerformanceScore(), request.resolution());
    }

    private Suggested describe(RecommendationRequest request, Candidate build, List<Kind> kinds,
                               Map<Kind, Candidate> chosen, Map<Kind, Candidate> usual, List<Game> picked) {
        List<Game> counted = picked.isEmpty() ? allGames : picked;
        List<Game> shown = !request.use().playsGames() ? List.of() : !picked.isEmpty() ? picked
                : allGames.stream().filter(g -> SAMPLE_GAMES.contains(g.id())).toList();
        List<GameFps> fps = shown.stream().map(g -> {
            Estimate e = estimate(request, build, g);
            return new GameFps(g.id(), g.name(), e.fps(), e.limitedBy());
        }).toList();

        List<Message> reasons = new ArrayList<>();
        List<Message> drawbacks = new ArrayList<>();
        Candidate fastest = chosen.get(Kind.FASTEST);
        double left = request.budget() - build.cents() / 100.0;
        int percent = (int) Math.round(100 * score(request, build, counted) / score(request, fastest, counted));

        if (kinds.contains(Kind.FASTEST)) {
            boolean targetReached = request.use().playsGames()
                    && counted.stream().allMatch(g -> estimate(request, build, g).fps() >= request.target());
            if (targetReached) {
                reasons.add(Message.of(MessageCode.REASON_TARGET, "target", request.target()));
            } else {
                reasons.add(Message.of(MessageCode.REASON_FASTEST));
            }
            if (left >= request.budget() * 0.1) reasons.add(Message.of(MessageCode.REASON_ENOUGH, "saved", left));
        } else if (kinds.contains(Kind.BEST_VALUE)) {
            reasons.add(Message.of(MessageCode.REASON_VALUE, "percent", percent,
                    "saved", (fastest.cents() - build.cents()) / 100.0));
        }
        if (kinds.contains(Kind.BALANCED)) {
            reasons.add(Message.of(MessageCode.REASON_COMFORT, "ram", build.ramGb(),
                    "storage", size(build.storage().getStorageDetails().getCapacityGb()),
                    "wattage", build.psu().getPsuDetails().getWattage()));
            if (percent < 97) drawbacks.add(Message.of(MessageCode.DRAWBACK_SLOWER, "percent", 100 - percent));
        }

        switch (request.use()) {
            case OFFICE -> {
                if (build.gpu() == null) reasons.add(Message.of(MessageCode.REASON_NO_GPU, "cpu", build.cpu().getName()));
            }
            case EDITING -> reasons.add(Message.of(MessageCode.REASON_EDITING,
                    "threads", build.cpu().getCpuDetails().getThreads(), "ram", build.ramGb()));
            case STREAMING -> reasons.add(Message.of(MessageCode.REASON_STREAMING,
                    "cores", build.cpu().getCpuDetails().getCores()));
            case GAMING -> { }
        }

        if (!picked.isEmpty()) {
            reasons.add(aboutPicks(build, usual.get(kinds.getFirst()), fps));
            fps.stream().filter(g -> g.fps() < request.target() * FAR_FROM_TARGET)
                    .min(Comparator.comparingInt(GameFps::fps))
                    .ifPresent(g -> drawbacks.add(Message.of(MessageCode.DRAWBACK_FAR, "game", g.name(), "target", request.target())));
        }
        if (request.use().playsGames() && !kinds.contains(Kind.BALANCED) && chosen.containsKey(Kind.BALANCED)
                && build.ramGb() < chosen.get(Kind.BALANCED).ramGb()) {
            drawbacks.add(Message.of(MessageCode.DRAWBACK_RAM, "ram", build.ramGb()));
        }
        return new Suggested(kinds, build.toRequest(), build.cents() / 100.0, fps, reasons, drawbacks);
    }

    /** How the picked games shaped the build: against the same kind of build for all games, or else through the slowest one. */
    private static Message aboutPicks(Candidate build, Candidate usual, List<GameFps> fps) {
        if (usual != null) {
            int cpu = Candidate.price(build.cpu()) - Candidate.price(usual.cpu());
            int gpu = Candidate.price(build.gpu()) - Candidate.price(usual.gpu());
            if (cpu > 0 && gpu <= 0) return Message.of(MessageCode.REASON_MORE_CPU, "cpu", build.cpu().getName());
            if (gpu > 0 && cpu <= 0) return Message.of(MessageCode.REASON_MORE_GPU, "gpu", build.gpu().getName());
        }
        GameFps slowest = fps.stream().min(Comparator.comparingInt(GameFps::fps)).orElseThrow();
        return switch (slowest.limitedBy()) {
            case CPU -> Message.of(MessageCode.REASON_CPU_LIMIT, "game", slowest.name());
            case GPU -> Message.of(MessageCode.REASON_GPU_SHARE, "game", slowest.name(),
                    "percent", Math.round(100f * Candidate.price(build.gpu()) / build.cents()));
            case BALANCED -> Message.of(MessageCode.REASON_EVEN, "game", slowest.name());
        };
    }

    private static String size(int gb) {
        return gb >= 1000 && gb % 1000 == 0 ? gb / 1000 + " TB" : gb + " GB";
    }
}
