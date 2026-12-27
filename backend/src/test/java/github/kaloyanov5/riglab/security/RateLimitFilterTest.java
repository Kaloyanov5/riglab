package github.kaloyanov5.riglab.security;

import github.kaloyanov5.riglab.security.RateLimitProperties.Limit;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter(
            new RateLimitProperties(new Limit(2, Duration.ofMinutes(1)), new Limit(1, Duration.ofMinutes(10)),
                    new Limit(3, Duration.ofMinutes(1)), new Limit(2, Duration.ofMinutes(1)),
                    new Limit(4, Duration.ofMinutes(1))),
            new ErrorWriter(JsonMapper.builder().build()));

    private MockHttpServletResponse call(String method, String path, String address) throws Exception {
        var request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.setRemoteAddr(address);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private int login(String address) throws Exception {
        return call("POST", "/api/auth/login", address).getStatus();
    }

    @Test
    void theLimitIsPerAddressAndPerRule() throws Exception {
        assertThat(login("a")).isEqualTo(200);
        assertThat(login("a")).isEqualTo(200);
        var refused = call("POST", "/api/auth/login", "a");
        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getContentAsString()).contains("TOO_MANY_REQUESTS", "\"seconds\":60");
        assertThat(refused.getHeader("Retry-After")).isEqualTo("60");
        assertThat(login("b")).isEqualTo(200);
        assertThat(call("POST", "/api/auth/register", "a").getStatus()).isEqualTo(200);
    }

    @Test
    void theCounterStartsAgainAfterTheWindow() throws Exception {
        Instant start = Instant.now();
        filter.clock = Clock.fixed(start, ZoneOffset.UTC);
        login("a");
        login("a");
        assertThat(login("a")).isEqualTo(429);
        filter.clock = Clock.fixed(start.plusSeconds(60), ZoneOffset.UTC);
        assertThat(login("a")).isEqualTo(200);
    }

    @Test
    void readingIsNotLimited() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertThat(call("GET", "/api/components", "a").getStatus()).isEqualTo(200);
        }
    }

    @Test
    void theAdvisorIsLimitedButItsExamplesAreNot() throws Exception {
        for (int i = 0; i < 2; i++) assertThat(call("POST", "/api/recommendations", "a").getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/recommendations", "a").getStatus()).isEqualTo(429);
        assertThat(call("GET", "/api/recommendations/examples", "a").getStatus()).isEqualTo(200);
    }

    @Test
    void suggestionsHaveTheirOwnLimit() throws Exception {
        for (int i = 0; i < 4; i++) assertThat(call("POST", "/api/recommendations/swaps", "a").getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/recommendations/swaps", "a").getStatus()).isEqualTo(429);
        assertThat(call("POST", "/api/recommendations", "a").getStatus()).isEqualTo(200);
    }

    @Test
    void bothCompatibilityChecksShareOneLimit() throws Exception {
        for (int i = 0; i < 3; i++) call("POST", "/api/builds/check-compatibility", "a");
        assertThat(call("POST", "/api/builds/check-compatibility/batch", "a").getStatus()).isEqualTo(429);
    }
}
