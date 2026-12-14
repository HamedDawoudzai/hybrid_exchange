# Hybrid Exchange — Roadmap: a deterministic, crash-recoverable execution engine

This roadmap is a proposal. Nothing described under "Proposed" or in the milestones exists yet.
The section *Current implementation* describes only what is in the source code today.

## 1. The central problem

> How can an exchange process concurrent financial transactions with low latency while
> guaranteeing that its state can be reconstructed deterministically after an unexpected process
> failure, without losing accepted orders, duplicating trades or corrupting balances?

Every milestone below serves that question. The other parts of the application (UI, synthetic
market, portfolios) stay as they are, except where the engine needs them to change. They act as
the engine's client, its source of market inputs, and its read models.

## 2. Current implementation (grounded in the code)

| Concern | What the code does today | Where |
|:--|:--|:--|
| Market orders | `placeOrder` runs in one `@Transactional` method: locks the user row (`SELECT … FOR UPDATE`), reads the current synthetic quote, updates cash and the holding, and inserts a `COMPLETED` `Order` row. There is no counterparty; the trade is against the quote. A BUY larger than the available cash is silently reduced to the affordable quantity. | `OrderServiceImpl` |
| Limit / stop orders | Stored as `PENDING` rows. `LimitOrderScheduler` and `StopOrderScheduler` (`@Scheduled(fixedRate = 30000)`, on Spring's default single scheduler thread) load all pending rows, compare each to the current quote, and fill eligible orders one by one. | `LimitOrderServiceImpl`, `StopOrderServiceImpl`, `scheduler/*` |
| Fill atomicity | Each fill is a separate `REQUIRES_NEW` transaction: lock the order row, re-check `status == PENDING`, lock the user, then the holding, update cash and quantity, insert an `Order` row, and mark the order `FILLED`. | `fillLimitOrder`, `triggerStopOrder` |
| Reservations | A limit BUY subtracts `targetPrice × quantity` from `cashBalance` and stores it as `reservedAmount`. **SELL quantity is never reserved**; a limit SELL and a stop SELL can both claim the same shares, and the second is cancelled at fill time. | `LimitOrderServiceImpl`, `StopOrderServiceImpl` |
| Ordering | No sequence numbers. Order of execution is the order in which database transactions acquire row locks; `createdAt` timestamps are the only ordering metadata. | entities |
| Idempotency | None. No client order id, request id or `@Version` field exists, so a retried `POST /api/orders` executes twice. | `OrderRequest`, entities |
| Trade records | `Order` rows record type, quantity, price and amount, but not which limit or stop order caused them. | `entity/Order.java` |
| Cash ledger | Deposits and withdrawals update `User.cashBalance` and insert a `DEPOSIT`/`WITHDRAW` `Order` row inside a `try/catch` that logs and continues on failure. | `UserServiceImpl.createCashTransaction` |
| Market inputs | `SyntheticPriceModel` is a pure function of (seed, symbol, time). Time comes from an injectable `Clock`, so tests can pin the market; in production it is the wall clock. | `market/*` |
| Source of truth | PostgreSQL (or H2) through JPA. There is no in-memory engine state, no journal and no snapshot. | `repository/*` |
| Tests | 59 backend tests, including one concurrency test (8 parallel market BUYs on one account, checking cash conservation and holdings). No tests for limit/stop races, duplicates or crashes. | `src/test/**` |

### What this means for the central problem

- **Crash safety today comes from the database, not from design.** A process kill during a fill
  rolls back the open transaction. Balances stay consistent, but the order is evaluated again later
  against a different price, so the outcome is not reproducible.
- **Execution is not deterministic.** Which limit orders fill, and at what price, depends on when the
  30-second poll happens to run, on wall-clock time, and on lock acquisition order. A price that
  crosses a limit and comes back between polls is never seen.
- **There is no history to replay.** The database stores current state plus trade rows; the inputs
  that produced them (commands, prices, timestamps) are not recorded.
- **Duplicates are possible** wherever a client retries, because nothing identifies a request.
- **There is no matching.** Users never trade with each other, so price-time priority, partial
  fills and cancel/fill races do not exist yet.

## 3. Failure scenarios the engine must handle

These scenarios define "correct". Each should eventually become an automated test.

1. **Kill -9 during settlement.** A buy and a sell are matched; the process dies part-way through
   applying the trade. On restart the engine must determine whether the orders were accepted,
   whether matching happened, whether the trade was durably recorded, which cash and asset
   reservations were applied, whether settlement completed, and whether any consumer already
   processed the trade event. It must then reach a valid state without applying any financial
   effect twice.
2. **Duplicate submission.** The client sends an order, the server accepts it, and the response is
   lost; the client retries with the same request id. Exactly one order must exist. A retry with
   the same id and *different* parameters must be rejected.
3. **Concurrent orders on one account.** Many orders race for the same cash or shares. The sum of
   reservations must never exceed what the account holds, and no reservation may be lost.
4. **Partial fill vs. cancel.** A resting order is partially filled while a cancel for it is in
   flight. The filled quantity must settle, the remainder must be cancelled, and the remaining
   reservation must be released exactly once, whichever arrives first.
5. **Replay divergence.** Replaying the journal from a snapshot produces a different book or
   balance than the live run. Typical causes: reading wall-clock time or the live price inside the
   engine, unordered collection iteration, inconsistent `BigDecimal` rounding, or identifiers
   generated non-deterministically. Replay must detect divergence (e.g. via per-sequence state
   hashes), not only avoid it.
6. **Crash during snapshot.** A partially written snapshot must never be loaded; recovery must fall
   back to the previous snapshot plus a longer journal replay.
7. **Torn or corrupted journal tail.** The last record is partially written. Recovery must detect it
   (length plus checksum) and truncate, without losing earlier acknowledged commands.

## 4. Architecture options (decisions to make during the sessions)

| | A. Database remains authoritative | B. Journal is authoritative | C. Journal inside PostgreSQL |
|:--|:--|:--|:--|
| Idea | Keep JPA rows as truth. An in-memory book is a cache rebuilt from `PENDING` orders on start; each command is one DB transaction. | A single-threaded engine applies sequenced commands from an append-only journal; the database becomes a projection rebuilt from events. | Commands are appended to a sequenced table in the same transaction that assigns their sequence number; the engine applies them in order and records an "applied up to N" watermark atomically with each settlement. |
| Strengths | Reuses existing ACID guarantees and locking; smallest change. | Deterministic replay by construction; full audit history; latency is not bound by row-level locking. | Reuses PostgreSQL durability and backups; exactly-once effects through the watermark. |
| Weaknesses | Throughput bound by commit latency; the book can diverge from the DB if a commit fails after the in-memory mutation; history is still not replayable. | Must build durable append (fsync policy, checksums, torn writes); projections are eventually consistent; command schema must be versioned. | Database is still on the hot path; ordering depends on a DB sequence; still needs snapshots. |
| Fits scenarios | 1 (via rollback), 3 | 1–7 | 1–5, partly 6–7 |

Open questions to settle with measurements, not up front:

- Are journal entries **commands** (inputs) or **events** (outputs), or both?
- Where do sequence numbers come from, and how does a sequence number relate to the HTTP request?
- `fsync` per command or group commit? What latency and loss window is acceptable?
- **Time and prices are inputs.** Because synthetic quotes depend on the clock, every command that
  uses a price must carry the timestamp or price it used, so replay never reads the live clock.
- How do synthetic liquidity orders enter: journaled like user orders, or re-derived from the seed?
- Snapshot format, frequency, and how to version it.
- Rounding policy: a single documented `BigDecimal` scale and rounding mode for every financial
  calculation in the engine.

## 5. Milestones

Estimates are honest ranges for one engineer including tests and review; depth discovered during
the work will move them. Every milestone splits into tasks of at least three hours that can each be
tested on their own. Total: roughly **86–196 hours**.

```
M1 Invariants & sim harness ─► M2 Order book & matching ─► M3 Sequenced single-writer execution
                                                                     │
                       M4 Reservations & settlement ◄────────────────┤
                                     │                               ▼
                                     └──────────► M5 Durable journal ─► M6 Idempotency
                                                         │
                                                         ▼
                                    M7 Snapshots & deterministic replay ─► M8 Crash recovery & fault injection
                                                                                  │
                          M9 Concurrent workload validation ◄─────────────────────┘
                          M10 Market data projections & streaming (after M3/M5)
                          M11 Benchmarking & optimisation (last)
```

### M1 — Execution invariants and deterministic simulation harness (8–16 h)
- **Limitation:** Correctness is only checked by example-based tests; there is no definition of a
  valid exchange state and no way to run a reproducible multi-user session.
- **Components:** `src/test/**`, `market/SyntheticPriceModel`, `Clock` wiring, entities.
- **Problem:** Define invariants (e.g. cash + reserved cash + value of trades conserves money;
  reserved ≤ total; no negative holdings; every fill is backed by a reservation). Build a seeded
  harness that generates order flow and checks invariants after every step.
- **Trade-offs:** Check invariants inside the engine (cost on the hot path) or only in tests and
  recovery.
- **Acceptance:** The harness reproduces the same run for the same seed and reports the first
  invariant violation with the sequence that caused it. It runs against the current implementation
  and exposes the known SELL over-commitment.
- **Testing:** Property-based tests; seeded randomized scenarios; minimised failing cases.

### M2 — In-memory order book and matching (12–24 h)
- **Limitation:** No order book; orders fill against a quote; no partial fills; no interaction
  between users.
- **Components:** new `matching/` package; `LimitOrder`/`StopOrder` entities; `OrderServiceImpl`.
- **Problem:** Per-instrument central limit order book with price levels and FIFO queues;
  price-time priority; partial fills; cancel; deterministic trade generation. Synthetic liquidity
  quotes around the model price so a counterparty always exists.
- **Trade-offs:** `TreeMap` of levels vs. arrays/heaps; object allocation per order; how
  synthetic liquidity interacts with user orders.
- **Guarantees:** For a given ordered command list, identical trades and identical book.
- **Acceptance:** Table-driven matching cases; quantity conservation; existing API endpoints keep
  their contracts.
- **Testing:** Unit tables, property tests (no crossed book after matching), golden sequences.

### M3 — Deterministic command sequencing and execution (8–16 h)
- **Limitation:** Ordering is implicit in lock acquisition; the 30 s schedulers make fills depend on
  wall-clock timing.
- **Components:** order services, `scheduler/*`, controllers.
- **Problem:** Convert requests into commands with a total order (sequence numbers) and apply them
  through a single writer per book (or a global writer). Replace polling with price-tick commands so
  stops and limits react to every tick, in order.
- **Trade-offs:** One global sequence vs. one per instrument; synchronous request/response over an
  asynchronous engine; back-pressure when the queue fills.
- **Acceptance:** The same command list always produces the same trades, independent of thread
  scheduling; stop orders trigger on the first eligible tick.
- **Testing:** Concurrency tests that shuffle arrival timing but fix the sequence; determinism
  checks across repeated runs.

### M4 — Atomic reservations and settlement (8–18 h)
- **Limitation:** Only limit BUY cash is reserved; SELL quantity is not; trade rows do not reference
  their originating order.
- **Components:** `User`, `Holding`, order entities, `AccountLockService`, settlement code.
- **Problem:** Explicit available/reserved balances for cash and every holding; reserve on accept,
  consume on fill, release on cancel or expiry; settle each trade atomically and link it to both
  orders.
- **Guarantees:** available + reserved = total at every sequence number; no double release.
- **Acceptance:** M1 invariants hold for randomized partial-fill/cancel sequences (scenario 4).
- **Testing:** Invariant harness; race tests for cancel vs. fill.

### M5 — Durable command / event journal (8–20 h)
- **Limitation:** Inputs are not recorded; nothing can be replayed.
- **Components:** new `journal/` package; engine entry point; configuration.
- **Problem:** Append-only, length-prefixed, checksummed records with explicit durability points;
  choose option B or C from section 4 based on measurements.
- **Trade-offs:** fsync policy vs. latency; file vs. PostgreSQL table; command vs. event records.
- **Acceptance:** An acknowledged command survives a kill -9; a torn tail is detected and truncated
  (scenario 7).
- **Testing:** Fault-injecting writer (truncate, corrupt, crash at every write boundary).

### M6 — Idempotent processing and transactional consistency (6–14 h)
- **Limitation:** No request identity; retries duplicate orders.
- **Components:** request DTOs, controllers, journal, projection writers.
- **Problem:** Client request ids recorded in the journal; dedupe on accept; idempotent projection
  consumers using the applied-sequence watermark; schema migrations replacing `ddl-auto: update`.
- **Acceptance:** Scenario 2 passes, including a retry with conflicting parameters; projections
  reach the same state after redelivery.
- **Testing:** Retry storms; replay of already-applied sequences.

### M7 — Snapshots and deterministic replay (8–18 h)
- **Limitation:** Recovery would have to replay from the beginning; divergence would go unnoticed.
- **Components:** engine state, journal, new `snapshot/` package.
- **Problem:** Consistent snapshots of books, balances and reservations at a sequence number;
  replay from snapshot plus journal; per-sequence state hashes to detect divergence (scenario 5).
- **Trade-offs:** Snapshot frequency vs. recovery time; stop-the-world vs. copy-on-write.
- **Acceptance:** Live state hash equals replayed state hash at every checkpoint; a deliberately
  introduced non-determinism is detected.
- **Testing:** Replay of long seeded sessions; mutation tests that inject non-determinism.

### M8 — Crash recovery and fault-injection testing (10–24 h)
- **Limitation:** No recovery procedure; no failure testing.
- **Components:** startup path, journal, snapshots, projections.
- **Problem:** On start, load the newest valid snapshot, replay the journal, reconcile projections,
  then resume accepting commands. Automate kill -9 at chosen points (scenarios 1, 6, 7).
- **Acceptance:** For crashes injected at every settlement step, recovered state satisfies all
  invariants and matches an uninterrupted run with the same inputs.
- **Testing:** Process-level fault injection (child JVM killed at hook points); repeated runs.

### M9 — Concurrent workload validation (6–14 h)
- **Limitation:** One concurrency test covering market BUYs only.
- **Problem:** Seeded multi-user workloads (many accounts, mixed order types, cancels, retries)
  exercising the full path through HTTP, with invariant checks and recovery in the loop.
- **Acceptance:** Zero invariant violations across N seeds; failures reproduce from the seed.

### M10 — Market data projections and streaming (6–16 h)
- **Limitation:** The frontend polls REST endpoints every 10–30 s; there is no order book view.
- **Problem:** Read models built from engine events (top of book, depth, trades, portfolio
  updates), streamed over a local WebSocket with sequence numbers and gap recovery.
- **Acceptance:** A client that reconnects recovers without gaps; the UI shows book depth.

### M11 — Benchmarking and optimisation (6–16 h)
- **Limitation:** No measurements exist.
- **Problem:** Reproducible benchmarks (JMH for matching; HTTP load for end-to-end) on seeded
  workloads; latency percentiles with and without journaling; targeted optimisation.
- **Acceptance:** Documented baselines and improvements; a regression threshold in a dedicated
  test profile.

## 6. Out of scope for this roadmap

UI redesign, new asset classes, additional portfolio analytics, and AI/ML features of any kind.

## 7. Cross-cutting housekeeping

- Resolve the 18 React Compiler lint warnings and add frontend tests.
- Replace remaining `RuntimeException` paths with typed errors as code is touched.
