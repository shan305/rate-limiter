package com.ratelimiter;

/** Per-client token bucket. Synchronized on itself to avoid cross-client contention. */
class Bucket {

    private final long maxTokens;
    private final long refillRatePerSecond;

    private long availableTokens;
    private long lastRefillTimestampMs;
    private long lastAccessTimestampMs;

    Bucket(long maxTokens, long refillRatePerSecond) {
        this.maxTokens = maxTokens;
        this.refillRatePerSecond = refillRatePerSecond;
        this.availableTokens = maxTokens;
        this.lastRefillTimestampMs = System.currentTimeMillis();
        this.lastAccessTimestampMs = System.currentTimeMillis();
    }

    synchronized boolean tryConsume() {
        refill();
        lastAccessTimestampMs = System.currentTimeMillis();
        if (availableTokens > 0) {
            availableTokens--;
            return true;
        }
        return false;
    }

    synchronized long getAvailableTokens() {
        refill();
        return availableTokens;
    }

    synchronized void reset() {
        availableTokens = maxTokens;
        lastRefillTimestampMs = System.currentTimeMillis();
    }

    long getLastAccessTimestampMs() {
        return lastAccessTimestampMs;
    }

    private void refill() {
        long now = System.currentTimeMillis();
        long elapsedMs = now - lastRefillTimestampMs;

        if (elapsedMs <= 0) {
            return;
        }

        long tokensToAdd = (elapsedMs * refillRatePerSecond) / 1000;
        if (tokensToAdd > 0) {
            availableTokens = Math.min(maxTokens, availableTokens + tokensToAdd);
            lastRefillTimestampMs = now;
        }
    }
}
