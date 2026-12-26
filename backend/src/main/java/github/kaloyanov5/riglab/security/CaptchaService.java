package github.kaloyanov5.riglab.security;

import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Google reCAPTCHA. The invisible v3 check gives every request a score. If the score is too low, the
 * server asks for the v2 checkbox and remembers in the session which action it asked for, so a solved
 * checkbox counts once and only for that action.
 */
@Slf4j
@Service
@EnableConfigurationProperties(CaptchaProperties.class)
public class CaptchaService {

    public static final String V3_HEADER = "X-Captcha-V3";
    public static final String V2_HEADER = "X-Captcha-V2";
    private static final String PENDING = "captcha.pending.";
    private static final int MAX_TOKEN_LENGTH = 6000;

    private final CaptchaProperties config;
    private final CaptchaVerifier google;

    public CaptchaService(CaptchaProperties config, CaptchaVerifier google) {
        this.config = config;
        this.google = google;
        if (!config.enabled()) {
            log.warn("reCAPTCHA is OFF. Use this only for tests and offline demos.");
        } else if (!config.hasAllKeys()) {
            throw new IllegalStateException("reCAPTCHA is on but its keys are missing. Set RECAPTCHA_V3_SITE_KEY, "
                    + "RECAPTCHA_V3_SECRET_KEY, RECAPTCHA_V2_SITE_KEY and RECAPTCHA_V2_SECRET_KEY, "
                    + "or CAPTCHA_ENABLED=false for tests and offline demos.");
        }
    }

    /** For actions that hold no account data: if Google cannot be reached, only the rate limit protects them. */
    public void checkIfReachable(String action, HttpServletRequest request) {
        try {
            check(action, request);
        } catch (ApiException ex) {
            if (ex.getUserMessage().code() != MessageCode.CAPTCHA_UNAVAILABLE) throw ex;
        }
    }

    /** Returns normally if the request may go on, otherwise throws the reason. */
    public void check(String action, HttpServletRequest request) {
        if (!config.enabled()) return;

        String v2Token = request.getHeader(V2_HEADER);
        if (v2Token != null && !v2Token.isBlank()) {
            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(PENDING + action) == null) {
                throw failed("a checkbox answer nobody asked for");
            }
            CaptchaVerifier.Answer answer = ask(config.v2SecretKey(), v2Token);
            if (!valid(answer)) throw failed("checkbox refused: " + answer);
            session.removeAttribute(PENDING + action);
            return;
        }

        CaptchaVerifier.Answer answer = ask(config.v3SecretKey(), request.getHeader(V3_HEADER));
        if (!valid(answer) || answer.score() == null || !action.equals(answer.action())) {
            throw failed("token refused: " + answer);
        }
        if (answer.score() < config.threshold()) {
            log.info("Low captcha score {} for {}", answer.score(), action);
            request.getSession().setAttribute(PENDING + action, true);
            throw new ApiException(HttpStatus.FORBIDDEN, MessageCode.CAPTCHA_V2_REQUIRED);
        }
    }

    private CaptchaVerifier.Answer ask(String secret, String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) throw failed("no usable token");
        try {
            CaptchaVerifier.Answer answer = google.verify(secret, token);
            if (answer != null) return answer;
        } catch (RestClientException ex) {
            log.warn("Google reCAPTCHA cannot be reached: {}", ex.getMessage());
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, MessageCode.CAPTCHA_UNAVAILABLE);
    }

    private boolean valid(CaptchaVerifier.Answer answer) {
        return answer.success() && config.hostnames().contains(answer.hostname());
    }

    private static ApiException failed(String why) {
        log.info("Captcha failed: {}", why);
        return new ApiException(HttpStatus.BAD_REQUEST, MessageCode.CAPTCHA_FAILED);
    }
}
