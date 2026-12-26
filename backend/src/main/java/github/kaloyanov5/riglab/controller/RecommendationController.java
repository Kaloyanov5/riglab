package github.kaloyanov5.riglab.controller;

import github.kaloyanov5.riglab.recommendation.Recommendation;
import github.kaloyanov5.riglab.recommendation.RecommendationRequest;
import github.kaloyanov5.riglab.recommendation.RecommendationService;
import github.kaloyanov5.riglab.recommendation.Suggestion;
import github.kaloyanov5.riglab.recommendation.SuggestionRequest;
import github.kaloyanov5.riglab.security.CaptchaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
@Tag(name = "Advisor", description = "Complete builds for a budget and a use")
public class RecommendationController {

    private final RecommendationService recommendations;
    private final CaptchaService captcha;

    @PostMapping
    @Operation(summary = "Suggest up to three compatible builds within a budget",
            description = "If nothing fits, the list is empty and \"minimum\" says how much the cheapest suitable build costs.")
    public Recommendation recommend(@Valid @RequestBody RecommendationRequest request, HttpServletRequest httpRequest) {
        captcha.checkIfReachable("generate", httpRequest);
        return recommendations.recommend(request);
    }

    @PostMapping("/swaps")
    @Operation(summary = "Suggest up to three swaps for a build",
            description = "If parts do not fit together, swaps that fix it. Otherwise swaps that make it faster for the same or less money.")
    public List<Suggestion> suggest(@Valid @RequestBody SuggestionRequest request) {
        return recommendations.suggest(request);
    }

    @GetMapping("/examples")
    @Operation(summary = "Ready examples for the home page")
    public List<Recommendation.Example> examples() {
        return recommendations.examples();
    }
}
