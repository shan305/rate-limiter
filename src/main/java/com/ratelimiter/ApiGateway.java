package com.ratelimiter;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Lightweight HTTP gateway backed by the JDK's built-in {@link com.sun.net.httpserver.HttpServer}.
 *
 * Identifies clients via {@code X-API-Key}, falling back to remote IP.
 * Rejected requests return 429 with {@code X-RateLimit-Remaining} and {@code Retry-After} headers
 * per RFC 6585 / draft-ietf-httpapi-ratelimit-headers.
 */
public class ApiGateway {

    private static final Logger log = Logger.getLogger(ApiGateway.class.getName());

    private final HttpServer server;
    private final RateLimiter rateLimiter;
    private final int port;

    public ApiGateway(int port, RateLimiter rateLimiter) throws IOException {
        this.port = port;
        this.rateLimiter = rateLimiter;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/data",   exchange -> handleApiRequest(exchange, "data"));
        server.createContext("/api/status", this::handleStatusRequest);
        server.createContext("/health",     this::handleHealthRequest);

        server.setExecutor(Executors.newFixedThreadPool(50));
    }

    private void handleApiRequest(HttpExchange exchange, String endpoint) throws IOException {
        String clientId = extractClientId(exchange);
        boolean allowed  = rateLimiter.allowRequest(clientId);
        long remaining   = rateLimiter.getRemainingTokens(clientId);

        if (allowed) {
            String body = String.format(
                "{\"status\":\"ok\",\"client\":\"%s\",\"endpoint\":\"%s\",\"remaining\":%d}",
                clientId, endpoint, remaining
            );
            sendJson(exchange, 200, body, remaining);
        } else {
            log.warning("Rate limit exceeded: " + clientId);
            String body = String.format(
                "{\"status\":\"error\",\"message\":\"Too Many Requests\",\"client\":\"%s\"}",
                clientId
            );
            exchange.getResponseHeaders().set("Retry-After", "1");
            sendJson(exchange, 429, body, 0);
        }
    }

    private void handleStatusRequest(HttpExchange exchange) throws IOException {
        String clientId = extractClientId(exchange);
        long remaining  = rateLimiter.getRemainingTokens(clientId);
        String body = String.format(
            "{\"client\":\"%s\",\"remainingRequests\":%d}",
            clientId, remaining
        );
        sendJson(exchange, 200, body, remaining);
    }

    private void handleHealthRequest(HttpExchange exchange) throws IOException {
        String body = "{\"status\":\"healthy\",\"service\":\"rate-limiter-gateway\"}";
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        byte[] bytes = body.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String extractClientId(HttpExchange exchange) {
        String apiKey = exchange.getRequestHeaders().getFirst("X-API-Key");
        if (apiKey != null && !apiKey.isBlank()) {
            return "api:" + apiKey;
        }
        return "ip:" + exchange.getRemoteAddress().getAddress().getHostAddress();
    }

    private void sendJson(HttpExchange exchange, int status, String body, long remaining)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.getResponseHeaders().set("X-RateLimit-Remaining", String.valueOf(remaining));
        byte[] bytes = body.getBytes();
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    public void start() {
        server.start();
        System.out.println("API Gateway running at http://localhost:" + port);
        System.out.println("  GET /api/data    - rate-limited endpoint");
        System.out.println("  GET /api/status  - check remaining requests");
        System.out.println("  GET /health      - health check");
        System.out.println();
        System.out.println("Test with:");
        System.out.println("  curl -H \"X-API-Key: demo\" http://localhost:" + port + "/api/data");
    }

    public void stop() {
        server.stop(0);
        log.info("API Gateway stopped");
    }
}
