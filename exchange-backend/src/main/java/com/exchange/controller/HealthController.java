package com.exchange.controller;

import com.exchange.infrastructure.store.ExpiringKeyValueStore;
import com.exchange.market.MarketDataProvider;
import com.exchange.market.MarketSimulationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final DataSource dataSource;
    private final ExpiringKeyValueStore keyValueStore;
    private final MarketDataProvider marketDataProvider;
    private final MarketSimulationProperties marketProperties;

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("mode", "SIMULATION");
        result.put("timestamp", Instant.now().toString());
        result.put("database", checkDatabase());
        result.put("cache", checkCache());
        result.put("market", marketInfo());
        return ResponseEntity.ok(result);
    }

    private Map<String, Object> checkDatabase() {
        Map<String, Object> db = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection()) {
            db.put("status", conn.isValid(2) ? "UP" : "DOWN");
            db.put("product", conn.getMetaData().getDatabaseProductName());
        } catch (Exception e) {
            db.put("status", "DOWN");
            db.put("error", e.getMessage());
        }
        return db;
    }

    private Map<String, Object> checkCache() {
        Map<String, Object> cache = new LinkedHashMap<>();
        cache.put("backend", keyValueStore.backend());
        cache.put("status", keyValueStore.isAvailable() ? "UP" : "DOWN");
        return cache;
    }

    private Map<String, Object> marketInfo() {
        Map<String, Object> market = new LinkedHashMap<>();
        market.put("provider", marketDataProvider.name());
        market.put("seed", marketProperties.getSeed());
        market.put("tickSeconds", marketProperties.getTickSeconds());
        return market;
    }
}
