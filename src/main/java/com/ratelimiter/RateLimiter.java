package com.ratelimiter;

public interface RateLimiter {

    /**
     * Returns whether the request from the given client should proceed.
     *
     * @param clientId API key, user ID, or remote IP
     */
    boolean allowRequest(String clientId);

    /** Returns remaining allowed requests in the current window. */
    long getRemainingTokens(String clientId);

    /** Resets the rate limit for the given client. */
    void reset(String clientId);
}
