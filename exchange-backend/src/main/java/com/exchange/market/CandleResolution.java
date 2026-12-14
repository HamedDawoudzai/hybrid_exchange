package com.exchange.market;

import com.exchange.exception.BadRequestException;

import java.time.Duration;

/**
 * Parses the candle resolution strings accepted by the price history endpoints.
 *
 * <p>Accepted forms (case-insensitive):</p>
 * <ul>
 *   <li>Named: {@code 1M/1MIN, 5M, 15M, 30M, 1H/1HOUR/1HR, 4H, D/1D/DAY/DAILY, W/1W/WEEK/WEEKLY,
 *       MO/1MO/MONTH/MONTHLY}</li>
 *   <li>Numeric minutes for values up to 240 ({@code 1, 5, 15, 30, 60, 240})</li>
 *   <li>Numeric seconds for larger values ({@code 300, 900, 3600, 14400, 86400})</li>
 * </ul>
 * This keeps both historical conventions used by the frontend working: stock charts request
 * {@code "D"} and crypto charts request a granularity in seconds such as {@code "3600"}.
 */
public final class CandleResolution {

    private static final long MAX_NUMERIC_MINUTES = 240;

    private CandleResolution() {
    }

    public static Duration parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("Resolution is required");
        }
        String value = raw.trim().toUpperCase();
        return switch (value) {
            case "1M", "1MIN" -> Duration.ofMinutes(1);
            case "5M", "5MIN" -> Duration.ofMinutes(5);
            case "15M", "15MIN" -> Duration.ofMinutes(15);
            case "30M", "30MIN" -> Duration.ofMinutes(30);
            case "1H", "1HOUR", "1HR" -> Duration.ofHours(1);
            case "4H", "4HOUR", "4HR" -> Duration.ofHours(4);
            case "D", "1D", "DAY", "DAILY" -> Duration.ofDays(1);
            case "W", "1W", "WEEK", "WEEKLY" -> Duration.ofDays(7);
            case "MO", "1MO", "MONTH", "MONTHLY" -> Duration.ofDays(30);
            default -> parseNumeric(value, raw);
        };
    }

    private static Duration parseNumeric(String value, String raw) {
        long n;
        try {
            n = Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Unsupported resolution: " + raw);
        }
        if (n <= 0) {
            throw new BadRequestException("Unsupported resolution: " + raw);
        }
        if (n <= MAX_NUMERIC_MINUTES) {
            return Duration.ofMinutes(n);
        }
        if (n > Duration.ofDays(31).getSeconds()) {
            throw new BadRequestException("Unsupported resolution: " + raw);
        }
        return Duration.ofSeconds(n);
    }
}
