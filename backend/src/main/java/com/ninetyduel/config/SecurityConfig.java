package com.ninetyduel.config;

import com.ninetyduel.security.AuthRateLimitFilter;
import com.ninetyduel.security.InternalApiKeyFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import com.ninetyduel.security.JwtAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.authorization.AuthorizationDecision;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final Environment environment;

    @Value("${app.internal.api-key:}")
    private String internalApiKey;

    @Value("${app.auth.rate-limit-per-minute:10}")
    private int authRateLimitPerMinute;

    /** Browser origins allowed to call the API (the web app at ninetyduel.com/app). */
    @Value("${app.cors.allowed-origins:https://ninetyduel.com,https://www.ninetyduel.com}")
    private String corsAllowedOrigins;

    /** JwtAuthFilter is a bean only for injection; keep it out of the servlet chain (it runs in the security chain). */
    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(JwtAuthFilter filter) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        boolean devProfile = environment.acceptsProfiles(Profiles.of("dev"));

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(corsConfigurationSource()))
                .headers(h -> {
                    if (devProfile) {
                        h.frameOptions(f -> f.sameOrigin()); // H2 console uses frames
                    }
                })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/h2-console/**").access((a, ctx) ->
                                new AuthorizationDecision(devProfile))
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login",
                                "/api/auth/password/forgot", "/api/auth/password/reset",
                                "/api/auth/google", "/api/auth/google/complete").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/username-available").permitAll()
                        // the error page itself: otherwise every unhandled error reaches the client as an empty 403
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasRole(InternalApiKeyFilter.ROLE)
                        .requestMatchers("/api/internal/**").hasRole(InternalApiKeyFilter.ROLE)
                        // store server-to-server notifications (verified inside the handlers)
                        .requestMatchers(HttpMethod.POST, "/api/store/apple/notifications", "/api/store/google/notifications").permitAll()
                        // admin data: checked by the one-hour admin token inside the controller
                        .requestMatchers(HttpMethod.GET, "/api/admin/overview", "/api/admin/users", "/api/admin/users/*",
                                "/api/admin/growth", "/api/admin/game", "/api/admin/premium", "/api/admin/system",
                                "/api/admin/support").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/support/*/status").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/demo/status").permitAll()
                        .requestMatchers("/api/demo/**").hasRole(InternalApiKeyFilter.ROLE)
                        .requestMatchers(HttpMethod.GET, "/api/matches/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/leaderboard/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/leaderboard/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/seasons/**").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new InternalApiKeyFilter(internalApiKey), JwtAuthFilter.class)
                .addFilterBefore(new AuthRateLimitFilter(authRateLimitPerMinute), InternalApiKeyFilter.class);
        return http.build();
    }

    /**
     * The web app sends the session as a Bearer header (no cookies), so credentials stay off and
     * only the listed origins get CORS headers; native apps send no Origin and are unaffected.
     */
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(corsAllowedOrigins.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Accept-Language",
                com.ninetyduel.i18n.Languages.HEADER, com.ninetyduel.admin.AdminController.TOKEN_HEADER));
        config.setAllowCredentials(false);
        config.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
