package com.exchange.infrastructure.store;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed {@link ExpiringKeyValueStore}. Enabled with {@code app.cache.provider=redis}
 * (the {@code redis} Spring profile). Requires a natively installed, reachable Redis server.
 */
@Component
@ConditionalOnProperty(name = "app.cache.provider", havingValue = "redis")
public class RedisExpiringKeyValueStore implements ExpiringKeyValueStore {

    private final StringRedisTemplate redis;

    public RedisExpiringKeyValueStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redis.opsForValue().set(Objects.requireNonNull(key), Objects.requireNonNull(value),
                ttl.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(Objects.requireNonNull(key)));
    }

    @Override
    public long incrementInWindow(String key, Duration window) {
        Long count = redis.opsForValue().increment(Objects.requireNonNull(key));
        if (count != null && count == 1L) {
            redis.expire(key, window);
        }
        return count != null ? count : 0L;
    }

    @Override
    public String backend() {
        return "redis";
    }

    @Override
    public boolean isAvailable() {
        var factory = redis.getConnectionFactory();
        if (factory == null) {
            return false;
        }
        try (RedisConnection connection = factory.getConnection()) {
            return connection.ping() != null;
        } catch (Exception e) {
            return false;
        }
    }
}
