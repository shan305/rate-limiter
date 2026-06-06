# Production Rate Limiter in Java

A high-concurrency rate limiter and API gateway in pure Java. No frameworks, no Spring, just the JDK.

## What is in here

- **Token Bucket** — the algorithm Stripe, Cloudflare, and AWS API Gateway use
- **Sliding Window** — more accurate, prevents burst at window boundaries
- **API Gateway** — lightweight HTTP server wrapping the rate limiter
- **JUnit 5 tests** — unit tests and concurrent load tests

## Requirements

- Java 17+
- Maven 3.8+

## Run the tests

```bash
mvn test
```

## Run the demo

```bash
mvn compile exec:java
```

The gateway starts on port 8080. Test it:

```bash
# Normal request (falls back to IP-based limiting)
curl http://localhost:8080/api/data

# Request with API key
curl -H "X-API-Key: my-key" http://localhost:8080/api/data

# Check remaining requests
curl -H "X-API-Key: my-key" http://localhost:8080/api/status

# Health check
curl http://localhost:8080/health
```

## How the Token Bucket works

Each client gets a bucket with N tokens. Each request consumes one token.
Tokens refill at R per second. Empty bucket returns 429.

```
Client A: [■ ■ ■ ■ ■]  5 tokens — request 1 → [■ ■ ■ ■ □]  allowed
Client A: [■ ■ ■ ■ □]  4 tokens — request 2 → [■ ■ ■ □ □]  allowed
...
Client A: [□ □ □ □ □]  0 tokens — request 6 → REJECTED 429
```

Client B has its own bucket. It is completely unaffected.

## How the Sliding Window fixes the boundary problem

Fixed window counters have a known exploit. With a 10 req/min limit:
- Fire 10 at 00:59 (counts against minute 0)
- Fire 10 at 01:01 (counts against minute 1)
- 20 requests in 2 seconds, never hitting the limit

The sliding window tracks actual timestamps and looks back exactly one window from now.
No boundary, no exploit.

## Thread safety

`ConcurrentHashMap` handles per-client bucket lookup without global locking.
Each `Bucket` synchronizes only on itself. Client A never blocks Client B.

The concurrent load tests verify this: 100 threads all hit a limit-10 rate limiter
simultaneously and exactly 10 are allowed, never more.
