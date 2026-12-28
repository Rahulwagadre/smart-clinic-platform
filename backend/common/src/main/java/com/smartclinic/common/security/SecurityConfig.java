package com.smartclinic.common.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] ALL_ROLES = Arrays.stream(Role.values()).map(Role::name).toArray(String[]::new);

    /** Replaces the real role while a temporary password is in use, so nothing else can be opened. */
    private static final String PASSWORD_CHANGE_ONLY = "PASSWORD_CHANGE_ONLY";

    private static final BearerTokenResolver TOKENS = new DefaultBearerTokenResolver();

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, PublicEndpoints publicEndpoints,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors)
            throws Exception {
        http
            // API calls use a token in a header. The only cookie is SameSite=Strict, so other sites cannot send it.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // Prometheus has no login. On the server only the gateway is public, and it does not forward this path.
                .requestMatchers("/health", "/actuator/health", "/actuator/prometheus").permitAll()
                .requestMatchers(publicEndpoints::contains).permitAll()
                .requestMatchers("/api/v1/me", "/api/v1/auth/change-password").authenticated()
                .anyRequest().hasAnyRole(ALL_ROLES)
            )
            .oauth2ResourceServer(oauth -> oauth
                // The website still sends its expired token when it asks for a new one. That must not fail.
                .bearerTokenResolver(request -> publicEndpoints.contains(request) ? null : TOKENS.resolve(request))
                .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                .authenticationEntryPoint((request, response, e) ->
                        errors.resolveException(request, response, null, e))
            )
            .exceptionHandling(handling -> handling
                .authenticationEntryPoint((request, response, e) ->
                        errors.resolveException(request, response, null, e))
                .accessDeniedHandler((request, response, e) ->
                        errors.resolveException(request, response, null, e))
            );

        return http.build();
    }

    private JwtAuthenticationConverter roleConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            boolean mustChangePassword = Boolean.TRUE.equals(jwt.getClaimAsBoolean(TokenClaims.MUST_CHANGE_PASSWORD));
            String role = mustChangePassword ? PASSWORD_CHANGE_ONLY : jwt.getClaimAsString(TokenClaims.ROLE);
            return List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }
}
