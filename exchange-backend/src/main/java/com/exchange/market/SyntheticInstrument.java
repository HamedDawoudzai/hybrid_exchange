package com.exchange.market;

import com.exchange.enums.AssetType;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A fictional tradeable instrument and the parameters that drive its synthetic price path.
 *
 * @param symbol            fictional ticker symbol (upper case)
 * @param name              fictional display name
 * @param type              STOCK or CRYPTO
 * @param referencePrice    long-run reference price the synthetic path fluctuates around
 * @param annualVolatility  annualised volatility (e.g. 0.30 = 30%) controlling price movement size
 * @param priceScale        number of decimal places quoted for this instrument
 * @param baseDailyVolume   typical number of units traded per day, used to synthesise volume
 * @param description       short fictional description shown in the UI
 */
public record SyntheticInstrument(
        String symbol,
        String name,
        AssetType type,
        BigDecimal referencePrice,
        double annualVolatility,
        int priceScale,
        long baseDailyVolume,
        String description
) {
    public SyntheticInstrument {
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(referencePrice, "referencePrice");
        if (referencePrice.signum() <= 0) {
            throw new IllegalArgumentException("referencePrice must be positive for " + symbol);
        }
        if (annualVolatility <= 0 || annualVolatility > 5) {
            throw new IllegalArgumentException("annualVolatility out of range for " + symbol);
        }
        if (priceScale < 0 || priceScale > 8) {
            throw new IllegalArgumentException("priceScale out of range for " + symbol);
        }
        if (baseDailyVolume <= 0) {
            throw new IllegalArgumentException("baseDailyVolume must be positive for " + symbol);
        }
    }
}
