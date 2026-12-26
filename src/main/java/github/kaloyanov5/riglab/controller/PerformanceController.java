package github.kaloyanov5.riglab.controller;

import github.kaloyanov5.riglab.performance.PerformanceReport;
import github.kaloyanov5.riglab.performance.PerformanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Performance", description = "Estimated FPS")
public class PerformanceController {

    private final PerformanceService performance;

    @GetMapping("/api/performance")
    @Operation(summary = "Estimate average FPS per game and resolution for a processor and a graphics card")
    public PerformanceReport performance(@RequestParam long cpuId, @RequestParam long gpuId) {
        return performance.report(cpuId, gpuId);
    }
}
