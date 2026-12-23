package com.example.ratelimiter.bucket;

/** Thread-safe token bucket for one API key in this demo process. */
public final class TokenBucket {
    private final long capacity;
    private final double refillPerSecond;
    private double tokens;
    private long lastNanos;

    public TokenBucket(long capacity, double refillPerSecond) {
        if (capacity < 1 || !Double.isFinite(refillPerSecond) || refillPerSecond < 0) {
            throw new IllegalArgumentException("Invalid bucket settings");
        }
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.tokens = capacity;
        this.lastNanos = System.nanoTime();
    }

    public synchronized Result consume(long cost) {
        if (cost < 1 || cost > capacity) throw new IllegalArgumentException("cost must be from 1 to capacity");
        long now = System.nanoTime();
        tokens = Math.min(capacity, tokens + Math.max(0, now - lastNanos) / 1_000_000_000d * refillPerSecond);
        lastNanos = now;
        if (tokens + 1e-9 < cost) {
            long waitSeconds = refillPerSecond == 0 ? -1 : (long) Math.ceil((cost - tokens) / refillPerSecond);
            return new Result(false, (long) tokens, waitSeconds);
        }
        tokens -= cost;
        return new Result(true, (long) tokens, 0);
    }

    public record Result(boolean allowed, long remaining, long retryAfterSeconds) { }
}
