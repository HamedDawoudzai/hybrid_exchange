package com.exchange.service.impl;

import com.exchange.dto.response.PriceResponse;
import com.exchange.enums.AssetType;
import com.exchange.market.CandleResolution;
import com.exchange.market.MarketDataProvider;
import com.exchange.service.PriceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Price service backed by the local {@link MarketDataProvider} (synthetic market simulation).
 * All prices are fictional; no external market data source is contacted.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceServiceImpl implements PriceService {

    private final MarketDataProvider marketDataProvider;

    @Override
    @Cacheable(value = "prices", key = "T(String).format('%s:%s', #type, #symbol?.toUpperCase())")
    public PriceResponse getPrice(String symbol, AssetType type) {
        return marketDataProvider.getQuote(symbol, type);
    }

    @Override
    public Map<String, PriceResponse> getPrices(List<String> symbols, AssetType type) {
        Map<String, PriceResponse> prices = new HashMap<>();
        for (String symbol : symbols) {
            try {
                prices.put(symbol, getPrice(symbol, type));
            } catch (Exception e) {
                log.warn("Failed to fetch price for {}: {}", symbol, e.getMessage());
            }
        }
        return prices;
    }

    @Override
    public BigDecimal getCurrentPrice(String symbol, AssetType type) {
        return getPrice(symbol, type).getPrice();
    }

    @Override
    public List<PriceResponse> getHistoricalPrices(String symbol, AssetType type, String resolution, long from, long to) {
        Duration interval = CandleResolution.parse(resolution);
        return marketDataProvider.getCandles(symbol, type, interval,
                Instant.ofEpochSecond(from), Instant.ofEpochSecond(to));
    }
}
