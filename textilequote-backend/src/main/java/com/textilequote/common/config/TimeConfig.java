package com.textilequote.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Business dates (quotation date, validity, expiry) are evaluated in the configured business time zone. */
@Configuration
public class TimeConfig {

    @Bean
    public Clock businessClock(@Value("${app.time-zone:Asia/Kolkata}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
