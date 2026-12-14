# Hybrid Exchange — Engineering Roadmap

## Vision

Grow Hybrid Exchange from a paper-trading app into a **technically realistic exchange simulator**.
That means a real matching engine with an order book, transactionally correct reservation of funds
and assets, a configurable synthetic market, event-driven processing, streaming market data,
crash recovery, and measured performance. It stays fully local and fully simulated throughout:
fictional instruments, synthetic prices, virtual currency, and no AI or ML components.

The milestones below are candidates, not commitments. The project owner chooses which to pursue
and in what order. Each one is scoped as a coherent, reviewable unit of engineering work, with
implementation, tests and review.

## Current baseline (what exists today)

| Component | State | Main files |
|:--|:--|:--|
| Market data | Deterministic synthetic model (multi-octave value noise, tick-quantised, seedable), 20 fictional instruments, quotes + OHLCV candles | `market/*` |
| Market orders | Execute immediately at the synthetic quote; BUY auto-reduces to affordable quantity | `OrderServiceImpl` |
| Limit / stop orders | Stored as rows; a `@Scheduled` job polls every 30 s and fills in a `REQUIRES_NEW` transaction | `LimitOrderServiceImpl`, `StopOrderServiceImpl`, `scheduler/*` |
| Consistency | Pessimistic `FOR UPDATE` locks on user, holding and pending order rows; lock order User → Holding | `AccountLockService`, repositories |
| Cash reservation | Limit BUY subtracts reserved cash from the balance; no reservation for SELL quantity | `LimitOrderServiceImpl` |
| Accounting | Average cost basis per holding; unrealised P&L; no realised P&L ledger | `PortfolioServiceImpl`, `HoldingResponse` |
| Portfolio history chart | Interpolated in the browser between cost basis and current value (not real history) | `PortfolioChart.tsx` |
| Delivery | REST polling (10–30 s) from the frontend | `hooks/*` |
| Persistence | PostgreSQL (or H2), schema via Hibernate `ddl-auto: update`, no migrations, no event log | `application*.yml` |
| Tests | 59 backend tests (unit + MockMvc integration + one concurrency test); no frontend tests | `src/test/**` |

## Dependency graph

```
M3 Consistency & reservations ──► M2 Matching engine ──► M5 Event-driven core ──► M7 Streaming market data
          │                                │                     │
          ▼                                ▼                     ▼
M4 Risk & accounting               M6 Backtesting & replay ◄── M8 Crash recovery & durability
          ▲                                ▲
          └──────── M1 Market simulation ──┘
                                                      M9 Performance engineering (after M2/M5)
```

M1 and M3 have no prerequisites and are good starting points. M2 benefits from M3's reservation
model. M5 makes M7 and M8 much simpler. M9 needs something worth measuring (M2 and M5).

---

## M1 — Advanced synthetic market simulation

- **Existing:** `SyntheticPriceModel` produces independent, stationary price paths per instrument.
  Volatility is fixed per instrument, and there are no regimes, events or correlations.
- **Limitation:** Markets look plausible in isolation but never trend together, never crash, and
  cannot be sped up or scripted, which limits testing of stops, limits and risk.
- **Proposed:** A factor model (market and sector factors plus idiosyncratic noise) with
  configurable correlation; regime switching (calm/volatile/trending) driven by a seeded Markov
  chain; scheduled or random market events (gaps, halts); configurable simulation speed via the
  injected `Clock`; scenario files that pin seed, regime schedule and events.
- **Components:** `market/` (new `MarketFactorModel`, `RegimeSchedule`, `ScenarioLoader`), `MarketSimulationProperties`, `Clock` wiring.
- **Challenges:** Keeping random access, so that history is still a pure function of time while
  regimes are path-dependent (e.g. precomputing regime boundaries per window). Calibrating
  amplitudes so correlations and volatility match configuration. Keeping quotes and candles
  consistent.
- **Acceptance criteria:** Empirical pairwise correlation over N days is within tolerance of the
  configured matrix. Regime volatility ratios hold within tolerance. The same scenario and seed
  reproduces identical candles. Accelerated time runs limit/stop triggering correctly.
- **Testing:** Statistical property tests with fixed seeds, golden-file candle snapshots,
  clock-acceleration integration tests.
- **Why substantial:** Numerical modelling plus determinism constraints plus statistical
  verification.

## M2 — Order matching engine

- **Existing:** No order book. Orders fill against the synthetic quote, entirely and instantly
  (market) or when polled (limit/stop).
- **Limitation:** No price-time priority, no partial fills, no interaction between users' orders, no
  spread or liquidity.
- **Proposed:** A per-instrument central limit order book (price levels with FIFO queues).
  Price-time priority matching, partial fills, cancel/amend, an order lifecycle state machine
  (`NEW → PARTIALLY_FILLED → FILLED / CANCELLED / REJECTED`), and trade records. Synthetic
  liquidity providers quote around the model price, so user orders always have a counterparty.
- **Components:** New `matching/` package (`OrderBook`, `MatchingEngine`, `Trade`), a unified
  order entity or a migration of the limit/stop tables, `OrderServiceImpl`, new trades API,
  frontend order book view.
- **Challenges:** Efficient bid/ask structures (e.g. `TreeMap` of levels plus intrusive queues),
  a single-writer model per book, keeping DB state and the in-memory book consistent, and
  migrating existing order types without breaking the API.
- **Acceptance criteria:** Deterministic matching for a given input sequence; price-time priority
  respected; partial fills update reservations and holdings exactly; cancels release the remaining
  reservation; existing endpoints keep working.
- **Testing:** Table-driven matching tests, property-based tests (conservation of quantity and
  cash), replayed order sequences with expected trades, API regression tests.
- **Why substantial:** Core exchange data structures and lifecycle semantics with strict
  correctness requirements.

## M3 — Transaction consistency and concurrency

- **Existing:** Pessimistic locks on cash and holdings. Limit BUY reserves cash by reducing the
  balance. The concurrency test covers parallel market buys only.
- **Limitation:** SELL-side quantity is not reserved, so several pending limit/stop SELLs can
  over-commit one holding (they are cancelled at fill time instead). Clients have no idempotency
  keys. Fill paths are guarded only by status checks. Lock timeouts and retries are not tuned.
- **Proposed:** Explicit `available` vs `reserved` balances for cash and every holding, maintained
  atomically. Idempotency keys on order placement. Optimistic versioning on orders. Bounded retry
  on lock contention. Versioned schema migrations (e.g. Flyway) replacing `ddl-auto: update`.
- **Components:** `User`, `Holding`, order entities, `AccountLockService`, services, `GlobalExceptionHandler`, new migration scripts.
- **Challenges:** Defining invariants (available + reserved = total) and enforcing them under
  concurrency. Migrating existing data. Testing races deterministically.
- **Acceptance criteria:** Invariants hold after randomized concurrent workloads. Duplicate
  submissions with the same key execute once. Over-committing SELL orders is rejected at placement.
  Migrations run cleanly on PostgreSQL and H2.
- **Testing:** Multi-threaded stress tests with latches and invariant checks; repeated-key tests;
  migration tests on an empty and a populated database.
- **Why substantial:** Correctness under concurrency is hard to get right and requires careful
  test design.

## M4 — Portfolio risk and accounting engine

- **Existing:** Average-cost holdings and unrealised P&L. The portfolio chart is synthetic
  client-side interpolation.
- **Limitation:** No realised P&L, no position ledger, no historical portfolio valuation, no risk
  metrics.
- **Proposed:** A position ledger and realised P&L (average cost and FIFO lots). Portfolio value
  history reconstructed from transactions and synthetic candles, replacing the interpolated chart.
  Exposure by asset class, concentration, max drawdown, and simulated stress scenarios (apply M1
  shocks). A reconciliation job that recomputes balances from the ledger and flags drift.
- **Components:** New `accounting/` package, `PortfolioServiceImpl`, new endpoints, `PortfolioChart.tsx`.
- **Challenges:** Lot accounting with partial fills (after M2), efficient historical valuation, and
  exact `BigDecimal` rounding policies.
- **Acceptance criteria:** Realised + unrealised P&L reconciles to net cash flow. Drawdown matches
  a reference computation. The chart reflects actual transactions. Reconciliation reports zero
  drift on consistent data.
- **Testing:** Golden accounting scenarios, property tests on the ledger, reconciliation tests with
  injected corruption.
- **Why substantial:** Financial accounting semantics plus time-series reconstruction.

## M5 — Event-driven exchange architecture

- **Existing:** Synchronous service calls; schedulers poll the database.
- **Limitation:** No record of what happened and in what order; tight coupling between execution,
  portfolio updates and notifications.
- **Proposed:** Domain events (`OrderAccepted`, `OrderFilled`, `TradeExecuted`, `CashMoved`,
  `PortfolioUpdated`), published through a transactional outbox table and dispatched in-process
  with ordered, at-least-once delivery and idempotent consumers. The polling schedulers are
  replaced by tick-driven evaluation.
- **Components:** New `events/` package, outbox table and relay, services emitting events,
  consumers for portfolio and notification updates.
- **Challenges:** Ordering per aggregate, exactly-once effects via idempotency, failure handling
  and retries, and keeping it local (no external broker).
- **Acceptance criteria:** Every state change has a persisted event. Consumers are idempotent under
  redelivery. Event order per order/account is preserved. Stop/limit triggers react within one
  tick.
- **Testing:** Outbox relay tests with failure injection, redelivery tests, ordering tests.
- **Why substantial:** Architectural refactor with reliability guarantees.

## M6 — Historical backtesting and market replay

- **Existing:** The synthetic history can be queried, but nothing replays it through the order
  path.
- **Proposed:** A backtesting engine that replays synthetic history (M1 scenarios) through the
  same execution logic, with **rule-based strategies only** (moving-average crossover, breakout,
  rebalancing). Includes transaction costs, slippage models, and metrics (return, volatility,
  Sharpe, max drawdown, turnover). Runs are reproducible from scenario and strategy configuration.
- **Components:** New `backtest/` package, a strategy SPI, a results API, a frontend results page.
- **Challenges:** Sharing execution code with live simulation without look-ahead bias,
  performance over long windows, and deterministic results.
- **Acceptance criteria:** The same inputs give identical results. No look-ahead (verified by
  tests). Metrics match reference calculations.
- **Testing:** Golden backtests, look-ahead detection tests, metric unit tests.

## M7 — Real-time market data infrastructure

- **Existing:** REST polling every 10–30 s.
- **Proposed:** A local WebSocket/STOMP (or SSE) feed for ticks, order book deltas, trades and
  portfolio updates. Sequence numbers with gap detection and snapshot-plus-delta recovery.
  Per-client backpressure and conflation. A frontend subscription layer that updates the TanStack
  Query cache.
- **Challenges:** Consistency between snapshots and deltas, reconnection, and slow consumers.
- **Acceptance criteria:** Clients recover from disconnects without gaps. Slow clients do not
  delay others. UI updates within one tick.
- **Testing:** WebSocket integration tests, simulated packet loss and gaps, load tests with many
  subscribers.

## M8 — Crash recovery and durability

- **Existing:** State lives in database rows; in-memory state (cache, blacklist) is lost on restart.
- **Proposed:** Journal and snapshot of matching engine state (after M2/M5), deterministic replay
  on startup, recovery of in-flight fills, and a consistency reconciliation report. Failure
  injection tests kill the process mid-execution.
- **Acceptance criteria:** After a crash at any injected point, the system restarts to a state
  consistent with committed events, with no lost or duplicated fills.
- **Testing:** Fault injection harness, replay determinism tests.

## M9 — Backend performance engineering

- **Existing:** No benchmarks. Portfolio valuation calls the price service per holding. Indexes are
  whatever Hibernate generates.
- **Proposed:** A synthetic workload generator (many fictional users and orders). Throughput and
  latency measurement (JMH for engine code, HTTP load for APIs). Query and index optimisation
  (verified with `EXPLAIN ANALYZE` on PostgreSQL). Cache and thread pool tuning. Performance
  regression thresholds in the test suite.
- **Acceptance criteria:** Documented baseline and improved numbers. Regressions beyond a set
  threshold fail a dedicated test profile.
- **Testing:** Repeatable benchmark profiles with fixed seeds.

---

## Cross-cutting housekeeping (small, can accompany any milestone)

- Resolve the 18 React Compiler lint warnings (state resets in effects, impure render calls) and
  add frontend component/end-to-end tests.
- Replace remaining `RuntimeException` paths with typed errors as code is touched.
