package com.unifile.core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration.
 *
 * DEV MODE: All requests are permitted to ease development and Swagger UI access.
 * TODO W2: Enable proper OAuth2 + JWT/session auth when Google Drive connector is ready.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Disable CSRF for REST API (stateless)
            .csrf(AbstractHttpConfigurer::disable)
            // DEV: permit all — tighten in W2 when auth is wired up
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/actuator/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/api-docs/**",
                    "/api/v1/**"
                ).permitAll()
                .anyRequest().authenticated()
            )
            // OAuth2 Login (for Google Drive — wired fully in W2+)
            .oauth2Login(oauth2 -> oauth2
                .loginPage("/api/v1/providers/google/oauth/start")
                .defaultSuccessUrl("/api/v1/providers", true)
            );

        return http.build();
    }
}
