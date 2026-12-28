package com.smartclinic.billing;

import com.smartclinic.common.security.PublicEndpoints;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.util.List;

@SpringBootApplication(scanBasePackages = {"com.smartclinic.billing", "com.smartclinic.common"})
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }

    @Bean
    PublicEndpoints publicEndpoints() {
        return new PublicEndpoints(List.of(), List.of());
    }
}
