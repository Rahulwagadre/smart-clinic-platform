package com.smartclinic.identity.security;

import com.smartclinic.common.security.PublicEndpoints;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.List;

@Configuration
public class PublicEndpointsConfig {

    @Bean
    PublicEndpoints publicEndpoints() {
        return new PublicEndpoints(
                List.of("/api/v1/auth/demo-accounts", PublicKeyController.PATH),
                List.of("/api/v1/clinics", "/api/v1/auth/login", "/api/v1/auth/demo-login", "/api/v1/auth/refresh",
                        "/api/v1/auth/logout"));
    }
}
