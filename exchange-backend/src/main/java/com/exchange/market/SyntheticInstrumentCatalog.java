package com.exchange.market;

import com.exchange.enums.AssetType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The fixed universe of fictional instruments available in the simulated exchange.
 *
 * <p>All names and symbols are invented for this project. They do not represent real
 * companies, securities or crypto-assets; any resemblance to a real ticker is coincidental.
 * Reference prices are arbitrary round numbers chosen to give a realistic spread of
 * magnitudes (sub-dollar tokens through to five-figure coins).</p>
 */
@Component
public class SyntheticInstrumentCatalog {

    private final Map<String, SyntheticInstrument> instruments;

    public SyntheticInstrumentCatalog() {
        Map<String, SyntheticInstrument> m = new LinkedHashMap<>();

        // ─── Fictional equities ───────────────────────────────────────────────
        add(m, stock("ORBT", "Orbital Freight Systems",   "185.00", 0.32, 4_200_000, "Fictional satellite logistics operator."));
        add(m, stock("KSTL", "Keystone Alloyworks",        "62.50", 0.28, 2_600_000, "Fictional specialty metals manufacturer."));
        add(m, stock("MRDX", "Meridian Diagnostics Labs", "141.20", 0.35, 1_900_000, "Fictional clinical testing network."));
        add(m, stock("QBRK", "Quarrybrook Materials",      "38.75", 0.26, 3_100_000, "Fictional construction aggregates supplier."));
        add(m, stock("VNTA", "Ventara Software Group",    "312.40", 0.38, 2_200_000, "Fictional enterprise software vendor."));
        add(m, stock("HLCN", "Halcyon Grid Energy",        "54.10", 0.30, 2_800_000, "Fictional renewable grid utility."));
        add(m, stock("BRWL", "Brightwell Pantry Foods",    "47.80", 0.20, 1_500_000, "Fictional packaged food producer."));
        add(m, stock("TDLN", "Tideline Shipping Co.",      "23.15", 0.42, 5_400_000, "Fictional container shipping line."));
        add(m, stock("FNWK", "Fenwick Mutual Bancorp",     "88.60", 0.24, 2_000_000, "Fictional regional savings bank."));
        add(m, stock("CBSK", "Cobalt Sky Aerospace",      "226.90", 0.40, 1_700_000, "Fictional small-satellite launcher."));

        // ─── Fictional crypto-assets ──────────────────────────────────────────
        add(m, crypto("AURX", "Aurex Coin",        "48250.00", 0.65, 2, 28_000,          "Fictional flagship proof-of-work coin."));
        add(m, crypto("NBLX", "Nebulix",            "2650.00", 0.75, 2, 310_000,         "Fictional smart-contract platform token."));
        add(m, crypto("KRYN", "Kryonet Token",       "142.30", 0.90, 2, 1_900_000,       "Fictional high-throughput settlement chain."));
        add(m, crypto("SLVN", "Solvane",               "6.42", 0.85, 4, 22_000_000,      "Fictional cross-border payments token."));
        add(m, crypto("QRLX", "Quorlux",              "0.8350", 1.05, 4, 140_000_000,    "Fictional community meme token."));
        add(m, crypto("MRWD", "Marrowind Coin",       "0.4120", 0.95, 4, 95_000_000,     "Fictional proof-of-stake research chain."));
        add(m, crypto("TLYF", "Tallyfin",             "18.70", 0.88, 4, 6_500_000,       "Fictional decentralised data oracle token."));
        add(m, crypto("PLMR", "Palomar Ledger",       "73.40", 0.70, 2, 2_400_000,       "Fictional low-fee transfer network."));
        add(m, crypto("FRBY", "Frostbyte",          "0.002410", 1.20, 6, 9_000_000_000L, "Fictional micro-denomination token."));
        add(m, crypto("HVNS", "Havenswap",            "9.85", 0.92, 4, 8_800_000,        "Fictional decentralised exchange token."));

        this.instruments = Collections.unmodifiableMap(m);
    }

    public List<SyntheticInstrument> all() {
        return List.copyOf(instruments.values());
    }

    public List<SyntheticInstrument> byType(AssetType type) {
        return instruments.values().stream().filter(i -> i.type() == type).toList();
    }

    public Optional<SyntheticInstrument> find(String symbol) {
        if (symbol == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(instruments.get(symbol.trim().toUpperCase()));
    }

    private static void add(Map<String, SyntheticInstrument> m, SyntheticInstrument instrument) {
        if (m.putIfAbsent(instrument.symbol(), instrument) != null) {
            throw new IllegalStateException("Duplicate synthetic symbol " + instrument.symbol());
        }
    }

    private static SyntheticInstrument stock(String symbol, String name, String price, double vol,
                                             long dailyVolume, String description) {
        return new SyntheticInstrument(symbol, name, AssetType.STOCK, new BigDecimal(price), vol, 2,
                dailyVolume, description);
    }

    private static SyntheticInstrument crypto(String symbol, String name, String price, double vol, int scale,
                                              long dailyVolume, String description) {
        return new SyntheticInstrument(symbol, name, AssetType.CRYPTO, new BigDecimal(price), vol, scale,
                dailyVolume, description);
    }
}
