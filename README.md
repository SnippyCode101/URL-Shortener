# URL Shortener (Java)

A production-style URL shortener built with **Java 17, Spring Boot 3, PostgreSQL, Redis, and Resilience4j** — featuring custom aliases, link expiry, Redis cache-aside with circuit-breaker fail-open, token-bucket rate limiting, and async click analytics.

> **Zero local setup required.** The app bundles a portable JDK 17 + Maven toolchain (`.tools/`, auto-downloaded by `env.sh`) and runs against an embedded real PostgreSQL 16 (zonky) out of the box — no Docker, no system Postgres, no preinstalled Maven needed.

---

## ✨ Features

| Feature | Description |
|---|---|
| 🔗 **Shorten URLs** | Base62 7-char codes (56 B+ namespace) or custom aliases (3–12 chars) |
| ⏰ **Expiry** | Optional `expiresInDays`; expired links return `410 Gone` |
| 🧪 **URL validation** | http/https only, loop prevention (localhost), max length |
| ⚡ **Redis cache-aside** | Hot redirects hit Redis first; negative caching; DB fallback — **fail-open** when Redis is down |
| 🛡️ **Circuit breaker** | Resilience4j — after 5 failures the Redis breaker opens; redirects degrade to Postgres instead of 5xx |
| 🚦 **Rate limiting** | Token bucket per API key (`X-API-Key`), 100 req/hr default → `429` |
| 📊 **Async analytics** | Every redirect records a `ClickEvent` on a dedicated executor; `GET /api/v1/stats/{code}` shows total clicks |
| 🗄️ **Real PostgreSQL** | Embedded PG 16 (zonky) in dev; any external PG via `DATABASE_URL` in prod |
| ✅ **REST errors** | Consistent JSON error contract: `400 / 404 / 409 / 410 / 429` |

---

## 🚀 Quick Start (no install needed)

```bash
# 1. Fetch the portable toolchain (JDK 17 + Maven only if not already installed)
bash env.sh

# 2. Build & run (embeds PostgreSQL 16 automatically)
source ./env.sh
mvn spring-boot:run -Dspring-boot.run.profiles=embedded-pg
```

The app starts at **http://localhost:8080** with a real embedded PostgreSQL 16.
`env.sh` auto-detects an existing JDK 17 / Maven; otherwise it downloads Temurin JDK 17 and Maven 3.9.9 into `.tools/` (~190 MB).

> **Note:** The embedded PG data dir is ephemeral (temp folder per run). Links created in one run are gone after a restart — perfect for demos; use the production profile for persistence.

---

## 🎯 Try it live

```bash
# Shorten a real URL (custom alias)
curl -X POST http://localhost:8080/api/v1/shorten \
  -H "Content-Type: application/json" \
  -H "X-API-Key: demo-key" \
  -d '{"longUrl":"https://stackoverflow.com/questions/1992666","customAlias":"stack"}'
# → {"shortUrl":"http://localhost:8080/stack","shortCode":"stack", ...}

# Open the short link in a browser → 301 to StackOverflow
# http://localhost:8080/stack

# See analytics (clicks increment on each redirect)
curl http://localhost:8080/api/v1/stats/stack
# → {"shortCode":"stack","totalClicks":2}
```

---

## 📚 API Reference

### `POST /api/v1/shorten` — Create a short URL

**Request**
```json
{
  "longUrl": "https://en.wikipedia.org/wiki/URL_shortening",
  "customAlias": "wiki",        // optional, 3–12 chars, [a-zA-Z0-9_-]
  "expiresInDays": 30           // optional
}
```

**Response — `201 Created`**
```json
{
  "shortUrl": "http://localhost:8080/wiki",
  "shortCode": "wiki",
  "longUrl": "https://en.wikipedia.org/wiki/URL_shortening",
  "createdAt": "2026-08-06T18:19:02.318Z",
  "expiresAt": "2026-09-05T18:19:02.318Z"
}
```

**Errors**

| Status | Body `message` example |
|---|---|
| `400` | `longUrl must use http or https scheme` / `customAlias must be 3-12 characters` |
| `409` | `Custom alias 'stack' is already taken` |
| `429` | `Rate limit exceeded for API key 'demo-key'. Try again later.` |

Error body: `{ "timestamp", "status", "error", "message", "path", "fieldErrors" }`

### `GET /{shortCode}` — Redirect to the long URL

- `301` → `Location: <longUrl>` (click recorded asynchronously)
- `404` → unknown code
- `410` → expired code

### `GET /api/v1/stats/{shortCode}` — Click count

```json
{ "shortCode": "stack", "totalClicks": 2 }
```

### `GET /actuator/health` — Health

Exposes `db`, `redis`, `ping`, `diskSpace`, and the Redis **circuit breaker** state.

---

## 🏗️ Architecture

```
                        ┌─────────────────────────────┐
                        │      POST /api/v1/shorten   │
                        │  ┌───────────────────────┐  │
                        │  │ TokenBucketRateLimiter│──┼──► 429 after 100/hr
                        │  └───────────────────────┘  │
                        │        UrlApiController     │
                        └───────────┬─────────────────┘
                                    ▼
                        ┌─────────────────────────────┐
                        │    UrlShortenerService      │
                        │  validate → alloc → save    │
                        └───────┬─────────┬───────────┘
                                ▼         ▼
                      ┌────────────┐  ┌────────────┐
                      │  Redis     │  │ PostgreSQL │
                      │ (cache-aside)│  │ (source of │
                      │ circuit     │  │  truth)    │
                      │ breaker-F/O│  └──────┬─────┘
                      └────────────┘         │
                                            ▼
   GET /{code} ──► UrlShortenerService.resolve()
                    1. Redis hit?  ──► return (fast path)
                    2. miss  ──► DB  ──► populate Redis
                    3. Redis down ──► breaker opens ──► pure DB (fail-open)
                                           │
                                           ▼
                        ┌───────────────────────────────────┐
                        │  RedirectController                │
                        │    └─ AsyncClickRecorder (@Async) ─┼──► ClickEvent (click_events)
                        └───────────────────────────────────┘        ▲
                                        GET /api/v1/stats/{code} ─────┘
```

### Key design decisions

1. **Base62 codes** — 62⁷ ≈ 3.5 trillion combos; collision retry up to 5 attempts; only the DB decides uniqueness (no distributed counter needed at this scale).
2. **Cache-aside + circuit breaker** — Redis adds latency risk on the hot path, so a Resilience4j breaker wraps Redis calls and **fails open** to the DB the moment Redis misbehaves. Verified live: with Redis down the breaker hits `CIRCUIT_OPEN` and redirects still resolve.
3. **Token-bucket rate limiter** — in-memory, CAS-based, per API key; capacity 100, refill 100/hr. Single-instance scope; swap the interface for a Redis-based limiter in multi-instance deployments.
4. **Async analytics** — analytics must never affect redirect latency, so `ClickEvent` writes run on a bounded `analytics-*` executor and are best-effort (dropped + logged on failure).
5. **Negative caching** — unknown codes are negatively cached briefly to protect the DB from repeated-miss attacks (abuse protection).

---

## 🧰 Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 (Web, Data JPA, Validation, Actuator) |
| Database | PostgreSQL 16 (embedded via **zonky `embedded-postgres`** in dev) |
| Cache | Redis (Spring Data Redis / Lettuce) |
| Resilience | Resilience4j circuit breaker |
| Async | Spring `@Async` with bounded executor |
| Build | Maven 3.9 |

---

## 🗄️ Configuration

| Property | Default | Description |
|---|---|---|
| `app.base-url` | `http://localhost:8080` | Prefix for generated short URLs |
| `app.rate-limit.capacity` | `100` | Token bucket capacity per key |
| `app.rate-limit.refill-per-hour` | `100` | Token refill rate |
| `DATABASE_URL` | *(embedded PG)* | Production JDBC URL (e.g. `postgresql://…`) |
| `SPRING_DATA_REDIS_URL` | *(disabled)* | Production Redis URL (e.g. `rediss://…` for Upstash) |
| `server.port` | `8080` | HTTP port |

**Profiles**

- `embedded-pg` (default for local): boots a real PostgreSQL 16 via zonky.
- *(no profile)* Production: reads `DATABASE_URL` and optional `SPRING_DATA_REDIS_URL`.

---

## 🗺️ Project Structure

```
src/main/java/com/example/urlshortener/
├── UrlShortenerApplication.java      # Entry point (@EnableAsync)
├── api/
│   ├── UrlApiController.java         # POST /api/v1/shorten (rate-limited)
│   ├── RedirectController.java       # GET /{code} hot path
│   ├── StatsController.java          # GET /api/v1/stats/{code}
│   └── dto/                          # ShortenRequest/Response, ErrorResponse
├── analytics/
│   ├── AsyncClickRecorder.java       # @Async best-effort click persistence
│   └── ClickStatsService.java        # Read-side click counts
├── cache/
│   └── UrlCacheService.java          # Redis cache-aside + negative cache
├── config/
│   └── EmbeddedPostgresConfig.java   # zonky embedded PG 16 (dev profile)
├── domain/
│   ├── Url.java                      # urls table entity
│   └── ClickEvent.java               # click_events table entity
├── exception/
│   ├── DomainExceptions.java         # 400/404/409/410/429 exceptions
│   └── GlobalExceptionHandler.java   # consistent JSON error contract
├── ratelimit/
│   └── TokenBucketRateLimiter.java   # in-memory token bucket per API key
├── repository/
│   ├── UrlRepository.java
│   └── ClickEventRepository.java
├── service/
│   ├── UrlShortenerService.java      # orchestration / business rules
│   └── UrlValidationService.java     # URL scheme / loop / length checks
└── util/
    └── Base62Encoder.java            # secure random base62 code generator
```

---

## 🧭 Roadmap

- [x] Core shorten + redirect + expiry
- [x] Redis cache-aside with circuit-breaker fail-open
- [x] Token-bucket rate limiting (429)
- [x] Async click analytics + stats endpoint
- [x] Embedded PostgreSQL 16 (zero-setup dev)
- [ ] Unit + integration tests (JUnit 5, Testcontainers/H2 PG-mode)
- [ ] Dockerfile + docker-compose (Redis + Postgres)
- [ ] Bloom filter for cheap unknown-code fast-rejection
- [ ] Redis-based rate limiter (multi-instance)
- [ ] Admin API: list, delete, paginate mappings

---

## ✍️ Author

Built as a full Java backend project — Spring Boot, PostgreSQL, Redis, Resilience4j, async pipelines, and resilient-by-design degradation.
</｜｜DSML｜｜splan>