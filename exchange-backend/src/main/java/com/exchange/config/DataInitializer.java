package com.exchange.config;

import com.exchange.entity.Asset;
import com.exchange.enums.AssetType;
import com.exchange.market.SyntheticInstrument;
import com.exchange.market.SyntheticInstrumentCatalog;
import com.exchange.repository.AssetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Seeds the database with the fictional tradeable instruments of the synthetic market on startup.
 * - Deactivates invalid/untradeable symbols (e.g. CASH)
 * - Ensures every instrument in {@link SyntheticInstrumentCatalog} exists and is active
 * - Deactivates any previously seeded asset that is no longer part of the catalog
 *   (for example real-world tickers left over in a database created by an older version)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final AssetRepository assetRepository;
    private final SyntheticInstrumentCatalog instrumentCatalog;

    /** Symbols that should never appear as tradeable assets */
    private static final Set<String> INVALID_SYMBOLS = Set.of("CASH", "USD", "USDT");

    @Override
    @Transactional
    public void run(String... args) {
        deactivateInvalidAssets();
        seedAssets();
        deactivateUnlistedAssets();
    }

    private void deactivateInvalidAssets() {
        for (String symbol : INVALID_SYMBOLS) {
            Optional<Asset> asset = assetRepository.findBySymbol(symbol);
            if (asset.isPresent() && Boolean.TRUE.equals(asset.get().getActive())) {
                asset.get().setActive(false);
                assetRepository.save(asset.get());
                log.info("Deactivated invalid asset: {}", symbol);
            }
        }
    }

    private void seedAssets() {
        Map<String, SyntheticInstrument> stocks = buildStockMap();
        Map<String, SyntheticInstrument> cryptos = buildCryptoMap();

        int created = 0;
        int reactivated = 0;

        for (var entry : stocks.entrySet()) {
            int result = ensureAsset(entry.getValue());
            if (result == 1) created++;
            if (result == 2) reactivated++;
        }
        for (var entry : cryptos.entrySet()) {
            int result = ensureAsset(entry.getValue());
            if (result == 1) created++;
            if (result == 2) reactivated++;
        }

        if (created > 0 || reactivated > 0) {
            log.info("Asset seed complete: {} created, {} reactivated ({} stocks, {} crypto configured).",
                    created, reactivated, stocks.size(), cryptos.size());
        } else {
            log.info("All {} expected assets already present.", stocks.size() + cryptos.size());
        }
    }

    /**
     * Deactivate any active assets that are NOT in the current seed maps.
     * This cleans up old stocks/crypto that were seeded previously but removed.
     */
    private void deactivateUnlistedAssets() {
        Set<String> validSymbols = new HashSet<>();
        validSymbols.addAll(buildStockMap().keySet());
        validSymbols.addAll(buildCryptoMap().keySet());

        List<Asset> activeAssets = assetRepository.findByActiveTrue();
        int deactivated = 0;
        for (Asset asset : activeAssets) {
            if (!validSymbols.contains(asset.getSymbol())) {
                asset.setActive(false);
                assetRepository.save(asset);
                deactivated++;
                log.info("Deactivated unlisted asset: {}", asset.getSymbol());
            }
        }
        if (deactivated > 0) {
            log.info("Deactivated {} unlisted assets.", deactivated);
        }
    }

    /**
     * Ensure an asset exists, is active and carries the catalog's fictional name/description.
     * Returns 0=existed, 1=created, 2=reactivated.
     */
    private int ensureAsset(SyntheticInstrument instrument) {
        Optional<Asset> existing = assetRepository.findBySymbol(instrument.symbol());
        if (existing.isPresent()) {
            Asset asset = existing.get();
            boolean reactivated = !Boolean.TRUE.equals(asset.getActive());
            asset.setActive(true);
            asset.setName(instrument.name());
            asset.setType(instrument.type());
            asset.setDescription(instrument.description());
            assetRepository.save(asset);
            return reactivated ? 2 : 0;
        }
        assetRepository.save(Asset.builder()
                .symbol(instrument.symbol())
                .name(instrument.name())
                .type(instrument.type())
                .description(instrument.description())
                .active(true)
                .build());
        return 1;
    }

    private Map<String, SyntheticInstrument> buildStockMap() {
        return toMap(instrumentCatalog.byType(AssetType.STOCK));
    }

    private Map<String, SyntheticInstrument> buildCryptoMap() {
        return toMap(instrumentCatalog.byType(AssetType.CRYPTO));
    }

    private static Map<String, SyntheticInstrument> toMap(List<SyntheticInstrument> instruments) {
        Map<String, SyntheticInstrument> m = new LinkedHashMap<>();
        instruments.forEach(i -> m.put(i.symbol(), i));
        return m;
    }
}
