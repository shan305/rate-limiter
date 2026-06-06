package com.ratelimiter;

import java.io.IOException;

public class Main {

    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("=== Production Rate Limiter in Java ===\n");

        tokenBucketDemo();
        slidingWindowDemo();
        gatewayDemo();
    }

    private static void tokenBucketDemo() throws InterruptedException {
        System.out.println("--- Token Bucket (5 tokens, refill 5/sec) ---");
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(5, 5);

        for (int i = 1; i <= 7; i++) {
            boolean allowed = limiter.allowRequest("client-A");
            System.out.printf("  Request %d: %-10s  remaining: %d%n",
                i, allowed ? "ALLOWED" : "REJECTED", limiter.getRemainingTokens("client-A"));
        }

        System.out.println("\n  Client B is completely independent:");
        System.out.printf("  Client B request 1: %s%n",
            limiter.allowRequest("client-B") ? "ALLOWED" : "REJECTED");

        System.out.println("\n  Waiting 1 second for tokens to refill...");
        Thread.sleep(1000);
        System.out.printf("  Client A after refill: %s (remaining: %d)%n\n",
            limiter.allowRequest("client-A") ? "ALLOWED" : "REJECTED",
            limiter.getRemainingTokens("client-A"));

        limiter.shutdown();
    }

    private static void slidingWindowDemo() throws InterruptedException {
        System.out.println("--- Sliding Window (3 requests per 1 second) ---");
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(3, 1);

        for (int i = 1; i <= 4; i++) {
            boolean allowed = limiter.allowRequest("test-client");
            System.out.printf("  Request %d: %s%n", i, allowed ? "ALLOWED" : "REJECTED");
        }

        System.out.println("  Waiting 1.1 seconds for window to slide...");
        Thread.sleep(1100);
        System.out.printf("  Request after window reset: %s%n\n",
            limiter.allowRequest("test-client") ? "ALLOWED" : "REJECTED");
    }

    private static void gatewayDemo() throws IOException {
        System.out.println("--- API Gateway (10 requests/sec per client) ---");
        RateLimiter gatewayLimiter = new TokenBucketRateLimiter(10, 10);
        ApiGateway gateway = new ApiGateway(8080, gatewayLimiter);
        gateway.start();

        System.out.println("\nPress Enter to stop...");
        try {
            System.in.read();
        } finally {
            gateway.stop();
        }
    }
}
