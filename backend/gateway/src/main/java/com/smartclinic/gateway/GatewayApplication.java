package com.smartclinic.gateway;

import com.smartclinic.common.exception.GlobalExceptionHandler;
import com.smartclinic.common.health.HealthController;
import com.smartclinic.common.security.JwksConfig;
import com.smartclinic.common.web.RequestIdFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({GlobalExceptionHandler.class, HealthController.class, RequestIdFilter.class, JwksConfig.class})
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
