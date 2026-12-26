package github.kaloyanov5.riglab.dto;

import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request to log in")
public record LoginRequest(
        @NotBlank
        @Schema(description = "Username", example = "alice")
        @Size(max = 100) String username,

        @NotBlank
        @Schema(description = "Password", example = "secret123")
        @Size(max = 100) String password
) {}
