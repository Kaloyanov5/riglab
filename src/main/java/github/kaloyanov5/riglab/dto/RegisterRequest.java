package github.kaloyanov5.riglab.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to register a new user account")
public record RegisterRequest(
        @NotBlank
        @Size(min = 3, max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_.-]+$")
        @Schema(description = "Username", example = "alice")
        String username,

        @NotBlank
        @Size(min = 6, max = 72)
        @Schema(description = "Password (min 6 chars)", example = "secret123")
        String password
) {}
