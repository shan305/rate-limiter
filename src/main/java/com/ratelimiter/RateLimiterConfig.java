package com.ratelimiter;

public class RateLimiterConfig {

    private final int maxRequests;
    private final long windowSizeInSeconds;

    public RateLimiterConfig(int maxRequests, long windowSizeInSeconds) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be positive, got: " + maxRequests);
        }
        if (windowSizeInSeconds <= 0) {
            throw new IllegalArgumentException("windowSizeInSeconds must be positive, got: " + windowSizeInSeconds);
        }
        this.maxRequests = maxRequests;
        this.windowSizeInSeconds = windowSizeInSeconds;
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    public long getWindowSizeInSeconds() {
        return windowSizeInSeconds;
    }

    @Override
    public String toString() {
        return maxRequests + " requests per " + windowSizeInSeconds + "s";
    }
}
