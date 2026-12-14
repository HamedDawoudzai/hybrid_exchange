package com.exchange.market;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SyntheticPriceModelTest {

    private static final SyntheticInstrumentCatalog CATALOG = new SyntheticInstrumentCatalog();
    private static final SyntheticInstrument STOCK = CATALOG.find("ORBT").orElseThrow();
    private static final SyntheticInstrument COIN = CATALOG.find("AURX").orElseThrow();
    private static final long T0 = Instant.parse("2026-03-02T15:00:00Z").getEpochSecond();

    private final SyntheticPriceModel model = new SyntheticPriceModel(7L, 5, 22);

    @Test
    void sameSeedAndTimeProduceIdenticalPrices() {
        SyntheticPriceModel other = new SyntheticPriceModel(7L, 5, 22);
        for (int i = 0; i < 1_000; i++) {
            long t = T0 + i * 3_607L;
            assertThat(other.priceAt(STOCK, t)).isEqualTo(model.priceAt(STOCK, t));
            assertThat(other.priceAt(COIN, t)).isEqualTo(model.priceAt(COIN, t));
        }
    }

    @Test
    void differentSeedsProduceDifferentMarkets() {
        SyntheticPriceModel other = new SyntheticPriceModel(8L, 5, 22);
        assertThat(other.priceAt(STOCK, T0)).isNotEqualTo(model.priceAt(STOCK, T0));
    }

    @Test
    void differentInstrumentsAreNotPerfectlyCorrelated() {
        int sameDirection = 0;
        int samples = 500;
        for (int i = 0; i < samples; i++) {
            long t = T0 + i * 86_400L;
            boolean a = model.priceAt(STOCK, t + 86_400) > model.priceAt(STOCK, t);
            boolean b = model.priceAt(COIN, t + 86_400) > model.priceAt(COIN, t);
            if (a == b) sameDirection++;
        }
        assertThat(sameDirection).isBetween(samples / 4, samples * 3 / 4);
    }

    @Test
    void priceIsConstantWithinATickAndChangesAcrossTicks() {
        long tickStart = Math.floorDiv(T0, 5) * 5;
        assertThat(model.priceAt(STOCK, tickStart + 4)).isEqualTo(model.priceAt(STOCK, tickStart));

        int changes = 0;
        for (int i = 0; i < 100; i++) {
            if (model.priceAt(STOCK, tickStart + (i + 1) * 5L) != model.priceAt(STOCK, tickStart + i * 5L)) {
                changes++;
            }
        }
        assertThat(changes).isGreaterThan(90);
    }

    @Test
    void pricesStayPositiveAndNearTheReferenceOverAYear() {
        double ref = STOCK.referencePrice().doubleValue();
        for (int day = 0; day < 365; day++) {
            double p = model.priceAt(STOCK, T0 + day * 86_400L);
            assertThat(p).isGreaterThan(0).isBetween(ref * 0.25, ref * 4.0);
        }
    }

    @Test
    void dailyVolatilityIsInARealisticRange() {
        int days = 730;
        double sum = 0, sumSq = 0;
        for (int d = 0; d < days; d++) {
            double r = Math.log(model.priceAt(COIN, T0 + (d + 1) * 86_400L) / model.priceAt(COIN, T0 + d * 86_400L));
            sum += r;
            sumSq += r * r;
        }
        double mean = sum / days;
        double std = Math.sqrt(sumSq / days - mean * mean);
        double expected = COIN.annualVolatility() / Math.sqrt(365.25);
        assertThat(std).isBetween(expected * 0.2, expected * 3.0);
    }

    @Test
    void uniformStreamIsDeterministicAndInUnitInterval() {
        for (int i = 0; i < 1_000; i++) {
            double u = model.uniform("ORBT", 1, i);
            assertThat(u).isGreaterThanOrEqualTo(0.0).isLessThan(1.0);
            assertThat(model.uniform("ORBT", 1, i)).isEqualTo(u);
        }
    }
}
