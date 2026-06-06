package com.ratelimiter;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Token Bucket Rate Limiter")
class TokenBucketRateLimiterTest {

    private TokenBucketRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new TokenBucketRateLimiter(5, 5);
    }

    @AfterEach
    void tearDown() {
        limiter.shutdown();
    }

    @Test
    @DisplayName("Allows all requests within the token limit")
    void allowsRequestsWithinLimit() {
        for (int i = 0; i < 5; i++) {
            assertTrue(limiter.allowRequest("client1"),
                "Request " + (i + 1) + " should be allowed");
        }
    }

    @Test
    @DisplayName("Rejects the request that exceeds the limit")
    void rejectsRequestWhenBucketEmpty() {
        for (int i = 0; i < 5; i++) {
            limiter.allowRequest("client1");
        }
        assertFalse(limiter.allowRequest("client1"), "6th request should be rejected");
    }

    @Test
    @DisplayName("Different clients have completely independent buckets")
    void clientBucketsAreIsolated() {
        for (int i = 0; i < 5; i++) {
            limiter.allowRequest("client1");
        }
        assertFalse(limiter.allowRequest("client1"), "client1 should be exhausted");
        assertTrue(limiter.allowRequest("client2"),  "client2 should be unaffected");
    }

    @Test
    @DisplayName("Remaining token count decreases with each request")
    void remainingTokensDecrement() {
        assertEquals(5, limiter.getRemainingTokens("client1"));
        limiter.allowRequest("client1");
        assertEquals(4, limiter.getRemainingTokens("client1"));
        limiter.allowRequest("client1");
        assertEquals(3, limiter.getRemainingTokens("client1"));
    }

    @Test
    @DisplayName("Unseen client returns full token count")
    void unknownClientReturnsFullCount() {
        assertEquals(5, limiter.getRemainingTokens("never-seen-before"));
    }

    @Test
    @DisplayName("Reset restores client to full token count")
    void resetRestoresFullBucket() {
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.reset("client1");
        assertEquals(5, limiter.getRemainingTokens("client1"));
        assertTrue(limiter.allowRequest("client1"));
    }

    @Test
    @DisplayName("Tokens refill over time at the configured rate")
    void tokensRefillOverTime() throws InterruptedException {
        TokenBucketRateLimiter fastLimiter = new TokenBucketRateLimiter(5, 10);
        try {
            for (int i = 0; i < 5; i++) {
                fastLimiter.allowRequest("client1");
            }
            assertFalse(fastLimiter.allowRequest("client1"), "Bucket should be empty");

            Thread.sleep(700); // 10 tokens/sec * 0.7s = 7 new tokens

            assertTrue(fastLimiter.allowRequest("client1"), "Should have refilled");
        } finally {
            fastLimiter.shutdown();
        }
    }

    @Test
    @DisplayName("Bucket does not exceed maximum capacity during refill")
    void refillNeverExceedsMaxCapacity() throws InterruptedException {
        Thread.sleep(2000); // Let it try to overfill
        assertTrue(limiter.getRemainingTokens("client1") <= 5,
            "Should never exceed max capacity");
    }
}
