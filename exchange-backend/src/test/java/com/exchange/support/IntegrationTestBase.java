package com.exchange.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the full application against an in-memory H2 database with the synthetic market pinned to
 * a fixed instant. No network, Docker, PostgreSQL or Redis is required.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTestBase.TestClockConfig.class)
public abstract class IntegrationTestBase {

    public static final Instant MARKET_START = Instant.parse("2026-03-02T15:00:00Z");

    @TestConfiguration
    public static class TestClockConfig {
        @Bean
        @Primary
        public MutableClock testMarketClock() {
            return new MutableClock(MARKET_START);
        }
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    protected MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.set(MARKET_START);
    }

    /** Registers a fresh fictional user and returns its JWT. */
    protected String registerUser() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        JsonNode body = perform(post("/api/auth/register"), null, Map.of(
                "username", "user_" + suffix,
                "email", "user_" + suffix + "@example.com",
                "password", "test-pass-123",
                "firstName", "Test",
                "lastName", "User"), 200);
        return body.at("/data/token").asText();
    }

    protected long createPortfolio(String token, String name) throws Exception {
        return perform(post("/api/portfolios"), token, Map.of("name", name), 200).at("/data/id").asLong();
    }

    protected void deposit(String token, String amount) throws Exception {
        perform(post("/api/users/cash/deposit"), token, Map.of("amount", new BigDecimal(amount)), 200);
    }

    protected BigDecimal cash(String token) throws Exception {
        return perform(get("/api/users/me"), token, null, 200).at("/data/cashBalance").decimalValue();
    }

    protected BigDecimal stockPrice(String symbol) throws Exception {
        return perform(get("/api/prices/stock/" + symbol), null, null, 200).at("/data/price").decimalValue();
    }

    protected BigDecimal cryptoPrice(String symbol) throws Exception {
        return perform(get("/api/prices/crypto/" + symbol), null, null, 200).at("/data/price").decimalValue();
    }

    protected JsonNode perform(MockHttpServletRequestBuilder request, String token, Object body, int expectedStatus)
            throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        ResultActions result = mvc.perform(request).andExpect(status().is(expectedStatus));
        String content = result.andReturn().getResponse().getContentAsString();
        return content.isEmpty() ? json.nullNode() : json.readTree(content);
    }
}
