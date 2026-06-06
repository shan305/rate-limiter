package com.ratelimiter;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Sliding Window Rate Limiter")
class SlidingWindowRateLimiterTest {

    private SlidingWindowRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new SlidingWindowRateLimiter(3, 1);
    }

    @Test
    @DisplayName("Allows requests within the window")
    void allowsRequestsWithinWindow() {
        assertTrue(limiter.allowRequest("client1"));
        assertTrue(limiter.allowRequest("client1"));
        assertTrue(limiter.allowRequest("client1"));
    }

    @Test
    @DisplayName("Rejects request that exceeds the window limit")
    void rejectsWhenWindowFull() {
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        assertFalse(limiter.allowRequest("client1"), "4th request should be rejected");
    }

    @Test
    @DisplayName("Allows requests again after the window slides past old timestamps")
    void allowsAfterWindowSlides() throws InterruptedException {
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        assertFalse(limiter.allowRequest("client1"), "Should be blocked");

        Thread.sleep(1100);

        assertTrue(limiter.allowRequest("client1"), "Window should have slid");
    }

    @Test
    @DisplayName("Clients are isolated from each other")
    void clientsAreIsolated() {
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");

        assertTrue(limiter.allowRequest("client2"), "client2 should be unaffected");
        assertTrue(limiter.allowRequest("client2"));
    }

    @Test
    @DisplayName("Remaining requests decrease correctly")
    void remainingRequestsDecrement() {
        assertEquals(3, limiter.getRemainingTokens("client1"));
        limiter.allowRequest("client1");
        assertEquals(2, limiter.getRemainingTokens("client1"));
        limiter.allowRequest("client1");
        assertEquals(1, limiter.getRemainingTokens("client1"));
    }

    @Test
    @DisplayName("Reset clears the client window entirely")
    void resetClearsWindow() {
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");
        limiter.reset("client1");

        assertTrue(limiter.allowRequest("client1"), "Should be allowed after reset");
    }

    @Test
    @DisplayName("Partial window slide allows partial new requests")
    void partialWindowSlide() throws InterruptedException {
        limiter.allowRequest("client1");
        Thread.sleep(700);
        limiter.allowRequest("client1");
        limiter.allowRequest("client1");

        assertFalse(limiter.allowRequest("client1"), "Window is full");

        Thread.sleep(400); // First request's timestamp now expires

        assertTrue(limiter.allowRequest("client1"), "One slot should have freed up");
    }
}
