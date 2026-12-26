package github.kaloyanov5.riglab.performance;

import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import github.kaloyanov5.riglab.exception.ResourceNotFoundException;
import github.kaloyanov5.riglab.performance.PerformanceReport.GameEstimates;
import github.kaloyanov5.riglab.service.ComponentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PerformanceService {

    private final ComponentService components;
    private final Games games;

    /** @param only ids of the games to look at; null or empty for all */
    @Transactional(readOnly = true)
    public PerformanceReport report(long cpuId, long gpuId, Set<String> only) {
        Component cpu = part(cpuId, ComponentType.CPU);
        Component gpu = part(gpuId, ComponentType.GPU);
        return report(cpu.getCpuDetails() == null ? null : cpu.getCpuDetails().getGamingScore(),
                gpu.getGpuDetails() == null ? null : gpu.getGpuDetails().getPerformanceScore(), only);
    }

    /** Parts added by an admin may have no score; then there is nothing to estimate from. */
    PerformanceReport report(Integer gamingScore, Integer performanceScore, Set<String> only) {
        if (gamingScore == null || performanceScore == null) return new PerformanceReport(List.of(), Map.of());

        List<GameEstimates> estimates = games.all().stream()
                .filter(game -> only == null || only.isEmpty() || only.contains(game.id())).map(game -> {
            Map<Resolution, Estimate> perResolution = new EnumMap<>(Resolution.class);
            for (Resolution r : Resolution.values()) {
                perResolution.put(r, PerformanceEstimator.estimate(game, gamingScore, performanceScore, r));
            }
            return new GameEstimates(game.id(), game.name(), game.quality(), perResolution);
        }).toList();

        Map<Resolution, Estimate.Limit> overall = new EnumMap<>(Resolution.class);
        for (Resolution r : Resolution.values()) {
            overall.put(r, PerformanceEstimator.overall(estimates.stream().map(g -> g.estimates().get(r)).toList()));
        }
        return new PerformanceReport(estimates, overall);
    }

    private Component part(long id, ComponentType type) {
        Component part = components.getComponentEntity(id);
        if (part.getType() != type) throw new ResourceNotFoundException(MessageCode.COMPONENT_NOT_FOUND);
        return part;
    }
}
