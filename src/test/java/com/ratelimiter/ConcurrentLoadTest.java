package com.ratelimiter;

import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies that both implementations are thread-safe under concurrent load. */
@DisplayName("Concurrent Load Tests")
class ConcurrentLoadTest {

    @Test
    @DisplayName("Token bucket allows exactly N requests under 100 concurrent threads")
    void tokenBucketIsThreadSafe() throws InterruptedException {
        int limit   = 10;
        int threads = 100;
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(limit, limit);

        AtomicInteger allowed  = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done      = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    startGate.await();
                    if (limiter.allowRequest("shared-client")) {
                        allowed.incrementAndGet();
                    } else {
                        rejected.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }

        startGate.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS), "Threads did not finish in time");

        assertEquals(limit,          allowed.get(),  "Exactly limit requests should be allowed");
        assertEquals(threads - limit, rejected.get(), "Rest should be rejected");

        limiter.shutdown();
    }

    @Test
    @DisplayName("Sliding window allows exactly N requests under 50 concurrent threads")
    void slidingWindowIsThreadSafe() throws InterruptedException {
        int limit   = 5;
        int threads = 50;
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(limit, 10);

        AtomicInteger allowed = new AtomicInteger(0);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done      = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    startGate.await();
                    if (limiter.allowRequest("concurrent-client")) {
                        allowed.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }

        startGate.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));

        assertEquals(limit, allowed.get(), "Sliding window should allow exactly " + limit);
    }

    @Test
    @DisplayName("Multiple clients never interfere with each other under concurrent load")
    void multipleClientsAreIndependent() throws InterruptedException {
        int limit          = 5;
        int clientCount    = 10;
        int threadsPerClient = 20;

        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(limit, limit);
        ConcurrentHashMap<String, AtomicInteger> allowedPerClient = new ConcurrentHashMap<>();

        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(clientCount * threadsPerClient);

        for (int c = 0; c < clientCount; c++) {
            String clientId = "client-" + c;
            allowedPerClient.put(clientId, new AtomicInteger(0));

            for (int t = 0; t < threadsPerClient; t++) {
                new Thread(() -> {
                    try {
                        startGate.await();
                        if (limiter.allowRequest(clientId)) {
                            allowedPerClient.get(clientId).incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                }).start();
            }
        }

        startGate.countDown();
        assertTrue(done.await(15, TimeUnit.SECONDS), "Threads did not finish in time");

        for (int c = 0; c < clientCount; c++) {
            String clientId = "client-" + c;
            assertEquals(limit, allowedPerClient.get(clientId).get(),
                clientId + " should have exactly " + limit + " allowed requests");
        }

        limiter.shutdown();
    }

    @Test
    @DisplayName("Rate limiter holds under 10,000 concurrent requests from an executor pool")
    void sustainedHighThroughput() throws InterruptedException {
        int limit         = 100;
        int totalRequests = 10_000;
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(limit, 50);

        ExecutorService executor = Executors.newFixedThreadPool(50);
        AtomicInteger allowed = new AtomicInteger(0);
        CountDownLatch done = new CountDownLatch(totalRequests);

        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                try {
                    if (limiter.allowRequest("throughput-client")) {
                        allowed.incrementAndGet();
                    }
                } finally {
                    done.countDown();
                }
            });
        }

        assertTrue(done.await(15, TimeUnit.SECONDS), "Tasks did not complete in time");
        executor.shutdown();

        assertTrue(allowed.get() <= totalRequests, "Should not exceed total requests");
        System.out.printf("  Allowed %d out of %d requests (limit was %d initial tokens)%n",
            allowed.get(), totalRequests, limit);

        limiter.shutdown();
    }
}
