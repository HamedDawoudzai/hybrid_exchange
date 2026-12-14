package com.exchange.market;

import com.exchange.dto.response.PriceResponse;
import com.exchange.enums.AssetType;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Source of market data (quotes and OHLCV candles) for the exchange.
 *
 * <p>The application ships with a single, fully local implementation
 * ({@link SyntheticMarketDataProvider}). The abstraction is kept so that alternative local
 * simulators (e.g. replay of recorded synthetic sessions) can be plugged in later.</p>
 */
public interface MarketDataProvider {

    /** Current quote for the instrument, including 24h open/high/low/change and volume. */
    PriceResponse getQuote(String symbol, AssetType type);

    /**
     * OHLCV candles of the given interval covering [from, to], oldest first. Candles never extend
     * past the current market time.
     */
    List<PriceResponse> getCandles(String symbol, AssetType type, Duration interval, Instant from, Instant to);

    /** Short identifier of the provider, exposed in health information. */
    String name();
}
