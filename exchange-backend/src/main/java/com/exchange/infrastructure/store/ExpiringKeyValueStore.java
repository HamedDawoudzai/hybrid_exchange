package com.exchange.infrastructure.store;

import java.time.Duration;
import java.util.Optional;

/**
 * Minimal key/value store with per-key expiry, used for short-lived security state
 * (JWT blacklist entries and rate-limit counters).
 *
 * <p>Two implementations exist, selected by {@code app.cache.provider}:</p>
 * <ul>
 *   <li>{@code memory} (default) – {@link InMemoryExpiringKeyValueStore}, no external service.</li>
 *   <li>{@code redis} – {@link RedisExpiringKeyValueStore}, requires a reachable Redis server.</li>
 * </ul>
 */
public interface ExpiringKeyValueStore {

    /** Stores a value that disappears after {@code ttl}. */
    void put(String key, String value, Duration ttl);

    /** Returns the value if present and not expired. */
    Optional<String> get(String key);

    /**
     * Atomically increments a counter. When the counter is created by this call it expires after
     * {@code window}; subsequent increments do not extend the window (fixed-window semantics).
     *
     * @return the counter value after incrementing
     */
    long incrementInWindow(String key, Duration window);

    /** Short name of the backend, e.g. "memory" or "redis". */
    String backend();

    /** Whether the backend is currently reachable. */
    boolean isAvailable();
}
