# miniurl

A minimal URL shortener service. This is the baseline version, built with Spring Boot and PostgreSQL. Later versions will move to serverless Quarkus, and their Gatling results will be compared against this one.


### Request flows

**`POST /shorten`**
1. Validate the body:
   - `redirectUrl` is http(s) and at most 8000 chars.
   - `expiry_at` is required and must be in the future.
   - `alias`, if given, matches `[A-Za-z0-9_-]{3,32}`.
2. If an alias is given, use it, or return `409` if it is already taken.
3. Without an alias, generate a 6-char case-sensitive Base62 code (`SecureRandom`, about 56.8 billion combinations), retrying up to 5 times on collision.
4. Insert the row. The unique index on `short_code` is the final guard against races, and a violation also returns `409`.
5. Return `201 Created` with a `Location` header and a JSON body.

**`GET /{code}`** (one transaction)
1. Look up an active row: `short_code = ? AND deleted = false`.
2. If no row is found, return `404`.
3. If `expiry_at` is in the past, mark the row `deleted = true` (soft delete) and return `404`.
4. Otherwise run `UPDATE … SET clicks = clicks + 1` and hand the target to the `RedirectHandler`.

### Data model

Defined in plain SQL in [schema.sql](src/main/resources/schema.sql), applied at startup with `CREATE … IF NOT EXISTS`. Hibernate DDL is turned off.

| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT` identity | primary key |
| `short_code` | `VARCHAR(32)` | **unique index** `ux_short_url_short_code`, case-sensitive |
| `redirect_url` | `VARCHAR(8000)` | |
| `created_at` | `TIMESTAMPTZ` | |
| `expiry_at` | `TIMESTAMPTZ` | |
| `clicks` | `BIGINT` | incremented on every successful GET |
| `deleted` | `BOOLEAN` | soft-delete flag, set when an expired link is requested |

### Profiles

| Profile | `GET /{code}` behaviour | Use |
|---|---|---|
| default | `302 Found` with `Location: <redirectUrl>` | normal operation |
| `eval` | logs `[eval] redirect <code> -> <url>` and returns `200` with JSON | load testing, so Gatling never hits the target sites |

The profile is selected with `SPRING_PROFILES_ACTIVE`.

## API

```http
POST /shorten
Content-Type: application/json

{ "alias": "docs", "redirectUrl": "https://example.com/docs", "expiry_at": "2027-01-01T00:00:00Z" }
```
```http
HTTP/1.1 201 Created
Location: http://localhost:8080/docs

{ "shortUrl": "http://localhost:8080/docs", "shortCode": "docs" }
```

`alias` is optional. The body also accepts `redirect_url` and `expiryAt`.

| Status | When |
|---|---|
| `201` | created |
| `400` | validation failed |
| `409` | alias or code already in use |

```http
GET /docs   ->   302 Found, Location: https://example.com/docs
```
An unknown, expired or deleted code returns `404`.

## Running

**With Docker (recommended).** No local JDK is needed.

```bash
docker compose up -d --build                           # app on :8080, postgres on :5432
SPRING_PROFILES_ACTIVE=eval docker compose up -d       # run with the eval profile
docker compose down                                    # stop (add -v to drop the DB volume)
```

**Locally.** Requires JDK 21 and a running Postgres. Defaults match the compose DB.

```bash
./mvnw spring-boot:run
./mvnw test        # uses in-memory H2 in PostgreSQL mode
```

### Configuration

| Env var | Default | Purpose |
|---|---|---|
| `MINIURL_BASE_URL` | `http://localhost:8080` | prefix of the returned short URL |
| `DB_URL` | `jdbc:postgresql://localhost:5432/miniurl` | JDBC URL |
| `DB_USER` / `DB_PASSWORD` | `miniurl` / `miniurl` | DB credentials |
| `DB_POOL_SIZE` | `20` | Hikari max pool size |
| `SPRING_PROFILES_ACTIVE` | `default` | `eval` for load tests |

In compose, the app container is limited to **2 CPUs / 1 GB** and Postgres to **1 CPU / 512 MB**. These fixed limits keep results comparable across versions.

## Load testing

The load test is a [Gatling](https://gatling.io) (open source) Java project in [load-test/](load-test/). The script runs everything in Docker:

```bash
./load-test/run-loadtest.sh
USERS_PER_SEC=200 DURATION_SEC=120 READS_PER_USER=20 ./load-test/run-loadtest.sh
KEEP_RUNNING=1 ./load-test/run-loadtest.sh             # leave app + db up afterwards
```

1. Builds and starts `db` and `app` with the `eval` profile.
2. Runs [MiniUrlSimulation](load-test/src/test/java/miniurl/MiniUrlSimulation.java) in a Maven container (the `gatling` compose service) on the compose network.
3. Writes the HTML report to `load-test/target/gatling/<run>/index.html`, then stops the stack.

Each virtual user does `POST /shorten` once, then `GET /{code}` `READS_PER_USER` times, for a read-heavy mix. Redirects are not followed. The run fails if more than 1% of requests fail.

| Variable | Default |
|---|---|
| `USERS_PER_SEC` | 50 |
| `RAMP_SEC` | 10 |
| `DURATION_SEC` | 60 |
| `READS_PER_USER` | 10 |

## Known limitations and next steps

This first version is deliberately simple. Items to tackle in later updates:

- **Every GET is a write.** The SELECT plus UPDATE on `clicks` causes row-lock contention on popular links. Options are a single `UPDATE … RETURNING`, async or batched click counting, and caching the code-to-URL lookup.
- **Expired aliases stay reserved.** The unique index covers soft-deleted rows; a partial index `WHERE deleted = false` would fix this. Expired rows are only marked when someone requests them, so they also need a periodic cleanup job.
- **Collision handling** runs a pre-check SELECT. It could rely on the unique index and retry instead, or use a sequence-based Base62 code.
- **Migrations:** move `schema.sql` to Flyway or Liquibase.
- **Observability:** add Actuator, Micrometer and Prometheus for health checks and latency histograms.
- **Benchmark hygiene:** fresh DB per run, warm-up phase, load generator on a separate host, `eval` logging kept identical across implementations.
