package com.smartclinic.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;

@Configuration
public class TimeConfig {

    /** Tests replace this to control what "today" is. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
