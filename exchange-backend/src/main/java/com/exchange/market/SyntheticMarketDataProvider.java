package com.exchange.market;

import com.exchange.dto.response.PriceResponse;
import com.exchange.enums.AssetType;
import com.exchange.exception.BadRequestException;
import com.exchange.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Fully local market data provider backed by {@link SyntheticPriceModel}.
 *
 * <p>No network access is performed. Market time is read from the injected {@link Clock} (the
 * {@code marketClock} bean) so that tests can pin the simulation to a fixed instant.</p>
 */
@Slf4j
@Component
public class SyntheticMarketDataProvider implements MarketDataProvider {

    private static final long SECONDS_PER_DAY = 86_400L;
    private static final long QUOTE_WINDOW_SECONDS = SECONDS_PER_DAY;
    private static final int QUOTE_WINDOW_SAMPLES = 96; // every 15 minutes across 24h
    private static final long VOLUME_STREAM = 0x564F4CL; // "VOL"

    private final SyntheticInstrumentCatalog catalog;
    private final SyntheticPriceModel model;
    private final MarketSimulationProperties properties;
    private final Clock clock;

    public SyntheticMarketDataProvider(SyntheticInstrumentCatalog catalog,
                                       MarketSimulationProperties properties,
                                       Clock clock) {
        this.catalog = catalog;
        this.properties = properties;
        this.clock = clock;
        this.model = new SyntheticPriceModel(properties.getSeed(), properties.getTickSeconds(), properties.getOctaves());
        log.info("Synthetic market initialised: {} instruments, seed={}, tick={}s",
                catalog.all().size(), properties.getSeed(), properties.getTickSeconds());
    }

    @Override
    public String name() {
        return "synthetic";
    }

    @Override
    public PriceResponse getQuote(String symbol, AssetType type) {
        SyntheticInstrument instrument = resolve(symbol, type);
        long now = clock.instant().getEpochSecond();
        long windowStart = now - QUOTE_WINDOW_SECONDS;

        double last = model.priceAt(instrument, now);
        double open = model.priceAt(instrument, windowStart);
        double high = Math.max(open, last);
        double low = Math.min(open, last);
        long step = QUOTE_WINDOW_SECONDS / QUOTE_WINDOW_SAMPLES;
        for (int i = 1; i < QUOTE_WINDOW_SAMPLES; i++) {
            double p = model.priceAt(instrument, windowStart + i * step);
            high = Math.max(high, p);
            low = Math.min(low, p);
        }

        BigDecimal price = scale(instrument, last);
        BigDecimal previousClose = scale(instrument, open);
        BigDecimal change = price.subtract(previousClose);
        BigDecimal changePercent = previousClose.signum() > 0
                ? change.divide(previousClose, 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return PriceResponse.builder()
                .symbol(instrument.symbol())
                .price(price)
                .open(previousClose)
                .high(scale(instrument, high))
                .low(scale(instrument, low))
                .previousClose(previousClose)
                .change(change)
                .changePercent(changePercent)
                .volume(volume(instrument, Math.floorDiv(now, SECONDS_PER_DAY), SECONDS_PER_DAY, open, last))
                .timestamp(toLocal(model.tickIndex(now) * model.tickSeconds()))
                .build();
    }

    @Override
    public List<PriceResponse> getCandles(String symbol, AssetType type, Duration interval, Instant from, Instant to) {
        SyntheticInstrument instrument = resolve(symbol, type);
        long intervalSeconds = interval.getSeconds();
        if (intervalSeconds < model.tickSeconds()) {
            throw new BadRequestException("Candle interval must be at least " + model.tickSeconds() + " seconds");
        }
        if (from.isAfter(to)) {
            throw new BadRequestException("'from' must not be after 'to'");
        }

        long now = clock.instant().getEpochSecond();
        long end = Math.min(to.getEpochSecond(), now);
        if (end < from.getEpochSecond()) {
            return List.of(); // requested range lies entirely in the future
        }

        long firstBucket = Math.floorDiv(from.getEpochSecond(), intervalSeconds);
        long lastBucket = Math.floorDiv(end, intervalSeconds);
        long maxCandles = properties.getMaxCandles();
        if (lastBucket - firstBucket + 1 > maxCandles) {
            firstBucket = lastBucket - maxCandles + 1; // keep the most recent candles
        }

        int samples = Math.max(2, properties.getSamplesPerCandle());
        List<PriceResponse> candles = new ArrayList<>((int) (lastBucket - firstBucket + 1));
        for (long bucket = firstBucket; bucket <= lastBucket; bucket++) {
            long start = bucket * intervalSeconds;
            long close = Math.min(start + intervalSeconds - 1, now); // in-progress candle closes at "now"

            double openPrice = model.priceAt(instrument, start);
            double closePrice = model.priceAt(instrument, close);
            double high = Math.max(openPrice, closePrice);
            double low = Math.min(openPrice, closePrice);
            long span = close - start;
            for (int i = 1; i < samples && span > 0; i++) {
                double p = model.priceAt(instrument, start + (span * i) / samples);
                high = Math.max(high, p);
                low = Math.min(low, p);
            }

            BigDecimal o = scale(instrument, openPrice);
            BigDecimal c = scale(instrument, closePrice);
            BigDecimal change = c.subtract(o);
            BigDecimal changePercent = o.signum() > 0
                    ? change.divide(o, 6, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                            .setScale(4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            candles.add(PriceResponse.builder()
                    .symbol(instrument.symbol())
                    .price(c)
                    .open(o)
                    .high(scale(instrument, high))
                    .low(scale(instrument, low))
                    .previousClose(o)
                    .change(change)
                    .changePercent(changePercent)
                    .volume(volume(instrument, bucket, intervalSeconds, openPrice, closePrice))
                    .timestamp(toLocal(start))
                    .build());
        }
        return candles;
    }

    private SyntheticInstrument resolve(String symbol, AssetType type) {
        SyntheticInstrument instrument = catalog.find(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument", "symbol", symbol));
        if (type != null && instrument.type() != type) {
            throw new ResourceNotFoundException("Instrument", "symbol", symbol);
        }
        return instrument;
    }

    /**
     * Synthetic volume: proportional to the instrument's base daily volume and the bucket length,
     * modulated by deterministic noise and boosted by the size of the price move.
     */
    private long volume(SyntheticInstrument instrument, long bucket, long intervalSeconds, double open, double close) {
        double noise = 0.6 + 0.8 * model.uniform(instrument.symbol(), VOLUME_STREAM ^ intervalSeconds, bucket);
        double move = open > 0 ? Math.abs(StrictMath.log(close / open)) : 0.0;
        double v = instrument.baseDailyVolume() * ((double) intervalSeconds / SECONDS_PER_DAY) * noise * (1.0 + 25.0 * move);
        return Math.max(1L, Math.round(v));
    }

    private static BigDecimal scale(SyntheticInstrument instrument, double value) {
        BigDecimal scaled = BigDecimal.valueOf(value).setScale(instrument.priceScale(), RoundingMode.HALF_UP);
        if (scaled.signum() <= 0) {
            // Never quote a zero/negative price; clamp to the smallest representable unit.
            scaled = BigDecimal.ONE.movePointLeft(instrument.priceScale());
        }
        return scaled;
    }

    private static LocalDateTime toLocal(long epochSecond) {
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epochSecond), ZoneId.systemDefault());
    }
}
