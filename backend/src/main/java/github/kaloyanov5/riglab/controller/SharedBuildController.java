package github.kaloyanov5.riglab.controller;

import github.kaloyanov5.riglab.dto.SharedBuildResponse;
import github.kaloyanov5.riglab.service.BuildService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Kept apart from /api/builds, where everything about saved builds needs an account. */
@RestController
@RequiredArgsConstructor
@Tag(name = "Shared builds", description = "Builds that their owners made public by a link")
public class SharedBuildController {

    private final BuildService builds;

    @GetMapping("/api/shared/{token}")
    @Operation(summary = "Open a shared build")
    public SharedBuildResponse sharedBuild(@PathVariable String token) {
        return builds.getSharedBuild(token);
    }
}
