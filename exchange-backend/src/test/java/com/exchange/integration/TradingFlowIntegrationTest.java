package com.exchange.integration;

import com.exchange.service.LimitOrderService;
import com.exchange.service.StopOrderService;
import com.exchange.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * End-to-end tests of the simulated exchange over HTTP: authentication, virtual cash, market,
 * limit and stop-loss orders, portfolio valuation and the synthetic market endpoints.
 */
class TradingFlowIntegrationTest extends IntegrationTestBase {

    @Autowired
    private LimitOrderService limitOrderService;

    @Autowired
    private StopOrderService stopOrderService;

    private static BigDecimal notional(BigDecimal qty, BigDecimal price) {
        return qty.multiply(price).setScale(4, RoundingMode.HALF_UP);
    }

    // ─── Authentication ──────────────────────────────────────────────────────

    @Test
    void registerLoginAndLogoutWithLocalAuthentication() throws Exception {
        perform(post("/api/auth/register"), null, Map.of(
                "username", "fictional_user", "email", "fictional.user@example.com",
                "password", "secret-123"), 200);

        JsonNode login = perform(post("/api/auth/login"), null,
                Map.of("usernameOrEmail", "fictional_user", "password", "secret-123"), 200);
        String token = login.at("/data/token").asText();
        assertThat(token).isNotBlank();

        assertThat(perform(get("/api/users/me"), token, null, 200).at("/data/username").asText())
                .isEqualTo("fictional_user");

        perform(post("/api/auth/login"), null,
                Map.of("usernameOrEmail", "fictional_user", "password", "wrong"), 400);

        perform(post("/api/auth/logout"), token, null, 200);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(r -> assertThat(r.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/portfolios"))
                .andExpect(r -> assertThat(r.getResponse().getStatus()).isIn(401, 403));
    }

    // ─── Virtual cash ────────────────────────────────────────────────────────

    @Test
    void depositAndWithdrawVirtualCashWithExactPrecision() throws Exception {
        String token = registerUser();
        deposit(token, "1000.1234");
        perform(post("/api/users/cash/withdraw"), token, Map.of("amount", new BigDecimal("0.1234")), 200);
        assertThat(cash(token)).isEqualByComparingTo("1000.0000");

        perform(post("/api/users/cash/withdraw"), token, Map.of("amount", new BigDecimal("1000.01")), 400);
        perform(post("/api/users/cash/deposit"), token, Map.of("amount", new BigDecimal("-5")), 400);
        assertThat(cash(token)).isEqualByComparingTo("1000.0000");

        JsonNode history = perform(get("/api/orders"), token, null, 200).at("/data");
        assertThat(history).hasSize(2);
    }

    // ─── Market orders ───────────────────────────────────────────────────────

    @Test
    void marketBuyAndSellUpdateCashHoldingsAndHistory() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Growth");
        deposit(token, "10000");

        BigDecimal price = stockPrice("ORBT");
        BigDecimal qty = new BigDecimal("10");
        JsonNode buy = perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "BUY", "quantity", qty), 200).at("/data");
        assertThat(buy.at("/status").asText()).isEqualTo("COMPLETED");
        assertThat(buy.at("/pricePerUnit").decimalValue()).isEqualByComparingTo(price);
        assertThat(cash(token)).isEqualByComparingTo(new BigDecimal("10000").subtract(notional(qty, price)));

        JsonNode holdings = perform(get("/api/portfolios/" + portfolio), token, null, 200).at("/data/holdings");
        assertThat(holdings).hasSize(1);
        assertThat(holdings.get(0).at("/quantity").decimalValue()).isEqualByComparingTo(qty);
        assertThat(holdings.get(0).at("/averageBuyPrice").decimalValue()).isEqualByComparingTo(price);

        // Move the synthetic market forward and sell part of the position at the new price.
        clock.advance(Duration.ofDays(3));
        BigDecimal later = stockPrice("ORBT");
        assertThat(later).isNotEqualByComparingTo(price);

        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "SELL", "quantity", 4), 200);
        BigDecimal expectedCash = new BigDecimal("10000").subtract(notional(qty, price))
                .add(notional(new BigDecimal("4"), later));
        assertThat(cash(token)).isEqualByComparingTo(expectedCash);

        JsonNode afterSell = perform(get("/api/portfolios/" + portfolio), token, null, 200).at("/data");
        JsonNode holding = afterSell.at("/holdings").get(0);
        assertThat(holding.at("/quantity").decimalValue()).isEqualByComparingTo("6");
        assertThat(holding.at("/currentPrice").decimalValue()).isEqualByComparingTo(later);
        // Unrealised P&L is measured against the average cost basis.
        BigDecimal expectedPnl = notional(new BigDecimal("6"), later).subtract(notional(new BigDecimal("6"), price));
        assertThat(holding.at("/profitLoss").decimalValue()).isEqualByComparingTo(expectedPnl);
        assertThat(afterSell.at("/totalValue").decimalValue()).isEqualByComparingTo(notional(new BigDecimal("6"), later));

        // DEPOSIT (recorded against the user's first portfolio) + BUY + SELL
        assertThat(perform(get("/api/orders/portfolio/" + portfolio), token, null, 200).at("/data")).hasSize(3);
    }

    @Test
    void cryptoSupportsFractionalQuantities() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Coins");
        deposit(token, "5000");

        BigDecimal price = cryptoPrice("AURX");
        BigDecimal qty = new BigDecimal("0.01234567");
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "AURX", "type", "BUY", "quantity", qty), 200);
        assertThat(cash(token)).isEqualByComparingTo(new BigDecimal("5000").subtract(notional(qty, price)));
    }

    @Test
    void invalidOrdersAreRejected() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Main");

        // No cash at all
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "BUY", "quantity", 1), 400);
        // Selling something not held
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "SELL", "quantity", 1), 400);
        // Validation failures
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "BUY", "quantity", -1), 400);
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "DEPOSIT", "quantity", 1), 400);
        // Unknown (or real-world) symbols are not part of the simulated market
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "AAPL", "type", "BUY", "quantity", 1), 404);
        // Someone else's portfolio
        String other = registerUser();
        perform(post("/api/orders"), other,
                Map.of("portfolioId", portfolio, "symbol", "ORBT", "type", "BUY", "quantity", 1), 404);
    }

    // ─── Limit orders ────────────────────────────────────────────────────────

    @Test
    void limitBuyBelowMarketStaysPendingAndCancelRefundsReservedCash() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Limits");
        deposit(token, "10000");

        BigDecimal target = stockPrice("KSTL").multiply(new BigDecimal("0.5")).setScale(2, RoundingMode.DOWN);
        JsonNode order = perform(post("/api/limit-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "KSTL", "type", "BUY", "targetPrice", target, "quantity", 10), 200).at("/data");
        BigDecimal reserved = notional(BigDecimal.TEN, target);
        assertThat(order.at("/reservedAmount").decimalValue()).isEqualByComparingTo(reserved);
        assertThat(cash(token)).isEqualByComparingTo(new BigDecimal("10000").subtract(reserved));
        assertThat(perform(get("/api/users/me"), token, null, 200).at("/data/reservedCash").decimalValue())
                .isEqualByComparingTo(reserved);

        limitOrderService.checkAndFillLimitOrders();
        assertThat(perform(get("/api/limit-orders/pending"), token, null, 200).at("/data")).hasSize(1);

        perform(post("/api/limit-orders/" + order.at("/id").asLong() + "/cancel"), token, null, 200);
        assertThat(cash(token)).isEqualByComparingTo("10000");
        perform(post("/api/limit-orders/" + order.at("/id").asLong() + "/cancel"), token, null, 400);
    }

    @Test
    void marketableLimitBuyFillsAtMarketPriceAndRefundsTheDifference() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Limits");
        deposit(token, "10000");

        BigDecimal market = stockPrice("QBRK");
        BigDecimal target = market.add(new BigDecimal("5.00"));
        perform(post("/api/limit-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "QBRK", "type", "BUY", "targetPrice", target, "quantity", 20), 200);

        limitOrderService.checkAndFillLimitOrders();

        JsonNode filled = perform(get("/api/limit-orders").param("status", "FILLED"), token, null, 200).at("/data");
        assertThat(filled).hasSize(1);
        assertThat(filled.get(0).at("/filledPrice").decimalValue()).isEqualByComparingTo(market);
        assertThat(cash(token)).isEqualByComparingTo(new BigDecimal("10000").subtract(notional(new BigDecimal("20"), market)));

        // A marketable limit SELL then closes the position.
        perform(post("/api/limit-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "QBRK", "type", "SELL", "targetPrice", new BigDecimal("0.01"), "quantity", 20), 200);
        limitOrderService.checkAndFillLimitOrders();
        assertThat(cash(token)).isEqualByComparingTo("10000");
        assertThat(perform(get("/api/portfolios/" + portfolio), token, null, 200).at("/data/holdings")).isEmpty();
    }

    @Test
    void limitOrderRequiresSufficientCash() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Limits");
        deposit(token, "100");
        perform(post("/api/limit-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "VNTA", "type", "BUY", "targetPrice", new BigDecimal("50.00"), "quantity", 3), 400);
        assertThat(cash(token)).isEqualByComparingTo("100");
    }

    // ─── Stop-loss orders ────────────────────────────────────────────────────

    @Test
    void stopLossTriggersWhenPriceIsAtOrBelowStop() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Stops");
        deposit(token, "10000");
        perform(post("/api/orders"), token,
                Map.of("portfolioId", portfolio, "symbol", "HLCN", "type", "BUY", "quantity", 10), 200);
        BigDecimal cashAfterBuy = cash(token);
        BigDecimal market = stockPrice("HLCN");

        // Stop far below the market: not triggered.
        BigDecimal lowStop = market.multiply(new BigDecimal("0.5")).setScale(2, RoundingMode.DOWN);
        perform(post("/api/stop-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "HLCN", "type", "SELL", "stopPrice", lowStop, "quantity", 5), 200);
        stopOrderService.checkAndTriggerStopOrders();
        assertThat(perform(get("/api/stop-orders/pending"), token, null, 200).at("/data")).hasSize(1);

        // Stop above the market: triggers and sells at the market price.
        BigDecimal highStop = market.add(new BigDecimal("1.00"));
        perform(post("/api/stop-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "HLCN", "type", "SELL", "stopPrice", highStop, "quantity", 5), 200);
        stopOrderService.checkAndTriggerStopOrders();

        JsonNode filled = perform(get("/api/stop-orders").param("status", "FILLED"), token, null, 200).at("/data");
        assertThat(filled).hasSize(1);
        assertThat(filled.get(0).at("/filledPrice").decimalValue()).isEqualByComparingTo(market);
        assertThat(cash(token)).isEqualByComparingTo(cashAfterBuy.add(notional(new BigDecimal("5"), market)));
    }

    @Test
    void stopLossRequiresHoldingsAndSellSide() throws Exception {
        String token = registerUser();
        long portfolio = createPortfolio(token, "Stops");
        perform(post("/api/stop-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "HLCN", "type", "SELL", "stopPrice", new BigDecimal("1.00"), "quantity", 1), 400);
        perform(post("/api/stop-orders"), token, Map.of("portfolioId", portfolio,
                "symbol", "HLCN", "type", "BUY", "stopPrice", new BigDecimal("1.00"), "quantity", 1), 400);
    }

    // ─── Synthetic market endpoints ──────────────────────────────────────────

    @Test
    void assetsAndPricesComeFromTheSyntheticMarket() throws Exception {
        JsonNode assets = perform(get("/api/assets"), null, null, 200).at("/data");
        assertThat(assets).hasSize(20);
        // The trade page renders these prices directly, so every listed asset must carry a quote.
        for (JsonNode asset : assets) {
            assertThat(asset.at("/currentPrice").isNumber()).as(asset.at("/symbol").asText()).isTrue();
        }
        JsonNode cryptoList = perform(get("/api/assets/crypto"), null, null, 200).at("/data");
        assertThat(cryptoList).hasSize(10);
        assertThat(cryptoList.get(0).at("/priceChangePercent24h").isNumber()).isTrue();

        JsonNode quote = perform(get("/api/prices/stock/ORBT"), null, null, 200).at("/data");
        assertThat(quote.at("/symbol").asText()).isEqualTo("ORBT");
        assertThat(quote.at("/volume").asLong()).isPositive();

        perform(get("/api/prices/stock/AAPL"), null, null, 404);
        perform(get("/api/prices/crypto/ORBT"), null, null, 404);

        long to = MARKET_START.getEpochSecond();
        long from = to - 30 * 86_400L;
        JsonNode daily = perform(get("/api/prices/stock/ORBT/history")
                .param("resolution", "D").param("from", "" + from).param("to", "" + to), null, null, 200).at("/data");
        assertThat(daily).hasSize(31);
        JsonNode hourly = perform(get("/api/prices/crypto/AURX/history")
                .param("granularity", "3600").param("from", "" + (to - 86_400)).param("to", "" + to), null, null, 200)
                .at("/data");
        assertThat(hourly).hasSize(25);

        perform(get("/api/prices/stock/ORBT/history")
                .param("resolution", "bogus").param("from", "" + from).param("to", "" + to), null, null, 400);
    }

    @Test
    void sameClockAndSeedGiveTheSameQuote() throws Exception {
        BigDecimal first = stockPrice("MRDX");
        clock.advance(Duration.ofHours(6));
        BigDecimal moved = stockPrice("MRDX");
        clock.set(MARKET_START);
        assertThat(stockPrice("MRDX")).isEqualByComparingTo(first);
        assertThat(moved).isNotEqualByComparingTo(first);
    }

    @Test
    void healthReportsLocalSimulationInfrastructure() throws Exception {
        JsonNode health = perform(get("/api/health"), null, null, 200);
        assertThat(health.at("/mode").asText()).isEqualTo("SIMULATION");
        assertThat(health.at("/database/status").asText()).isEqualTo("UP");
        assertThat(health.at("/cache/backend").asText()).isEqualTo("memory");
        assertThat(health.at("/market/provider").asText()).isEqualTo("synthetic");
    }

    @Test
    void removedAiEndpointsNoLongerExist() throws Exception {
        String token = registerUser();
        perform(post("/api/chat"), token, Map.of("messages", java.util.List.of()), 404);
        perform(post("/api/rag/search"), token, Map.of("query", "x"), 404);
        perform(get("/api/rag/stats"), token, null, 404);
    }
}
