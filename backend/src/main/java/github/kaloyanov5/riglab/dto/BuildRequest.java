package github.kaloyanov5.riglab.dto;

import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Request to create or update a PC build configuration")
public record BuildRequest(
        @NotBlank(groups = Saving.class)
        @Schema(description = "Name for this build", example = "Gaming Beast")
        @Size(max = 100)
        String name,

        @NotNull(groups = Saving.class)
        @Schema(description = "CPU component ID", example = "1")
        Long cpuId,

        @Schema(description = "GPU component ID (optional for integrated graphics)", example = "2")
        Long gpuId,

        @NotNull(groups = Saving.class)
        @Schema(description = "Motherboard component ID", example = "3")
        Long motherboardId,

        @NotNull(groups = Saving.class)
        @Schema(description = "List of RAM component IDs (1-4, may repeat the same SKU for kits)", example = "[4, 4]")
        @Size(min = 1, max = 4)
        List<@NotNull Long> ramIds,

        @NotNull(groups = Saving.class)
        @Schema(description = "PSU component ID", example = "6")
        Long psuId,

        @NotNull(groups = Saving.class)
        @Schema(description = "Case component ID", example = "7")
        Long caseId,

        @Schema(description = "List of storage component IDs (up to 2)")
        @Size(max = 2)
        List<@NotNull Long> storageIds,

        @Schema(description = "List of cooler component IDs (currently 0-1)")
        @Size(max = 1)
        List<@NotNull Long> coolerIds
) {
    /** Rules only for saving: while a build is being put together, any part may be missing. */
    public interface Saving {}
}
