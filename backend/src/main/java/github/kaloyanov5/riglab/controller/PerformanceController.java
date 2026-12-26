package github.kaloyanov5.riglab.controller;

import github.kaloyanov5.riglab.performance.Games;
import github.kaloyanov5.riglab.performance.PerformanceReport;
import github.kaloyanov5.riglab.performance.PerformanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@Tag(name = "Performance", description = "Estimated FPS")
public class PerformanceController {

    public record GameName(String id, String name) {}

    private final PerformanceService performance;
    private final Games games;

    @GetMapping("/api/performance")
    @Operation(summary = "Estimate average FPS per game and resolution for a processor and a graphics card")
    public PerformanceReport performance(@RequestParam long cpuId, @RequestParam long gpuId,
                                         @RequestParam(required = false) Set<String> games) {
        return performance.report(cpuId, gpuId, games);
    }

    @GetMapping("/api/games")
    @Operation(summary = "The games we can estimate")
    public List<GameName> games() {
        return games.all().stream().map(g -> new GameName(g.id(), g.name())).toList();
    }
}
