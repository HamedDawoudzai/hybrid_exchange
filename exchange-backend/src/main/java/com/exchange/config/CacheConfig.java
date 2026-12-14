package com.exchange.config;

import com.exchange.infrastructure.cache.TtlConcurrentMapCacheManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Map;

/**
 * Enables Spring caching. With {@code app.cache.provider=memory} (default) an in-process TTL cache
 * is used; with {@code app.cache.provider=redis} the Redis cache manager in {@link RedisConfig}
 * is used instead. Cache names and TTLs are identical in both modes.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String PRICES_CACHE = "prices";
    public static final String ASSETS_CACHE = "assets";

    @Bean
    @ConditionalOnProperty(name = "app.cache.provider", havingValue = "memory", matchIfMissing = true)
    public CacheManager cacheManager(
            @Value("${app.cache.ttl.default:PT1H}") Duration defaultTtl,
            @Value("${app.cache.ttl.prices:PT5S}") Duration pricesTtl,
            @Value("${app.cache.ttl.assets:PT1H}") Duration assetsTtl) {
        return new TtlConcurrentMapCacheManager(defaultTtl,
                Map.of(PRICES_CACHE, pricesTtl, ASSETS_CACHE, assetsTtl));
    }
}
