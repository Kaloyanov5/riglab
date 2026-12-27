package github.kaloyanov5.riglab.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.rate-limit")
public record RateLimitProperties(Limit login, Limit register, Limit check, Limit generate, Limit suggest) {

    public record Limit(int max, Duration per) {}

    Limit limit(String rule) {
        return switch (rule) {
            case "login" -> login;
            case "register" -> register;
            case "check" -> check;
            case "generate" -> generate;
            case "suggest" -> suggest;
            default -> throw new IllegalArgumentException(rule);
        };
    }
}
