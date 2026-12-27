package github.kaloyanov5.riglab.security;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits how often one address may call the endpoints worth abusing. Each address has a counter per
 * rule that starts again when its time window ends. Counters live in memory, so a restart clears them.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int CLEANUP_AT = 10_000;

    private record Window(long endsAt, int count) {}

    private final RateLimitProperties limits;
    private final ErrorWriter errors;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    Clock clock = Clock.systemUTC();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String rule = ruleFor(request);
        if (rule != null) {
            // The socket address, not X-Forwarded-For: anyone can invent that header
            long waitMillis = count(rule + "|" + request.getRemoteAddr(), limits.limit(rule));
            if (waitMillis > 0) {
                long seconds = Math.max(1, Duration.ofMillis(waitMillis + 999).toSeconds());
                response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
                errors.write(response, HttpStatus.TOO_MANY_REQUESTS,
                        Message.of(MessageCode.TOO_MANY_REQUESTS, "seconds", seconds));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static String ruleFor(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) return null;
        String path = request.getServletPath();
        if (path.startsWith("/api/auth/login")) return "login";
        if (path.startsWith("/api/auth/register")) return "register";
        if (path.startsWith("/api/builds/check-compatibility")) return "check";
        if (path.startsWith("/api/recommendations/swaps")) return "suggest";
        if (path.startsWith("/api/recommendations")) return "generate";
        return null;
    }

    /** Counts one call. Returns 0 if it is allowed, otherwise the milliseconds until the window ends. */
    private long count(String key, RateLimitProperties.Limit limit) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_AT) windows.values().removeIf(w -> w.endsAt() <= now);
        Window window = windows.compute(key, (k, w) -> w == null || w.endsAt() <= now
                ? new Window(now + limit.per().toMillis(), 1)
                : new Window(w.endsAt(), w.count() + 1));
        return window.count() > limit.max() ? window.endsAt() - now : 0;
    }
}
