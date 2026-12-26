package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.performance.Resolution;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "What the visitor needs. Resolution, games and target matter only for gaming and streaming.")
public record RecommendationRequest(
        @NotNull @Min(100) @Max(20_000)
        @Schema(description = "Budget in euro", example = "1500")
        Integer budget,

        @NotNull
        @Schema(example = "GAMING")
        Use use,

        @Schema(description = "FHD if left out", example = "QHD")
        Resolution resolution,

        @Size(max = 5)
        @Schema(description = "Up to 5 game ids from /api/games. With none, all games count.", example = "[\"cs2\", \"cyberpunk-2077\"]")
        List<@NotNull @Size(max = 50) String> games,

        @Schema(description = "FPS worth paying for: 60, 144 or 240. 144 if left out.", example = "144")
        Integer target
) {
    public RecommendationRequest {
        if (resolution == null) resolution = Resolution.FHD;
        if (target == null) target = 144;
    }
}
