package com.exchange.security;

import com.exchange.infrastructure.store.ExpiringKeyValueStore;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Date;
import java.util.Objects;

/**
 * JWT blacklist for logged-out tokens. Entries live until the token's own expiry.
 * Backed by {@link ExpiringKeyValueStore} (in-memory by default, Redis when enabled).
 */
@Component
public class TokenBlacklistService {
    private static final String PREFIX = "blacklist:jwt:";
    private final ExpiringKeyValueStore store;

    public TokenBlacklistService(ExpiringKeyValueStore store) {
        this.store = store;
    }

    public void blacklist(String token, Date expiresAt) {
        Objects.requireNonNull(token, "token must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        long ttlMillis = expiresAt.getTime() - System.currentTimeMillis();
        if (ttlMillis <= 0) return;
        store.put(PREFIX + token, "1", Duration.ofMillis(ttlMillis));
    }

    public boolean isBlacklisted(String token) {
        if (token == null || token.isEmpty()) return false;
        return store.get(PREFIX + token).isPresent();
    }
}
