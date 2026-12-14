<div align="center">

# Hybrid Exchange

### A fully simulated stock & crypto exchange: fictional instruments, synthetic market data, virtual currency

![Java](https://img.shields.io/badge/Java-17+-ED8B00)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.2-6DB33F)
![Next.js](https://img.shields.io/badge/Next.js-16-000000)
![TypeScript](https://img.shields.io/badge/TypeScript-5-3178C6)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1)

</div>

---

## Overview

Hybrid Exchange (branded in the UI as *HD Investing Corporation*, a fictional firm) is a full-stack
**paper-trading exchange simulator**. It unifies a simulated stock market and a simulated
crypto-asset market behind one Spring Boot API and one Next.js interface. Users hold virtual cash,
manage several portfolios, and place market, limit and stop-loss orders. They can follow profit and
loss over time and browse synthetic price history.

**Everything is simulated:**

- **Instruments are fictional.** There are 10 invented equities (e.g. `ORBT` *Orbital Freight
  Systems*) and 10 invented crypto-assets (e.g. `AURX` *Aurex Coin*). They do not represent real
  companies or tokens; any overlap with a real ticker is coincidental.
- **Prices are synthetic.** A built-in, deterministic market model generates every quote and
  candle locally. No market data provider is contacted and no historical datasets are used.
- **Money is virtual.** Deposits, withdrawals, balances, orders and holdings are numbers in a local
  database. The application cannot place real trades or connect to any financial account.

The application runs **fully offline** once dependencies are installed. It needs no Docker, no
cloud services, no API keys and no AI services.

> **Project history.** Earlier versions of this repository (visible in the Git history) integrated
> live market data from Polygon.io, Coinbase Exchange and Finnhub. They also contained an
> experimental AI chat assistant: first OpenAI-based, later Ollama-based with a small RAG
> prototype. All of these were removed in the commit *"refactor: transition exchange to fully
> offline market simulation"*. The history is preserved intentionally; see
> [COMPLIANCE.md](COMPLIANCE.md).

---

## Implemented functionality

| Area | What exists today |
|:--|:--|
| Accounts | Registration and login with BCrypt-hashed passwords and JWT (HS256) tokens; logout with a token blacklist; rate limiting on login, register and price endpoints |
| Virtual cash | Deposit and withdraw virtual funds; every cash movement is recorded as a transaction |
| Portfolios | Multiple named portfolios per user; holdings with average cost basis; delete portfolio |
| Market orders | BUY/SELL executed immediately at the current synthetic price. A BUY larger than the available cash is reduced to the affordable quantity |
| Limit orders | BUY reserves cash up front; a scheduler fills orders when the market crosses the target, refunds price improvement, and supports cancellation with refund |
| Stop-loss orders | SELL-side stop orders, triggered by a scheduler when the price falls to or below the stop |
| Valuation & P&L | Per-holding market value, unrealised P&L (absolute and %), portfolio totals, reserved cash included in net worth |
| Market data | Quotes with 24h open/high/low/change/volume; OHLCV candles from 1-minute to monthly resolution |
| Watchlist | Server-side watchlist with prices |
| History | Full transaction history (buys, sells, deposits, withdrawals) |
| Concurrency | Pessimistic row locks (`SELECT … FOR UPDATE`) on user cash, holdings and pending orders; fills run in their own transactions |
| Observability | `/api/health` (database, cache, market info) and per-request logging |

---

## Technology stack

| Layer | Technology |
|:--|:--|
| Backend | Java 17+, Spring Boot 3.2 (Web, Security, Data JPA, Validation, Cache), Hibernate 6, JJWT, Lombok |
| Database | PostgreSQL 16 (primary); H2 2.x embedded (tests and optional zero-install profile) |
| Cache / security state | In-process TTL cache and key/value store (default); Redis (optional profile) |
| Frontend | Next.js 16 (App Router), React 18, TypeScript 5, Tailwind CSS 3, TanStack Query 5, Zustand, Recharts, Axios |
| Tests | JUnit 5, Spring Boot Test, MockMvc, AssertJ |

---

## Architecture

```
 Browser ──► Next.js (localhost:3000) ──/api rewrite──► Spring Boot API (localhost:8080)
                                                            │
             ┌──────────────────────────────────────────────┼─────────────────────────────┐
             │ controller/   REST endpoints (auth, users, portfolios, orders, limit/stop,  │
             │               prices, assets, watchlist, health)                           │
             │ service/      business logic: order execution, P&L, cash, portfolios       │
             │ scheduler/    periodic limit-order fills and stop-loss triggers (30 s)      │
             │ market/       MarketDataProvider ◄── SyntheticMarketDataProvider            │
             │                 SyntheticPriceModel · SyntheticInstrumentCatalog · Clock    │
             │ infrastructure/ ExpiringKeyValueStore (memory | redis) · TTL CacheManager   │
             │ repository/   Spring Data JPA (+ pessimistic locking queries)               │
             └──────────────────────────────────────────────┬─────────────────────────────┘
                                                            ▼
                                            PostgreSQL (or embedded H2)
```

### Synthetic market data

`SyntheticPriceModel` computes each instrument's price as a **pure function of
(seed, symbol, time)**:

- Time is quantised into ticks (default 5 s). Prices change once per tick.
- The log-price is the sum of 22 octaves of smoothly interpolated hashed noise. Octave *k* spans
  2<sup>k</sup> ticks, and its amplitude scales with σ·√horizon (σ is the instrument's annual
  volatility), mimicking Brownian variance scaling. This produces intraday wiggle and multi-week
  trends that fluctuate around each instrument's reference price.
- Because any timestamp can be evaluated directly, **quotes and historical candles are always
  consistent**, history does not change as time advances, and results are **bit-for-bit
  reproducible** (`StrictMath`) for a given seed on any machine.
- Volume is synthesised deterministically from each instrument's base daily volume, scaled by
  candle length and the size of the price move.
- Market time comes from an injectable `java.time.Clock`, so tests pin the market to a fixed
  instant and move it forward explicitly.

Configuration (`application.yml` → `app.market.*`, or environment variables):

| Property | Env | Default | Meaning |
|:--|:--|:--|:--|
| `seed` | `MARKET_SEED` | `20240601` | Same seed ⇒ same market |
| `tick-seconds` | `MARKET_TICK_SECONDS` | `5` | Price update granularity |
| `max-candles` | – | `2000` | Max candles per history request (most recent kept) |

History resolutions accepted by `/api/prices/{stock|crypto}/{symbol}/history`: `D`, `W`, `MO`,
`1H`, `4H`, `15M`… Numbers up to 240 are read as minutes (`1`, `5`, `60`); larger numbers are read as
seconds (`300`, `3600`, `86400`).

---

## Repository structure

```
hybrid_exchange/
├── exchange-backend/                 Spring Boot API
│   ├── src/main/java/com/exchange/
│   │   ├── config/                   security, CORS, cache, Redis (optional), seeders
│   │   ├── controller/               REST endpoints
│   │   ├── dto/  entity/  enums/     API contracts and JPA model
│   │   ├── exception/                global error handling
│   │   ├── infrastructure/           local cache + expiring key/value store
│   │   ├── market/                   synthetic market simulation
│   │   ├── repository/               Spring Data JPA repositories
│   │   ├── scheduler/                limit/stop order triggers
│   │   ├── security/                 JWT, rate limiting, token blacklist
│   │   └── service/                  business logic
│   ├── src/main/resources/           application.yml (+ -h2, -redis profiles)
│   └── src/test/                     unit and integration tests (H2, fixed market clock)
├── exchange-frontend/                Next.js app (pages, components, hooks, API client)
├── scripts/                          Docker-free setup / start / provisioning scripts
├── docker-compose.yml                OPTIONAL convenience only; not required
├── COMPLIANCE.md                     requirement-by-requirement evidence
├── ROADMAP.md                        proposed execution-engine milestones
├── LICENSE                           MIT
└── THIRD_PARTY_NOTICES.md            third-party material and licences
```

---

## Running locally (no Docker)

### Required runtime dependencies

| Tool | Version used during development | Required for |
|:--|:--|:--|
| JDK | 17 or newer (verified on 25) | backend |
| Maven | 3.8+ (verified on 3.9.12) | backend build/test |
| Node.js / npm | Node 20.9+ (required by Next.js 16; verified on 22.15 / npm 10.9) | frontend |
| PostgreSQL | 14+ (verified on 16.13), installed natively | default database; **optional** with the `h2` profile |
| Redis | – | **optional**, only with the `redis` profile |

### 1. Provision dependencies (one time, needs network)

```bash
./scripts/provision-dependencies.sh
```

This fills `~/.m2/repository` and `exchange-frontend/node_modules`. After that, every build, test
and run step works offline. Nothing it downloads is committed. On a machine without internet
access, these caches must be pre-provisioned by whoever prepares the workspace.

### 2. Database

**Option A — PostgreSQL (default, recommended).** With a natively installed server running:

```bash
./scripts/setup-postgres.sh            # creates role exchange_user / database exchange_db (idempotent)
# Linux packages usually need: PG_SUPERUSER=postgres ./scripts/setup-postgres.sh
```

Defaults: `jdbc:postgresql://localhost:5432/exchange_db`, user `exchange_user`, password
`exchange_password`. These are **development-only** credentials; override them with
`DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The schema is created and updated by Hibernate
(`ddl-auto: update`).

**Option B — embedded H2 (no database install).** Set `SPRING_PROFILES_ACTIVE=h2`. Data is stored in
`exchange-backend/data/` (git-ignored) using H2's PostgreSQL compatibility mode. Trade-offs:
H2 supports the row locks used for order execution, and the test suite runs on it, but it is not
PostgreSQL. Isolation semantics, lock timeouts and SQL dialect details differ, and concurrent load
behaviour has only been exercised by the tests. Use PostgreSQL to validate transactional behaviour.

### 3. Cache

By default the backend uses **in-process** implementations:

- a TTL cache for quotes (5 s) and assets (1 h);
- an expiring key/value store for the JWT blacklist and rate-limit counters.

Differences from Redis: state is per-process, is lost on restart (a logged-out token becomes valid
again until it expires), and is not shared across backend instances. To use a natively installed
Redis instead, set `SPRING_PROFILES_ACTIVE=redis` (combine as `h2,redis` if needed; `REDIS_HOST` and
`REDIS_PORT` are configurable). In Redis mode the server must be running, because login and price
requests depend on it.

### 4. Start the backend

```bash
./scripts/start-backend.sh                 # mvn spring-boot:run on http://localhost:8080
OFFLINE=1 ./scripts/start-backend.sh       # same, Maven offline mode
SPRING_PROFILES_ACTIVE=h2 ./scripts/start-backend.sh
```

Or build and run the jar:

```bash
cd exchange-backend
mvn -o package                             # compiles and runs all tests
java -jar target/exchange-backend-1.0.0.jar
curl http://localhost:8080/api/health
```

### 5. Start the frontend

```bash
./scripts/start-frontend.sh                # npm run dev on http://localhost:3000
./scripts/start-frontend.sh build && ./scripts/start-frontend.sh start   # production build
```

The frontend proxies `/api/*` to `http://localhost:8080` and calls the API at
`NEXT_PUBLIC_API_URL` (default `http://localhost:8080/api`). It uses the system font stack and
loads no remote fonts, scripts or images. The scripts set `NEXT_TELEMETRY_DISABLED=1`; set it
yourself if you run `npm` directly.

### Development accounts

On startup the backend creates these fictional accounts if they do not exist. Disable this with
`SEED_DEMO_ACCOUNTS=false`.

| Username | Password | Virtual cash |
|:--|:--|:--|
| `demo_trader` | `demo-pass-123` | 100,000.00 |
| `sim_analyst` | `sim-pass-123` | 25,000.00 |

These credentials are for local development only. You can also register new accounts; no e-mail
verification or external identity provider is involved.

### Tests

```bash
cd exchange-backend && mvn -o test         # 59 tests: market model, provider, cache/store, HTTP flows, concurrency
cd exchange-frontend && npm run lint && npx tsc --noEmit && npm run build
```

Integration tests boot the whole application on in-memory H2 with the market clock fixed at
`2026-03-02T15:00Z` and seed `424242`, so every price they observe is reproducible.

---

## Known limitations

- **Execution model.** Orders execute against the synthetic quote. There is no order book,
  matching engine, partial fill, spread, fee or slippage. Limit and stop orders are polled every
  30 s rather than evaluated on every tick, so which orders fill depends on poll timing.
- **Correctness guarantees.** Each market order and each limit/stop fill is one database
  transaction with row locks, so a crash rolls back cleanly. There are, however, no idempotency
  keys (a retried request executes twice), no reservation of SELL quantity, no command sequence
  numbers and no record of execution inputs, so execution cannot be replayed.
- **Correlation.** Instruments move independently (no sector or market factor, no regimes or
  events).
- **Schema management.** Hibernate `ddl-auto: update`; there are no versioned migrations.
- **Market data delivery.** Prices are polled over REST; there is no streaming/WebSocket feed.
- **Portfolio chart.** The portfolio performance chart is interpolated client-side between the
  first purchase and the current value; it is not reconstructed from transactions.
- **Lint warnings.** `npm run lint` (ESLint 9, `eslint-config-next` 16) passes with 0 errors. 18
  warnings remain from the React Compiler readiness rules (`set-state-in-effect`, `purity`,
  `preserve-manual-memoization`); they flag working but non-idiomatic effect and state patterns
  that need refactoring.
- **Frontend tests.** There are no automated frontend tests in the repository yet.
- **Old local databases.** Databases created by earlier versions still contain the real-world
  tickers. These are deactivated on startup and their holdings fall back to cost-basis valuation.
  Recreate the database for a clean simulation.
- **Docker.** `docker-compose.yml` / `Dockerfile` remain as optional conveniences and were not
  re-verified after this change.

## Project direction (proposed, not implemented)

The application above is the foundation. The next stage of the project is one system: a
**deterministic, crash-recoverable execution engine**. The question it has to answer is how to
process concurrent orders with low latency while guaranteeing that the exchange state can be
rebuilt exactly after a process failure, without losing accepted orders, duplicating trades or
corrupting balances.

Planned capabilities include in-memory order books with price-time priority, sequenced commands,
atomic cash and asset reservations, idempotent submission, a durable journal, snapshots,
deterministic replay, crash recovery with fault injection, and invariant-checked workload tests.
The key architectural choice (database vs. journal as the source of truth) is still open.
[ROADMAP.md](ROADMAP.md) describes the current limitations in the code, failure scenarios,
architecture options and milestones. **None of it is implemented yet.**

## License

The original source code and documentation are released under the [MIT License](LICENSE),
© 2025-2026 Hamed Dawoudzai.

The frontend includes 17 inline icon outlines from Heroicons v1.0.6 (MIT, © 2020 Refactoring UI
Inc.). They remain under their own licence; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
The brand mark is original SVG artwork, and no web fonts or image files are included.

Third-party dependencies are not included in this repository. They are downloaded at build time
and remain under their own licenses (mostly Apache-2.0, MIT, ISC and BSD; some, such as Hibernate
ORM and Logback, are LGPL or EPL). Redistributing a built artifact, such as the backend jar,
must respect those licenses. Details are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

<div align="center">

Built by [Hamed Dawoudzai](https://github.com/HamedDawoudzai)

</div>
