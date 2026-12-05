package com.example.besideCoding.config;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.example.besideCoding.auth.OriginCheckFilter;
import com.example.besideCoding.auth.SessionAuthenticationFilter;
import com.example.besideCoding.signup.repository.UserRepository;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final Set<String> allowedOrigins;

    public SecurityConfig(@Value("${app.cors.allowed-origins}") String allowedOrigins) {
        this.allowedOrigins = new LinkedHashSet<>();
        Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .forEach(this.allowedOrigins::add);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository userRepository) throws Exception {
        http.cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // Token CSRF is replaced by the Origin check below (SPA on another site, JSON API).
                .csrf(csrf -> csrf.disable())
                .addFilterBefore(new OriginCheckFilter(allowedOrigins), AnonymousAuthenticationFilter.class)
                .addFilterBefore(new SessionAuthenticationFilter(userRepository), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // SSE answers and error pages are re-dispatched; the original request was checked.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/health", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/signup", "/api/signin", "/api/auth/google", "/api/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/session-user", "/api/assistant/status").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/problems",
                                "/api/problems/sub-categories",
                                "/api/problems/companies",
                                "/api/problems/counts-by-difficulty",
                                "/api/problems/{id}",
                                "/api/problems/{id}/interactions").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/contests/active",
                                "/api/contests/upcoming",
                                "/api/contests/past",
                                "/api/contests/{id}",
                                "/api/contests/{id}/leaderboard").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/discussions", "/api/discussions/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/discussions/filter").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/profile/{userId}").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.copyOf(allowedOrigins));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
