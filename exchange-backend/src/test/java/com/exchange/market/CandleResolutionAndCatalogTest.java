package com.exchange.market;

import com.exchange.enums.AssetType;
import com.exchange.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CandleResolutionAndCatalogTest {

    @ParameterizedTest
    @CsvSource({
            "D, 86400", "1d, 86400", "W, 604800", "MO, 2592000",
            "1, 60", "5, 300", "15, 900", "60, 3600", "240, 14400",
            "300, 300", "3600, 3600", "86400, 86400", "1H, 3600", "4h, 14400", "15M, 900"
    })
    void parsesSupportedResolutions(String raw, long seconds) {
        assertThat(CandleResolution.parse(raw)).isEqualTo(Duration.ofSeconds(seconds));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "abc", "-5", "0", "99999999"})
    void rejectsUnsupportedResolutions(String raw) {
        assertThatThrownBy(() -> CandleResolution.parse(raw)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void catalogContainsOnlyFictionalInstruments() {
        SyntheticInstrumentCatalog catalog = new SyntheticInstrumentCatalog();
        assertThat(catalog.byType(AssetType.STOCK)).hasSize(10);
        assertThat(catalog.byType(AssetType.CRYPTO)).hasSize(10);

        Set<String> symbols = new HashSet<>();
        catalog.all().forEach(i -> assertThat(symbols.add(i.symbol())).isTrue());

        // Regression guard: the real-world tickers this project previously traded must not return.
        List<String> previouslyUsedRealTickers = List.of(
                "AAPL", "MSFT", "GOOGL", "AMZN", "NVDA", "META", "TSLA", "JPM", "V", "DIS",
                "BTC", "ETH", "SOL", "XRP", "DOGE", "ADA", "AVAX", "DOT", "LINK", "SHIB",
                "LTC", "UNI", "ATOM", "XLM", "AAVE");
        assertThat(symbols).doesNotContainAnyElementsOf(previouslyUsedRealTickers);
    }
}
