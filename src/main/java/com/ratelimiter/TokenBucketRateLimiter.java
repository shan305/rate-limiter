package com.ratelimiter;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Token bucket rate limiter.
 *
 * Each client gets a bucket of N tokens that refill at R/sec. Requests consume one
 * token; an empty bucket causes rejection. Inactive buckets are evicted every 5 minutes.
 */
public class TokenBucketRateLimiter implements RateLimiter {

    private static final Logger log = Logger.getLogger(TokenBucketRateLimiter.class.getName());

    private final int maxTokens;
    private final int refillRatePerSecond;
    private final ConcurrentHashMap<String, Bucket> buckets;
    private final ScheduledExecutorService cleanupScheduler;

    public TokenBucketRateLimiter(int maxTokens, int refillRatePerSecond) {
        this.maxTokens = maxTokens;
        this.refillRatePerSecond = refillRatePerSecond;
        this.buckets = new ConcurrentHashMap<>();

        this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "rate-limiter-cleanup");
            thread.setDaemon(true);
            return thread;
        });

        cleanupScheduler.scheduleAtFixedRate(
            this::removeInactiveBuckets, 5, 5, TimeUnit.MINUTES
        );
    }

    @Override
    public boolean allowRequest(String clientId) {
        Bucket bucket = buckets.computeIfAbsent(
            clientId,
            id -> new Bucket(maxTokens, refillRatePerSecond)
        );
        return bucket.tryConsume();
    }

    @Override
    public long getRemainingTokens(String clientId) {
        Bucket bucket = buckets.get(clientId);
        if (bucket == null) {
            return maxTokens;
        }
        return bucket.getAvailableTokens();
    }

    @Override
    public void reset(String clientId) {
        Bucket bucket = buckets.get(clientId);
        if (bucket != null) {
            bucket.reset();
        }
    }

    public int getTrackedClientCount() {
        return buckets.size();
    }

    public void shutdown() {
        cleanupScheduler.shutdown();
    }

    private void removeInactiveBuckets() {
        long expiryThresholdMs = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(10);
        var iterator = buckets.entrySet().iterator();
        int removed = 0;

        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (entry.getValue().getLastAccessTimestampMs() < expiryThresholdMs) {
                iterator.remove();
                removed++;
            }
        }

        if (removed > 0) {
            log.info(String.format("Cleanup: removed %d inactive client buckets. Active: %d",
                removed, buckets.size()));
        }
    }
}
