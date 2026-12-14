package com.exchange.market;

import com.exchange.dto.response.PriceResponse;
import com.exchange.enums.AssetType;
import com.exchange.exception.BadRequestException;
import com.exchange.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SyntheticMarketDataProviderTest {

    private static final Instant NOW = Instant.parse("2026-03-02T15:00:02Z");

    private static SyntheticMarketDataProvider provider(long seed, Instant now) {
        MarketSimulationProperties props = new MarketSimulationProperties();
        props.setSeed(seed);
        return new SyntheticMarketDataProvider(new SyntheticInstrumentCatalog(), props, Clock.fixed(now, ZoneOffset.UTC));
    }

    private final SyntheticMarketDataProvider provider = provider(1234L, NOW);

    @Test
    void quotesAreReproducibleForTheSameSeed() {
        PriceResponse a = provider.getQuote("ORBT", AssetType.STOCK);
        PriceResponse b = provider(1234L, NOW).getQuote("ORBT", AssetType.STOCK);
        assertThat(b).isEqualTo(a);
        assertThat(provider(99L, NOW).getQuote("ORBT", AssetType.STOCK).getPrice()).isNotEqualTo(a.getPrice());
    }

    @Test
    void quoteIsInternallyConsistent() {
        for (SyntheticInstrument instrument : new SyntheticInstrumentCatalog().all()) {
            PriceResponse q = provider.getQuote(instrument.symbol(), instrument.type());
            assertThat(q.getSymbol()).isEqualTo(instrument.symbol());
            assertThat(q.getPrice().signum()).isPositive();
            assertThat(q.getPrice().scale()).isEqualTo(instrument.priceScale());
            assertThat(q.getHigh()).isGreaterThanOrEqualTo(q.getPrice()).isGreaterThanOrEqualTo(q.getLow());
            assertThat(q.getHigh()).isGreaterThanOrEqualTo(q.getOpen());
            assertThat(q.getLow()).isLessThanOrEqualTo(q.getOpen());
            assertThat(q.getChange()).isEqualByComparingTo(q.getPrice().subtract(q.getPreviousClose()));
            assertThat(q.getVolume()).isPositive();
        }
    }

    @Test
    void quoteLookupIsCaseInsensitiveAndTypeChecked() {
        assertThat(provider.getQuote("orbt", AssetType.STOCK).getSymbol()).isEqualTo("ORBT");
        assertThatThrownBy(() -> provider.getQuote("ORBT", AssetType.CRYPTO))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> provider.getQuote("AAPL", AssetType.STOCK))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void candlesAreWellFormedAndOrdered() {
        List<PriceResponse> candles = provider.getCandles("AURX", AssetType.CRYPTO, Duration.ofHours(1),
                NOW.minus(Duration.ofDays(1)), NOW);
        assertThat(candles).hasSize(25);
        for (int i = 0; i < candles.size(); i++) {
            PriceResponse c = candles.get(i);
            assertThat(c.getHigh()).isGreaterThanOrEqualTo(c.getOpen()).isGreaterThanOrEqualTo(c.getLow());
            assertThat(c.getHigh()).isGreaterThanOrEqualTo(c.getPrice());
            assertThat(c.getLow()).isLessThanOrEqualTo(c.getPrice());
            assertThat(c.getVolume()).isPositive();
            if (i > 0) {
                assertThat(c.getTimestamp()).isAfter(candles.get(i - 1).getTimestamp());
            }
        }
    }

    @Test
    void lastCandleClosesAtTheCurrentQuote() {
        List<PriceResponse> candles = provider.getCandles("KSTL", AssetType.STOCK, Duration.ofDays(1),
                NOW.minus(Duration.ofDays(30)), NOW);
        PriceResponse quote = provider.getQuote("KSTL", AssetType.STOCK);
        assertThat(candles.get(candles.size() - 1).getPrice()).isEqualByComparingTo(quote.getPrice());
    }

    @Test
    void historyIsStableAsTheMarketMovesForward() {
        Instant from = NOW.minus(Duration.ofDays(10));
        Instant to = NOW.minus(Duration.ofDays(2));
        List<PriceResponse> before = provider.getCandles("NBLX", AssetType.CRYPTO, Duration.ofHours(4), from, to);
        List<PriceResponse> after = provider(1234L, NOW.plus(Duration.ofDays(3)))
                .getCandles("NBLX", AssetType.CRYPTO, Duration.ofHours(4), from, to);
        assertThat(after).isEqualTo(before);
    }

    @Test
    void candlesNeverExtendIntoTheFuture() {
        assertThat(provider.getCandles("ORBT", AssetType.STOCK, Duration.ofHours(1),
                NOW.plus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(2)))).isEmpty();

        List<PriceResponse> candles = provider.getCandles("ORBT", AssetType.STOCK, Duration.ofHours(1),
                NOW.minus(Duration.ofHours(3)), NOW.plus(Duration.ofDays(2)));
        assertThat(candles).hasSize(4);
    }

    @Test
    void candleCountIsCappedKeepingTheMostRecent() {
        List<PriceResponse> candles = provider.getCandles("ORBT", AssetType.STOCK, Duration.ofMinutes(1),
                NOW.minus(Duration.ofDays(30)), NOW);
        assertThat(candles).hasSize(2000);
        assertThat(candles.get(candles.size() - 1).getPrice())
                .isEqualByComparingTo(provider.getQuote("ORBT", AssetType.STOCK).getPrice());
    }

    @Test
    void invalidCandleRequestsAreRejected() {
        assertThatThrownBy(() -> provider.getCandles("ORBT", AssetType.STOCK, Duration.ofSeconds(1),
                NOW.minusSeconds(60), NOW)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> provider.getCandles("ORBT", AssetType.STOCK, Duration.ofHours(1),
                NOW, NOW.minusSeconds(60))).isInstanceOf(BadRequestException.class);
    }
}
