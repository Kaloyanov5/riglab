package github.kaloyanov5.riglab.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("app.captcha")
public record CaptchaProperties(
        boolean enabled,
        String v3SiteKey, String v3SecretKey,
        String v2SiteKey, String v2SecretKey,
        double threshold,
        List<String> hostnames
) {
    boolean hasAllKeys() {
        return filled(v3SiteKey) && filled(v3SecretKey) && filled(v2SiteKey) && filled(v2SecretKey);
    }

    private static boolean filled(String s) {
        return s != null && !s.isBlank();
    }
}
