package com.exchange.infrastructure.cache;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.AbstractValueAdaptingCache;
import org.springframework.lang.NonNull;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * In-memory {@link CacheManager} with a per-cache time-to-live, used when Redis is not enabled.
 *
 * <p>Behaves like the Redis cache configuration it replaces: entries expire after a fixed TTL and
 * {@code null} values are not cached. It is process-local (not shared between instances, not
 * persisted across restarts) and does not bound the number of entries – the key space here is
 * small (one entry per instrument/asset).</p>
 */
public class TtlConcurrentMapCacheManager implements CacheManager {

    private final Duration defaultTtl;
    private final Map<String, Duration> ttlByCache;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, TtlCache> caches = new ConcurrentHashMap<>();

    public TtlConcurrentMapCacheManager(Duration defaultTtl, Map<String, Duration> ttlByCache) {
        this(defaultTtl, ttlByCache, System::nanoTime);
    }

    public TtlConcurrentMapCacheManager(Duration defaultTtl, Map<String, Duration> ttlByCache, LongSupplier nanoClock) {
        this.defaultTtl = Objects.requireNonNull(defaultTtl);
        this.ttlByCache = Map.copyOf(ttlByCache);
        this.nanoClock = Objects.requireNonNull(nanoClock);
    }

    @Override
    public Cache getCache(@NonNull String name) {
        return caches.computeIfAbsent(name, n -> new TtlCache(n, ttlByCache.getOrDefault(n, defaultTtl), nanoClock));
    }

    @Override
    @NonNull
    public Collection<String> getCacheNames() {
        return Collections.unmodifiableSet(caches.keySet());
    }

    static final class TtlCache extends AbstractValueAdaptingCache {

        private record Entry(Object value, long expiresAtNanos) {
        }

        private final String name;
        private final long ttlNanos;
        private final LongSupplier nanoClock;
        private final ConcurrentHashMap<Object, Entry> store = new ConcurrentHashMap<>();

        TtlCache(String name, Duration ttl, LongSupplier nanoClock) {
            super(false); // do not cache nulls (matches disableCachingNullValues on Redis)
            this.name = name;
            this.ttlNanos = ttl.toNanos();
            this.nanoClock = nanoClock;
        }

        @Override
        @NonNull
        public String getName() {
            return name;
        }

        @Override
        @NonNull
        public Object getNativeCache() {
            return store;
        }

        @Override
        protected Object lookup(@NonNull Object key) {
            Entry entry = store.get(key);
            if (entry == null) {
                return null;
            }
            if (nanoClock.getAsLong() - entry.expiresAtNanos() >= 0) {
                store.remove(key, entry);
                return null;
            }
            return entry.value();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(@NonNull Object key, @NonNull Callable<T> valueLoader) {
            Object cached = lookup(key);
            if (cached != null) {
                return (T) fromStoreValue(cached);
            }
            try {
                T value = valueLoader.call();
                put(key, value);
                return value;
            } catch (Exception e) {
                throw new ValueRetrievalException(key, valueLoader, e);
            }
        }

        @Override
        public void put(@NonNull Object key, Object value) {
            if (value == null || ttlNanos <= 0) {
                return;
            }
            store.put(key, new Entry(toStoreValue(value), nanoClock.getAsLong() + ttlNanos));
        }

        @Override
        public void evict(@NonNull Object key) {
            store.remove(key);
        }

        @Override
        public void clear() {
            store.clear();
        }
    }
}
