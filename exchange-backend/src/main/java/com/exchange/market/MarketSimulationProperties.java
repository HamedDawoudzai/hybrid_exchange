package com.exchange.market;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the synthetic market ({@code app.market.*}).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.market")
public class MarketSimulationProperties {

    /** Seed for all synthetic price and volume series. Same seed = same market. */
    private long seed = 20240601L;

    /** Granularity of price updates in seconds; prices are constant within a tick. */
    private long tickSeconds = 5;

    /** Number of noise octaves. 22 octaves at 5s ticks spans roughly four months of structure. */
    private int octaves = 22;

    /** Maximum number of candles returned by a single history request. */
    private int maxCandles = 2000;

    /** Number of samples used to approximate the high/low inside each candle. */
    private int samplesPerCandle = 24;
}
