package com.ratelimiter;

/** Rate limiter decision with context needed to populate HTTP response headers. */
public class RateLimitResult {

    private final boolean allowed;
    private final long remainingRequests;
    private final long retryAfterMs;

    private RateLimitResult(boolean allowed, long remainingRequests, long retryAfterMs) {
        this.allowed = allowed;
        this.remainingRequests = remainingRequests;
        this.retryAfterMs = retryAfterMs;
    }

    public static RateLimitResult allowed(long remainingRequests) {
        return new RateLimitResult(true, remainingRequests, 0);
    }

    public static RateLimitResult rejected(long retryAfterMs) {
        return new RateLimitResult(false, 0, retryAfterMs);
    }

    public boolean isAllowed() {
        return allowed;
    }

    public long getRemainingRequests() {
        return remainingRequests;
    }

    public long getRetryAfterMs() {
        return retryAfterMs;
    }

    @Override
    public String toString() {
        if (allowed) {
            return "ALLOWED (remaining: " + remainingRequests + ")";
        }
        return "REJECTED (retry after: " + retryAfterMs + "ms)";
    }
}
