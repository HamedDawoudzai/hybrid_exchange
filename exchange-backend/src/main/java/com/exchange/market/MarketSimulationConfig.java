package com.exchange.market;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(MarketSimulationProperties.class)
public class MarketSimulationConfig {

    /**
     * Clock that defines "now" for the simulated market. Tests register a {@code @Primary} fixed or
     * manually advanced clock to make market conditions reproducible.
     */
    @Bean(name = "marketClock")
    public Clock marketClock() {
        return Clock.systemUTC();
    }
}
