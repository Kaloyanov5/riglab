package github.kaloyanov5.riglab.config;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.security.ErrorWriter;
import java.util.List;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import github.kaloyanov5.riglab.entity.Role;
import github.kaloyanov5.riglab.entity.User;
import github.kaloyanov5.riglab.repository.UserRepository;
import github.kaloyanov5.riglab.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Everything comes from this server, except Google's reCAPTCHA and part photos an admin links to. */
    private static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://www.google.com/recaptcha/ https://www.gstatic.com/recaptcha/",
            "frame-src https://www.google.com/recaptcha/ https://recaptcha.google.com/recaptcha/",
            "connect-src 'self' https://www.google.com/recaptcha/",
            "img-src 'self' data: https:",
            "style-src 'self' 'unsafe-inline'",
            "object-src 'none'", "base-uri 'self'", "form-action 'self'", "frame-ancestors 'none'");

    @Value("${app.admin.username}")
    private String adminUsername;

    @Value("${app.admin.password}")
    private String adminPassword;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService userDetailsService,
                                                            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens)));
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, CsrfTokenRepository csrfTokens, ErrorWriter errors) throws Exception {
        http
                // The token travels in a cookie the React app reads and sends back as a header
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CSP)))
                .authorizeHttpRequests(auth -> auth
                        // Auth endpoints are public
                        .requestMatchers("/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/auth/me", "/api/auth/logout").permitAll()

                        // Admin-only API mutations (the admin page itself is public: it holds no data
                        // and sends anyone who is not an admin to the login page)
                        .requestMatchers(HttpMethod.POST, "/api/components/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/components/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/components/**").hasRole("ADMIN")

                        // Compatibility check is public — anyone can validate before saving
                        .requestMatchers(HttpMethod.POST, "/api/builds/check-compatibility",
                                "/api/builds/check-compatibility/**").permitAll()

                        // Saved builds are private: any user may save, only admins list everyone's,
                        // and BuildService checks ownership of single builds
                        .requestMatchers(HttpMethod.POST, "/api/builds").authenticated()
                        .requestMatchers("/api/builds").hasRole("ADMIN")
                        .requestMatchers("/api/builds/**").authenticated()

                        // Everything else (static pages, GET catalog, swagger) is public
                        .anyRequest().permitAll()
                )
                // JSON errors instead of a redirect to a login form
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> errors.write(response,
                                HttpStatus.UNAUTHORIZED, Message.of(MessageCode.LOGIN_REQUIRED)))
                        .accessDeniedHandler((request, response, e) -> errors.write(response, HttpStatus.FORBIDDEN,
                                Message.of(e instanceof CsrfException ? MessageCode.CSRF_INVALID : MessageCode.FORBIDDEN))))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable());

        return http.build();
    }

    /**
     * Seeds the configured admin user on startup if no admin exists yet.
     */
    @Bean
    public CommandLineRunner adminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepository.findByUsername(adminUsername).isEmpty()) {
                User admin = new User();
                admin.setUsername(adminUsername);
                admin.setPasswordHash(passwordEncoder.encode(adminPassword));
                admin.setRole(Role.ADMIN);
                userRepository.save(admin);
            }
        };
    }
}
