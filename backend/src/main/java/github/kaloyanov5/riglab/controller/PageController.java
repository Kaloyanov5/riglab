package github.kaloyanov5.riglab.controller;

import github.kaloyanov5.riglab.security.CaptchaProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/** Serves the React app for its own addresses, so reloading or opening a link to any page works. */
@Controller
@RequiredArgsConstructor
public class PageController {

    private final CaptchaProperties captcha;

    @GetMapping({"/", "/configurator", "/catalog", "/catalog/{id}", "/compare", "/login", "/builds", "/admin",
            "/privacy", "/credits", "/results", "/shared/{token}"})
    public String app() {
        return "forward:/index.html";
    }

    /** Public settings the browser needs. The site keys are public by design; secrets never leave the server. */
    @GetMapping("/api/config")
    @ResponseBody
    public Map<String, Object> config() {
        return captcha.enabled()
                ? Map.of("captcha", Map.of("v3SiteKey", captcha.v3SiteKey(), "v2SiteKey", captcha.v2SiteKey()))
                : Map.of();
    }
}
