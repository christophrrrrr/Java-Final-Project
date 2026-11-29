package com.playtestmanager.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Services ask this clock for "now" instead of calling LocalDateTime.now() directly,
 * so unit tests can use a fixed time (Clock.fixed(...)).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
