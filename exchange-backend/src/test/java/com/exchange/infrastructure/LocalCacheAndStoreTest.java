package com.exchange.infrastructure;

import com.exchange.infrastructure.cache.TtlConcurrentMapCacheManager;
import com.exchange.infrastructure.store.InMemoryExpiringKeyValueStore;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class LocalCacheAndStoreTest {

    private final AtomicLong nanos = new AtomicLong(1_000_000_000L);

    @Test
    void storeEntriesExpireAfterTtl() {
        InMemoryExpiringKeyValueStore store = new InMemoryExpiringKeyValueStore(nanos::get);
        store.put("blacklist:jwt:abc", "1", Duration.ofSeconds(10));
        assertThat(store.get("blacklist:jwt:abc")).contains("1");

        nanos.addAndGet(Duration.ofSeconds(10).toNanos());
        assertThat(store.get("blacklist:jwt:abc")).isEmpty();
    }

    @Test
    void counterUsesFixedWindow() {
        InMemoryExpiringKeyValueStore store = new InMemoryExpiringKeyValueStore(nanos::get);
        assertThat(store.incrementInWindow("rate:x", Duration.ofSeconds(60))).isEqualTo(1);
        nanos.addAndGet(Duration.ofSeconds(30).toNanos());
        assertThat(store.incrementInWindow("rate:x", Duration.ofSeconds(60))).isEqualTo(2);
        nanos.addAndGet(Duration.ofSeconds(30).toNanos()); // original window has elapsed
        assertThat(store.incrementInWindow("rate:x", Duration.ofSeconds(60))).isEqualTo(1);
    }

    @Test
    void counterIsAtomicUnderConcurrency() throws InterruptedException {
        InMemoryExpiringKeyValueStore store = new InMemoryExpiringKeyValueStore();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 4_000; i++) {
            pool.submit(() -> store.incrementInWindow("rate:concurrent", Duration.ofMinutes(5)));
        }
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        assertThat(store.incrementInWindow("rate:concurrent", Duration.ofMinutes(5))).isEqualTo(4_001);
    }

    @Test
    void cacheHonoursPerCacheTtlAndSkipsNulls() {
        TtlConcurrentMapCacheManager manager = new TtlConcurrentMapCacheManager(
                Duration.ofHours(1), Map.of("prices", Duration.ofSeconds(5)), nanos::get);
        Cache prices = manager.getCache("prices");
        Cache other = manager.getCache("assets");

        prices.put("STOCK:ORBT", "quote");
        other.put("k", "v");
        prices.put("null", null);
        assertThat(prices.get("STOCK:ORBT").get()).isEqualTo("quote");
        assertThat(prices.get("null")).isNull();

        nanos.addAndGet(Duration.ofSeconds(5).toNanos());
        assertThat(prices.get("STOCK:ORBT")).isNull();
        assertThat(other.get("k").get()).isEqualTo("v");
        assertThat(manager.getCacheNames()).containsExactlyInAnyOrder("prices", "assets");
    }

    @Test
    void zeroTtlDisablesCaching() {
        TtlConcurrentMapCacheManager manager = new TtlConcurrentMapCacheManager(
                Duration.ofHours(1), Map.of("prices", Duration.ZERO), nanos::get);
        Cache prices = manager.getCache("prices");
        prices.put("k", "v");
        assertThat(prices.get("k")).isNull();
        assertThat(prices.get("k", () -> "loaded")).isEqualTo("loaded");
    }
}
