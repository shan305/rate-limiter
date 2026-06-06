package com.ratelimiter;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding window log rate limiter.
 *
 * Tracks per-request timestamps to enforce the limit over a rolling window,
 * eliminating the boundary burst problem of fixed-window counters.
 */
public class SlidingWindowRateLimiter implements RateLimiter {

    private final int maxRequests;
    private final long windowSizeMs;
    private final ConcurrentHashMap<String, ClientWindow> windows;

    public SlidingWindowRateLimiter(int maxRequests, long windowSizeSeconds) {
        this.maxRequests = maxRequests;
        this.windowSizeMs = windowSizeSeconds * 1000;
        this.windows = new ConcurrentHashMap<>();
    }

    @Override
    public boolean allowRequest(String clientId) {
        ClientWindow window = windows.computeIfAbsent(
            clientId,
            id -> new ClientWindow(maxRequests, windowSizeMs)
        );
        return window.tryAllow();
    }

    @Override
    public long getRemainingTokens(String clientId) {
        ClientWindow window = windows.get(clientId);
        if (window == null) {
            return maxRequests;
        }
        return window.getRemainingRequests();
    }

    @Override
    public void reset(String clientId) {
        windows.remove(clientId);
    }

    private static class ClientWindow {

        private final int maxRequests;
        private final long windowSizeMs;
        private final Deque<Long> requestTimestamps;

        ClientWindow(int maxRequests, long windowSizeMs) {
            this.maxRequests = maxRequests;
            this.windowSizeMs = windowSizeMs;
            this.requestTimestamps = new ArrayDeque<>();
        }

        synchronized boolean tryAllow() {
            long now = System.currentTimeMillis();
            evictExpired(now);

            if (requestTimestamps.size() < maxRequests) {
                requestTimestamps.addLast(now);
                return true;
            }
            return false;
        }

        synchronized long getRemainingRequests() {
            evictExpired(System.currentTimeMillis());
            return Math.max(0, maxRequests - requestTimestamps.size());
        }

        private void evictExpired(long now) {
            long windowStart = now - windowSizeMs;
            while (!requestTimestamps.isEmpty() && requestTimestamps.peekFirst() <= windowStart) {
                requestTimestamps.pollFirst();
            }
        }
    }
}
