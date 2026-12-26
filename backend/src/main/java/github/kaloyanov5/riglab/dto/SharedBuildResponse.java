package github.kaloyanov5.riglab.dto;

import github.kaloyanov5.riglab.entity.Build;
import github.kaloyanov5.riglab.entity.Component;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "What anyone with the link sees. It must not say whose build this is.")
public record SharedBuildResponse(
        String name,
        ComponentResponse cpu,
        ComponentResponse gpu,
        ComponentResponse motherboard,
        List<ComponentResponse> ramSticks,
        ComponentResponse psu,
        ComponentResponse pcCase,
        List<ComponentResponse> storageDevices,
        List<ComponentResponse> coolers,
        Integer totalPowerConsumption
) {
    public static SharedBuildResponse fromEntity(Build build) {
        return new SharedBuildResponse(build.getName(), part(build.getCpu()), part(build.getGpu()), part(build.getMotherboard()),
                parts(build.getRamSticks()), part(build.getPsu()), part(build.getPcCase()),
                parts(build.getStorageDevices()), parts(build.getCoolers()), BuildResponse.calculateTotalPower(build));
    }

    private static ComponentResponse part(Component part) {
        return part == null ? null : ComponentResponse.fromEntity(part);
    }

    private static List<ComponentResponse> parts(List<Component> parts) {
        return parts.stream().map(ComponentResponse::fromEntity).toList();
    }
}
