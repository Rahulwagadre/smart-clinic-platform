package com.smartclinic.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] ALL_ROLES = Arrays.stream(Role.values()).map(Role::name).toArray(String[]::new);

    /** Replaces the real role while a temporary password is in use, so nothing else can be opened. */
    private static final String PASSWORD_CHANGE_ONLY = "PASSWORD_CHANGE_ONLY";

    private static final BearerTokenResolver TOKENS = new DefaultBearerTokenResolver();

    private static final String[] PUBLIC_POSTS = {"/api/v1/clinics", "/api/v1/auth/login", "/api/v1/auth/demo-login",
            "/api/v1/auth/refresh", "/api/v1/auth/logout"};

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors)
            throws Exception {
        http
            .cors(cors -> {})
            // API calls use a token in a header. The only cookie is SameSite=Strict, so other sites cannot send it.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/health", "/actuator/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/demo-accounts").permitAll()
                .requestMatchers(HttpMethod.POST, PUBLIC_POSTS).permitAll()
                .requestMatchers("/api/v1/me", "/api/v1/auth/change-password").authenticated()
                .anyRequest().hasAnyRole(ALL_ROLES)
            )
            .oauth2ResourceServer(oauth -> oauth
                .bearerTokenResolver(SecurityConfig::findToken)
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

    /**
     * These requests need no token, so an expired one must not make them fail. The website still sends its
     * expired token when it asks for a new one.
     */
    private static String findToken(HttpServletRequest request) {
        boolean isPublic = HttpMethod.POST.matches(request.getMethod())
                && Set.of(PUBLIC_POSTS).contains(request.getRequestURI());
        return isPublic ? null : TOKENS.resolve(request);
    }

    private JwtAuthenticationConverter roleConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            boolean mustChangePassword = Boolean.TRUE.equals(jwt.getClaimAsBoolean(JwtService.MUST_CHANGE_PASSWORD));
            String role = mustChangePassword ? PASSWORD_CHANGE_ONLY : jwt.getClaimAsString(JwtService.ROLE);
            return List.of(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
