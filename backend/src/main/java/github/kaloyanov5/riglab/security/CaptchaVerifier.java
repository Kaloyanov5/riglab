package github.kaloyanov5.riglab.security;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Asks Google about a token. An interface so tests can answer instead of Google. */
public interface CaptchaVerifier {

    /** @throws org.springframework.web.client.RestClientException if Google cannot be reached */
    Answer verify(String secret, String token);

    record Answer(boolean success, Double score, String action, String hostname,
                  @JsonProperty("error-codes") List<String> errorCodes) {}
}
