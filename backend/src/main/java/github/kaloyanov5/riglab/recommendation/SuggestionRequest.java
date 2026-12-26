package github.kaloyanov5.riglab.recommendation;

import github.kaloyanov5.riglab.dto.BuildRequest;
import github.kaloyanov5.riglab.performance.Resolution;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "A build, complete or not, and what it is for. The rest means the same as when asking for builds.")
public record SuggestionRequest(
        @NotNull @Valid BuildRequest build,
        @NotNull Use use,
        Resolution resolution,
        @Size(max = 5) List<@NotNull @Size(max = 50) String> games,
        Integer target
) {
    public SuggestionRequest {
        if (resolution == null) resolution = Resolution.FHD;
        if (target == null) target = 144;
    }
}
