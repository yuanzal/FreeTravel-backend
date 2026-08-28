package com.freetravel.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.modules.flight.integration.ExternalFlightAdapter;
import com.freetravel.modules.flight.integration.StubFlightAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(FlightProperties.class)
public class FlightConfig {

    @Bean
    @ConditionalOnProperty(name = "freetravel.flight.mock", havingValue = "true", matchIfMissing = true)
    public StubFlightAdapter stubFlightAdapter() {
        return new StubFlightAdapter();
    }

    @Bean
    @ConditionalOnProperty(name = "freetravel.flight.mock", havingValue = "false")
    public ExternalFlightAdapter externalFlightAdapter(FlightProperties properties, ObjectMapper objectMapper) {
        return new ExternalFlightAdapter(properties, objectMapper);
    }
}
