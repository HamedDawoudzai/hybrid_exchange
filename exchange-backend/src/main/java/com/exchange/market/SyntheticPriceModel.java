package com.exchange.market;

/**
 * Deterministic, seedable synthetic price model.
 *
 * <p>The log-price of an instrument at a given tick is the sum of several octaves of smoothly
 * interpolated hashed "value noise". Octave {@code k} varies over a horizon of {@code 2^k} ticks
 * and its amplitude scales with {@code sigma * sqrt(horizon)}, mimicking the variance scaling of
 * Brownian motion. Compared to a step-by-step random walk this gives:</p>
 * <ul>
 *   <li><b>Random access</b> – the price at any instant is computed in O(octaves) without replaying
 *       history, so quotes and historical candles are always mutually consistent.</li>
 *   <li><b>Reproducibility</b> – the same seed, symbol and timestamp always yield bit-identical
 *       prices (all arithmetic uses {@link StrictMath}), across restarts and machines.</li>
 *   <li><b>Bounded drift</b> – prices fluctuate around the instrument's reference price instead of
 *       drifting towards zero or infinity during long-running sessions.</li>
 * </ul>
 *
 * <p>This is intentionally a baseline model. Regimes, correlation between instruments, jumps and
 * order-flow driven price formation are left for future work.</p>
 *
 * <p>Instances are immutable and thread-safe.</p>
 */
public final class SyntheticPriceModel {

    static final double SECONDS_PER_YEAR = 365.25 * 24 * 60 * 60;

    /** Uniform values in [-1, 1) have standard deviation 1/sqrt(3); rescale to unit variance. */
    private static final double UNIFORM_TO_UNIT_STD = StrictMath.sqrt(3.0);

    private final long seed;
    private final long tickSeconds;
    private final int octaves;

    public SyntheticPriceModel(long seed, long tickSeconds, int octaves) {
        if (tickSeconds <= 0) {
            throw new IllegalArgumentException("tickSeconds must be positive");
        }
        if (octaves < 1 || octaves > 40) {
            throw new IllegalArgumentException("octaves must be in [1, 40]");
        }
        this.seed = seed;
        this.tickSeconds = tickSeconds;
        this.octaves = octaves;
    }

    public long tickSeconds() {
        return tickSeconds;
    }

    /** Index of the tick containing the given epoch second. Prices are constant within a tick. */
    public long tickIndex(long epochSecond) {
        return Math.floorDiv(epochSecond, tickSeconds);
    }

    /** Synthetic price (as a double) of the instrument at the given epoch second. */
    public double priceAt(SyntheticInstrument instrument, long epochSecond) {
        return priceAtTick(instrument, tickIndex(epochSecond));
    }

    double priceAtTick(SyntheticInstrument instrument, long tick) {
        long instrumentSeed = instrumentSeed(instrument.symbol());
        double sigma = instrument.annualVolatility();
        double logOffset = 0.0;

        for (int k = 0; k < octaves; k++) {
            long period = 1L << k; // in ticks
            long cell = Math.floorDiv(tick, period);
            double frac = (double) (tick - cell * period) / period;
            double a = lattice(instrumentSeed, k, cell);
            double b = lattice(instrumentSeed, k, cell + 1);
            double s = frac * frac * (3.0 - 2.0 * frac); // smoothstep
            double noise = a + (b - a) * s;

            double horizonYears = (period * (double) tickSeconds) / SECONDS_PER_YEAR;
            double amplitude = sigma * StrictMath.sqrt(horizonYears) * UNIFORM_TO_UNIT_STD;
            logOffset += amplitude * noise;
        }

        return instrument.referencePrice().doubleValue() * StrictMath.exp(logOffset);
    }

    /**
     * Deterministic uniform value in [0, 1) derived from the instrument, a stream id and an index.
     * Used for secondary synthetic series such as trading volume.
     */
    public double uniform(String symbol, long stream, long index) {
        long h = mix(instrumentSeed(symbol) ^ mix(stream * 0x9E3779B97F4A7C15L) ^ mix(index * 0xC2B2AE3D27D4EB4FL));
        return (h >>> 11) * 0x1.0p-53;
    }

    private long instrumentSeed(String symbol) {
        long h = seed;
        for (int i = 0; i < symbol.length(); i++) {
            h = mix(h ^ symbol.charAt(i)) + 0x9E3779B97F4A7C15L;
        }
        return mix(h);
    }

    /** Hashed lattice value in [-1, 1). */
    private static double lattice(long instrumentSeed, int octave, long cell) {
        long h = mix(instrumentSeed ^ mix((octave + 1) * 0xBF58476D1CE4E5B9L) ^ mix(cell * 0x94D049BB133111EBL));
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    /** SplitMix64 finaliser: a fast, well-distributed 64-bit mixing function. */
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
