package com.smartclinic.scheduling;

import com.smartclinic.common.security.PublicEndpoints;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.util.List;

@SpringBootApplication(scanBasePackages = {"com.smartclinic.scheduling", "com.smartclinic.common"})
public class SchedulingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SchedulingServiceApplication.class, args);
    }

    @Bean
    PublicEndpoints publicEndpoints() {
        return new PublicEndpoints(List.of(), List.of());
    }
}
