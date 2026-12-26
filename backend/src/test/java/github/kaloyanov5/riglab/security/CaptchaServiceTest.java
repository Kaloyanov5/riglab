package github.kaloyanov5.riglab.security;

import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.exception.ApiException;
import github.kaloyanov5.riglab.security.CaptchaVerifier.Answer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.client.ResourceAccessException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static github.kaloyanov5.riglab.dto.MessageCode.*;
import static org.assertj.core.api.Assertions.*;

class CaptchaServiceTest {

    private static final Answer REFUSED = new Answer(false, null, null, null, List.of("timeout-or-duplicate"));

    /** Behaves like Google: knows some tokens per secret and accepts each one once. */
    private static class FakeGoogle implements CaptchaVerifier {
        final Map<String, Answer> tokens = new HashMap<>();
        boolean down;

        @Override
        public Answer verify(String secret, String token) {
            if (down) throw new ResourceAccessException("down");
            Answer answer = tokens.remove(secret + "/" + token);
            return answer != null ? answer : REFUSED;
        }

        void v3(String token, double score, String action, String host) {
            tokens.put("secret3/" + token, new Answer(true, score, action, host, null));
        }

        void v2(String token) {
            tokens.put("secret2/" + token, new Answer(true, null, null, "localhost", null));
        }
    }

    private final FakeGoogle google = new FakeGoogle();
    private final CaptchaService service = new CaptchaService(config(true, "secret2"), google);
    private final MockHttpSession session = new MockHttpSession();

    private static CaptchaProperties config(boolean enabled, String v2Secret) {
        return new CaptchaProperties(enabled, "site3", "secret3", "site2", v2Secret, 0.5, List.of("localhost"));
    }

    private void send(String action, String v3, String v2) {
        var request = new MockHttpServletRequest();
        request.setSession(session);
        if (v3 != null) request.addHeader(CaptchaService.V3_HEADER, v3);
        if (v2 != null) request.addHeader(CaptchaService.V2_HEADER, v2);
        service.check(action, request);
    }

    private void refused(MessageCode code, String action, String v3, String v2) {
        assertThatThrownBy(() -> send(action, v3, v2))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getUserMessage().code()).isEqualTo(code));
    }

    @Test
    void aGoodScorePasses() {
        google.v3("t", 0.5, "login", "localhost");
        assertThatCode(() -> send("login", "t", null)).doesNotThrowAnyException();
    }

    @Test
    void aMissingInvalidOrReusedTokenIsRefused() {
        refused(CAPTCHA_FAILED, "login", null, null);
        refused(CAPTCHA_FAILED, "login", " ", null);
        refused(CAPTCHA_FAILED, "login", "made-up", null);
        google.v3("t", 0.9, "login", "localhost");
        send("login", "t", null);
        refused(CAPTCHA_FAILED, "login", "t", null);
    }

    @Test
    void aTokenForAnotherActionOrSiteIsRefused() {
        google.v3("a", 0.9, "register", "localhost");
        refused(CAPTCHA_FAILED, "login", "a", null);
        google.v3("b", 0.9, "login", "evil.example");
        refused(CAPTCHA_FAILED, "login", "b", null);
    }

    @Test
    void aLowScoreNeedsTheCheckbox() {
        google.v3("t", 0.4, "login", "localhost");
        refused(CAPTCHA_V2_REQUIRED, "login", "t", null);
        google.v2("box");
        assertThatCode(() -> send("login", null, "box")).doesNotThrowAnyException();
    }

    @Test
    void aFailedCheckboxCanBeRetriedButASolvedOneCountsOnce() {
        google.v3("t", 0.1, "login", "localhost");
        refused(CAPTCHA_V2_REQUIRED, "login", "t", null);
        refused(CAPTCHA_FAILED, "login", null, "wrong");
        google.v2("box");
        send("login", null, "box");
        google.v2("box2");
        refused(CAPTCHA_FAILED, "login", null, "box2");
    }

    @Test
    void theCheckboxCountsOnlyForTheActionThatAskedForIt() {
        google.v2("early");
        refused(CAPTCHA_FAILED, "login", null, "early");
        google.v3("t", 0.1, "login", "localhost");
        refused(CAPTCHA_V2_REQUIRED, "login", "t", null);
        google.v2("box");
        refused(CAPTCHA_FAILED, "register", null, "box");
    }

    @Test
    void aCheckboxTokenDoesNotWorkAsAScore() {
        google.v2("box");
        refused(CAPTCHA_FAILED, "login", "box", null);
    }

    @Test
    void whenGoogleIsDownTheRequestIsRefused() {
        google.down = true;
        refused(CAPTCHA_UNAVAILABLE, "login", "t", null);
    }

    @Test
    void theAdvisorWorksWithoutGoogleButNotWithABadToken() {
        var request = new MockHttpServletRequest();
        request.addHeader(CaptchaService.V3_HEADER, "unavailable");
        assertThatThrownBy(() -> service.checkIfReachable("generate", request)).isInstanceOf(ApiException.class);
        google.down = true;
        assertThatCode(() -> service.checkIfReachable("generate", request)).doesNotThrowAnyException();
    }

    @Test
    void whenOffNothingIsChecked() {
        var off = new CaptchaService(config(false, ""), google);
        assertThatCode(() -> off.check("login", new MockHttpServletRequest())).doesNotThrowAnyException();
    }

    @Test
    void theAppDoesNotStartWithTheCheckOnButKeysMissing() {
        assertThatThrownBy(() -> new CaptchaService(config(true, " "), google))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("CAPTCHA_ENABLED=false");
    }
}
