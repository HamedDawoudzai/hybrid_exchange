package com.exchange.infrastructure.store;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Process-local implementation of {@link ExpiringKeyValueStore}.
 *
 * <p>Differences from the Redis implementation: state is lost on restart (e.g. logged-out tokens
 * become usable again until they expire naturally) and is not shared between multiple backend
 * instances. Both are acceptable for a single-user local simulator.</p>
 */
@Component
@ConditionalOnProperty(name = "app.cache.provider", havingValue = "memory", matchIfMissing = true)
public class InMemoryExpiringKeyValueStore implements ExpiringKeyValueStore {

    private record Entry(String value, long counter, long expiresAtNanos) {
        boolean expired(long now) {
            return now - expiresAtNanos >= 0;
        }
    }

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final LongSupplier nanoClock;

    public InMemoryExpiringKeyValueStore() {
        this(System::nanoTime);
    }

    /** Visible for tests: allows a controllable time source. */
    public InMemoryExpiringKeyValueStore(LongSupplier nanoClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock);
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        entries.put(key, new Entry(value, 0, nanoClock.getAsLong() + ttl.toNanos()));
    }

    @Override
    public Optional<String> get(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expired(nanoClock.getAsLong())) {
            entries.remove(key, entry);
            return Optional.empty();
        }
        return Optional.ofNullable(entry.value());
    }

    @Override
    public long incrementInWindow(String key, Duration window) {
        Objects.requireNonNull(key, "key");
        Entry updated = entries.compute(key, (k, current) -> {
            long now = nanoClock.getAsLong();
            if (current == null || current.expired(now)) {
                return new Entry(null, 1, now + window.toNanos());
            }
            return new Entry(null, current.counter() + 1, current.expiresAtNanos());
        });
        return updated.counter();
    }

    @Override
    public String backend() {
        return "memory";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    /** Periodically drops expired entries so the map does not grow without bound. */
    @Scheduled(fixedDelay = 60_000)
    public void evictExpired() {
        long now = nanoClock.getAsLong();
        entries.entrySet().removeIf(e -> e.getValue().expired(now));
    }

    int size() {
        return entries.size();
    }
}
