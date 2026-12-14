# Compliance Evidence

This document maps the project-preparation requirements to evidence in this repository. It
reflects the state of the commit *"refactor: transition exchange to fully offline market
simulation"* and the verification performed on 2026-12-14 (two passes: initial preparation, then
lint, provisioning, browser and personal-data follow-ups), updated for the commit *"docs: add MIT
license and refine exchange engine roadmap"* after evaluator feedback.

**Statuses:** `PASS` (evidence shown) · `FAIL` · `UNVERIFIED` (not tested or not testable here) ·
`NOT APPLICABLE`.

> **Technical compliance is not eligibility.** This file only records what the current code does.
> The project was submitted for evaluation through Meridian. The evaluator's feedback (as relayed
> by the owner) stated that the project is eligible and the repository is functional, and asked for
> a permissive license and a more clearly defined core technical challenge. Both are addressed in
> the license commit. **Final approval has not been confirmed.**

---

## 1. Scope distinctions

| Dimension | Summary |
|:--|:--|
| Current repository contents | No AI/ML code, dependencies or artifacts; no external market data integrations; no real credentials; fictional instruments only. |
| Historical Git commits | **Contain removed functionality** (see §3). History was intentionally *not* rewritten. |
| Runtime compatibility (offline) | Verified: backend (PostgreSQL and H2) and frontend ran with outbound network blocked (see §5). |
| Offline build/test compatibility | Verified from a **cold start**: `provision-dependencies.sh` run once against empty Maven/npm caches (online), then `npm ci --offline`, lint, `next build` and `mvn -o package` (59/59) with the network blocked. Without that one provisioning step, nothing can be installed offline. |
| Target desktop compatibility | **UNVERIFIED.** Tested on macOS (arm64), JDK 25, Maven 3.9.12, Node 22.15, PostgreSQL 16.13. The target workspace's toolchain is unknown. |
| Technical compliance | See §4. |
| Licensing | MIT (`LICENSE`) for original code and documentation; third-party material listed with its own licence in `THIRD_PARTY_NOTICES.md` (see §4). |
| Official project eligibility | Evaluator feedback: eligible, conditional on a permissive license. Final approval not yet confirmed (see §7). |

## 2. Original violations found (pre-change audit)

| # | What existed | Conflicts with | Files / components |
|:--|:--|:--|:--|
| V1 | Ollama-based investing chatbot (`POST /api/chat`, model `llama3.2`) | No AI inference | `ChatController`, `ChatService(Impl)`, `ChatRequest/ChatMessageRequest/ChatResponse`, frontend `/chat` page, `ChatInput`, `ChatMessageBubble`, `useChat`, chat types/API client, "AI Chat" nav link |
| V2 | RAG prototype: embedding service (Ollama `all-minilm`), in-memory vector store with cosine search, document ingestion endpoints | No RAG, embeddings or vector stores | `RagController`, `RagService`, `InMemoryRagService`, `EmbeddingService`, `OllamaEmbeddingService`, `RagDocumentRequest/RagSearchRequest/RagSearchResult`, `app.ollama.*`, `app.rag.*` |
| V3 | AI setup documentation and env vars | Same as V1/V2 | `CHAT_SETUP.md`, `OLLAMA_*`, `RAG_*` in `.env.example` |
| V4 | Live market data from Polygon.io (stocks), Coinbase Exchange (crypto), Finnhub (unused client) over WebFlux `WebClient` | No external financial APIs, offline operation, synthetic data | `PolygonService(Impl)`, `CoinbaseService(Impl)`, `FinnhubService(Impl)`, `WebClientConfig`, `app.polygon/coinbase/finnhub.*`, `POLYGON_API_KEY`, `FINNHUB_API_KEY` |
| V5 | Real-world instruments seeded (AAPL, MSFT, … BTC, ETH, …) | Fictional instruments only | `DataInitializer` |
| V6 | README instructed `docker-compose up` for PostgreSQL and Redis | No Docker | `README.md`, `docker-compose.yml` |
| V7 | Redis mandatory (cache manager, JWT blacklist, rate limiter, health) | No external services required; Redis not installed on the test machine | `RedisConfig`, `TokenBlacklistService`, `RateLimitingFilter`, `HealthController` |
| V8 | `next/font/google` (Inter) downloaded at build time | Offline build, no remote fonts | `exchange-frontend/src/app/layout.tsx` |
| V9 | Screenshots showing real tickers, real market prices, portfolios named after real financial institutions and companies, and a real first name | Synthetic data only; no real financial data | `screenshots/*.png` (7 files) |
| V10 | UI copy claiming live data from Polygon/Coinbase and "global markets"; no simulation labelling | Must clearly indicate simulation | landing, login, register, trade pages |
| V11 | No automated tests | Verification requirements | `exchange-backend/src/test` did not exist |
| V12 | `package-lock.json` out of sync with `package.json` (`eslint-config-next` ^16 declared, 14.2.0 locked), so `npm ci` refused to install; `next lint` removed in Next.js 16 | Offline dependency provisioning; working tooling | `exchange-frontend/package.json`, `package-lock.json` |
| V13 | Owner's personal e-mail in the footer contact link | No real personal data | `Footer.tsx` |
| V14 | Trade page showed "—" instead of prices: asset list endpoints omitted prices as a Polygon rate-limit workaround | Functional baseline (found by browser testing) | `AssetServiceImpl` |

## 3. Historical commits (not rewritten)

| Item | Commits | Notes |
|:--|:--|:--|
| OpenAI-based chat service, DTOs, controller, frontend chat UI | `a0e6988`, `f60b382`, `5ea2c1d`, `fdaece3`, `1d51670`, `f58dbd8`, `90fc596`, `b80a9e6` | OpenAI integration was later replaced by Ollama |
| Ollama chat + RAG (embeddings, in-memory vector store, endpoints) | `5dd78fe`, `c16c614`, `c6eb704`, `6fb857b`, `5cd4382`, `c990b57`, `d83fb0f`, `4fe8bde` | |
| Polygon / Coinbase / Finnhub integrations, real tickers | many, e.g. `364385b`, `cf542f1` | |
| Screenshots with real market data | `screenshots/` history, incl. `74b545c` | |
| No Spring AI dependency was ever used | – | Searched all history |

**Secrets scan of all 57 commits** (values not printed): every key-like assignment in history
(`POLYGON_API_KEY`, `FINNHUB_API_KEY`, `OPENAI_API_KEY`, `app.finnhub.api-key`, `app.jwt.secret`,
etc.) has a placeholder value (`your_…_here`, `demo`, `sk-...`, `${…}`) or a development-only
default (local DB password `exchange_password`, a placeholder JWT secret). Searches for real
credential formats (`sk-…`, `AKIA…`, `ghp_…`, Slack tokens, private keys, Google API keys) found
**0 matches**. No `.env` file was ever committed. **Result: no real secrets detected.** This is a
pattern-based scan, not a guarantee. If any real key was ever used locally with this project,
rotating it is still prudent.

Other personal data in history: the screenshots show the owner's first name as the logged-in
username. The owner's personal e-mail appears in the footer contact link (current and historical).

## 4. Requirement-by-requirement assessment

| Requirement | Original | Modification | Relevant files | Verification | Status | Remaining concerns |
|:--|:--|:--|:--|:--|:--|:--|
| No AI inference / chatbot | V1 | Implementation, DTOs, routes, UI, nav, types, docs and env vars deleted (not feature-flagged) | see V1 | Final-audit grep of all tracked files: no `ollama/openai/llama/embedding/vector/chatbot`; `POST /api/chat` → 404 (test `removedAiEndpointsNoLongerExist` and live run); frontend `/chat` → 404 | PASS | History contains it (§3) |
| No RAG / embeddings / vector store | V2 | Deleted | see V2 | Same grep; `/api/rag/*` → 404 in tests | PASS | History |
| No AI model dependencies / artifacts | Ollama models were pulled externally, never committed | `spring-boot-starter-webflux` (only used for HTTP clients) removed | `pom.xml` | `pom.xml` review; npm lockfile scan finds no AI SDK packages; no model files tracked | PASS | – |
| No external financial APIs | V4 | Replaced by `MarketDataProvider` → `SyntheticMarketDataProvider`; `PriceService` interface unchanged | `market/*`, `PriceServiceImpl` | No HTTP client in backend; offline runtime test (§5) | PASS | – |
| Fictional instruments | V5 | `SyntheticInstrumentCatalog` (10 stocks + 10 crypto, invented names); old real tickers auto-deactivated in existing DBs | `SyntheticInstrumentCatalog`, `DataInitializer` | Test `catalogContainsOnlyFictionalInstruments`; `AAPL` → 404 | PASS | Symbols are invented, but a 4-letter code may coincide with an obscure real ticker; names are fictional |
| Synthetic current + historical prices, volume, candles | V4 | Seeded multi-octave value-noise model, tick-quantised; quotes and OHLCV candles 1 min – 1 month | `SyntheticPriceModel`, `SyntheticMarketDataProvider`, `CandleResolution` | 38 unit tests (OHLC invariants, history stability, caps, future cut-off, realistic volatility) | PASS | Baseline model only (see ROADMAP M1) |
| Seedable, reproducible data | – | `app.market.seed`, injectable `Clock`, `StrictMath` | same | Tests `sameSeedAndTimeProduceIdenticalPrices`, `quotesAreReproducibleForTheSameSeed`, `sameClockAndSeedGiveTheSameQuote` | PASS | – |
| Periodic price updates | External polling | Prices change every 5 s tick; frontend polling unchanged | `MarketSimulationProperties` | `priceIsConstantWithinATickAndChangesAcrossTicks` | PASS | – |
| Market / limit / stop-loss execution in simulation | Worked against external prices | Unchanged logic, now driven by synthetic prices | order services | Integration tests (buy/sell, limit fill/no-fill/cancel/refund, stop trigger/no-trigger) + live smoke run | PASS | – |
| Virtual currency only; no real trades/accounts | Already paper trading | Labelling and copy added | `SimulationBanner.tsx`, `Header.tsx`, pages | Banner/badge in served HTML; no outbound clients exist | PASS | – |
| Clear simulation labelling in UI | V10 | Global banner, header "Simulated" badge, "SIMULATED FEED" indicator, corrected copy | frontend layout/pages | Headless Chrome screenshots of every page | PASS | – |
| Working frontend (browser) | V14 | Asset list endpoints return quotes again | `AssetServiceImpl`, `TradingFlowIntegrationTest` | Headless Chrome run, 16/16 checks (see §5) | PASS | – |
| Frontend lint | V12 | ESLint 9 flat config, `eslint-config-next` 16.0.10, lockfile regenerated, trivial findings fixed | `eslint.config.mjs`, `package*.json`, 10 source files | `npm run lint`: 0 errors, 18 warnings | PASS | 18 React Compiler warnings remain (documented) |
| No Docker required | V6 | Docker-free scripts; README rewritten; compose kept as optional and labelled | `scripts/*`, `README.md`, `docker-compose.yml` | All verification in §5 done without Docker | PASS | Optional compose file itself not re-tested |
| PostgreSQL retained, Docker-free | Compose-only | `setup-postgres.sh`; env-overridable datasource | `scripts/setup-postgres.sh`, `application.yml` | Native PG 16 cluster: setup script (idempotent), startup, persistence after restart | PASS | Target must have native PostgreSQL **or** use H2 |
| Embedded DB fallback | – | `h2` profile (file-based, PostgreSQL mode); PostgreSQL remains default | `application-h2.yml`, `pom.xml` | Started offline, traded, restarted, data persisted | PASS | Not PostgreSQL; see README trade-offs |
| Redis optional, caching preserved | V7 | `ExpiringKeyValueStore` (memory/redis), TTL `CacheManager`, Redis config conditional on `redis` profile | `infrastructure/*`, `CacheConfig`, `RedisConfig`, security classes | Unit tests (TTL, fixed window, atomicity); app runs with no Redis; `redis` profile wiring starts and reports cache DOWN without a server | PASS (memory) / UNVERIFIED (redis with a real server) | Redis server not available here |
| No mandatory internet at runtime | V4, V8 | As above | – | §5 sandbox runs | PASS | – |
| No remote frontend assets | V8 | System font stack | `layout.tsx`, `tailwind.config.ts` | Offline `next build`; scan of built assets: only doc links/SVG namespaces/footer link | PASS | Footer links to GitHub (user-initiated only) |
| Telemetry | Next.js anonymous telemetry on by default | Scripts export `NEXT_TELEMETRY_DISABLED=1`; documented | `scripts/*.sh`, README | Script review | PASS | Running `npm` directly without the variable re-enables it (fails silently offline) |
| Offline build | V12 | `provision-dependencies.sh` + documented offline commands; lockfile fixed so `npm ci` works | README | Cold-start provisioning, then offline `npm ci --offline`, `next build`, `mvn -o package` | PASS | One online provisioning step (~155 MB Maven + ~145 MB npm cache) is unavoidable |
| Offline tests | – | 59 backend tests on embedded H2 | `src/test/**` | `mvn -o package` in sandbox: 59/59 passed | PASS | No frontend tests exist |
| No GPU / sound | None used | – | – | Code review | PASS | – |
| No real personal/financial data | V9, V13 | Screenshots removed; personal e-mail removed from footer (GitHub link kept as attribution); fictional demo accounts on `example.com`; synthetic seed data | `DevAccountSeeder`, `Footer.tsx` | Final audit grep: no personal e-mail in tree | PASS | The e-mail and screenshots remain in Git history |
| No real credentials | Placeholders only | Secrets externalised to env vars with dev-only defaults; `.env` git-ignored | `application.yml`, `.env.example`, `.gitignore` | Current-tree and full-history pattern scans: 0 real secrets | PASS | Dev-only JWT secret default must be overridden in any shared deployment |
| Local authentication preserved | JWT + BCrypt | Unchanged; blacklist/rate limit moved behind store abstraction | `security/*` | Tests: register/login/logout/blacklist, wrong password, unauthenticated access | PASS | In-memory blacklist resets on restart (documented) |
| Architecture preserved | – | Same layering; new `market/` and `infrastructure/` packages behind interfaces | – | Diff review | PASS | – |
| Regression tests added | V11 | 59 tests | `src/test/**` | Run results §5 | PASS | – |
| English documentation | – | README, ROADMAP, COMPLIANCE | – | Review | PASS | – |
| No security research / offensive tooling | None present | – | – | Code review | PASS | – |
| No employer/client-owned or unlicensed code/assets | ChatGPT-generated logo PNGs; unattributed third-party icons | See the three rows below | `exchange-frontend/**` | Inventory of every tracked frontend file | PASS (technical) | Code ownership still requires the owner's confirmation (§7) |
| Permissive license (evaluator requirement) | No license file (no rights granted to others by default) | Standard, unmodified MIT text added; © 2025-2026 Hamed Dawoudzai (years of first and latest commit) | `LICENSE`, `README.md` | Text compared word-for-word with three MIT LICENSE files in installed packages; all 59 commits authored by the owner (three identities of the same person), so no other contributors' consent is needed | PASS | LICENSE covers only original work; third-party material is listed separately |
| Third-party licenses | – | Included: 17 Heroicons v1.0.6 icon paths (MIT), attributed with full licence text. Build-time dependencies are not included: npm lockfile 492 packages (392 MIT, 35 Apache-2.0, 32 ISC, 11 BSD; 10 optional `sharp` libvips binaries LGPL-3.0; `axe-core` MPL-2.0, dev only); backend jar bundles 81 jars (Apache-2.0 majority; Hibernate ORM LGPL-2.1; Logback EPL-1.0/LGPL; H2 MPL-2.0/EPL-1.0; Jakarta APIs EPL-2.0/EDL) | `THIRD_PARTY_NOTICES.md`, `package-lock.json`, `pom.xml` | Lockfile licence fields; POM licence metadata of jars in `BOOT-INF/lib` | PASS | Redistributing built artifacts must follow those licences |
| Meridian finding `tp_rights_notice` at `exchange-frontend` ("third-party material with no permission shown") | (1) `public/HD_investing_logo.png` and identical `photos/HD_investing_logo.png`: C2PA metadata `softwareAgent: GPT-4o`, `digitalSourceType: trainedAlgorithmicMedia`, `claim_generator: ChatGPT`. (2) 17 inline SVG paths in 11 files copied verbatim from Heroicons v1.0.6 (verified against the official npm package) with no attribution. (3) A spinner SVG matching a Tailwind CSS docs snippet, in `Button.tsx`, `PortfolioCard.tsx` and `portfolio/[id]/page.tsx`. (4) Two copyright lines (landing-page footer in `app/page.tsx`, site footer in `Footer.tsx`) that attributed the work to the fictional in-app brand "HD Investing Corp" (not a real company and not the licensor), one of them with a reservation of all rights. They are not reproduced here. The scan named only the directory; any of these could have triggered it | (1) Both PNGs deleted; replaced by original SVG component `components/brand/BrandMark.tsx` in all 10 places. (2) Kept under MIT with a source comment in each file plus `THIRD_PARTY_NOTICES.md` containing the full Heroicons licence. (3) Replaced in all three files by a CSS border spinner. (4) Replaced by "© 2025-2026 Hamed Dawoudzai · MIT License" | `exchange-frontend/src/**`, `THIRD_PARTY_NOTICES.md` | Inventory: no image, font or icon files remain tracked in the frontend; path-by-path comparison with Heroicons; lint, type-check, build and headless-browser run (§5) | PASS (locally) | **Not confirmed until Meridian re-scans the uploaded repository.** The removed PNG remains in earlier Git commits |

## 5. Verification log (actual commands and results, 2026-12-14)

Sandbox used for "offline" runs (macOS): `sandbox-exec` with `deny network-outbound` to every
address except `localhost`. Control check: `curl https://example.com` failed inside the sandbox and
returned HTTP 200 outside it. DNS resolution via the system resolver socket was not blocked; outbound
connections were.

| Check | Command | Result |
|:--|:--|:--|
| Baseline before changes | `mvn -q compile`; `next build` (online) | Both succeeded |
| Backend tests | `mvn -B test` | **59 run, 0 failures** (first run: 2 failures in new tests, both explained in the commit message and fixed: a pre-existing bug made the internal `CASH` asset tradeable; one test expectation was wrong) |
| Offline backend build + tests | `sandbox-exec … mvn -o -B clean package` | **BUILD SUCCESS, 59/59 passed** |
| Offline runtime, PostgreSQL | jar in sandbox, `DB_URL=…:55432` (temporary native PG 16 cluster) | Started in ~2 s; health `database: PostgreSQL UP`, `cache: memory UP`, `market: synthetic` |
| API smoke (offline) | login demo account, assets, quotes, daily/hourly candles, market buy (stock + fractional crypto), oversell rejection, limit BUY (reserved cash), stop-loss, portfolio P&L, history, `/api/chat` | All as expected; `AAPL` → 404; `/api/chat` → 404 |
| Restart persistence (PostgreSQL) | stop + restart jar | Cash `96645.289` (= 100000 − 1891.1 − 1458.611 − 5 reserved), holdings, 3 orders, pending limit/stop all retained; demo accounts not re-seeded |
| H2 profile (offline) | `SPRING_PROFILES_ACTIVE=h2` | Started, traded, restarted, holding persisted |
| Redis profile wiring | `SPRING_PROFILES_ACTIVE=h2,redis`, no Redis server | Starts; health `cache: redis DOWN`; login fails without a server (expected) |
| Frontend type-check | `npx tsc --noEmit` | Passed |
| Frontend offline build | `sandbox-exec … npm run build` | Compiled successfully; 10 routes (no `/chat`) |
| Frontend offline runtime | `npm run start` + backend, both sandboxed | `/`, `/login`, `/register`, `/dashboard`, `/trade`, `/trade/ORBT`, `/portfolio`, `/history` → 200; `/chat` → 404; banner present; `/api` proxy to backend works; CORS preflight 200 |
| Frontend lint | `npm run lint` (ESLint 9) | **0 errors**, 18 warnings (React Compiler readiness rules) |
| Cold provisioning | copy of repo, empty `-Dmaven.repo.local` and `npm_config_cache`, `./scripts/provision-dependencies.sh` | Exit 0; 59/59 tests; `npm ci` added 441 packages; build succeeded |
| Offline install from provisioned caches | sandboxed `npm ci --offline`, `npm run build`, `npm run lint`, `mvn -o clean package` | All succeeded; 59/59 |
| Browser UI (headless Google Chrome via `puppeteer-core`, harness kept outside the repo; frontend and backend sandboxed offline, H2 profile) | register → logout → login as `demo_trader` → deposit via modal → trade list → asset chart → market BUY → limit BUY → stop-loss → market SELL → portfolio detail → history → `/chat` | **16/16 checks passed**; every action verified against the API; no browser request left localhost. First run found the trade list showing "—" for prices (V14), fixed and re-run. Remaining console messages: expected `/chat` 404, missing favicon 404, four 403s from requests still carrying the just-logged-out token (pre-existing, harmless) |
| Third-party asset fix (2026-12-14) | `npm run lint`; `npx tsc --noEmit`; sandboxed offline `npm run build`; headless Chrome harness (extended with brand-mark, broken-image and image/font-request checks), frontend and backend sandboxed offline | Lint **0 errors**, 18 warnings (unchanged); type-check passed; build passed; browser **21/21 checks passed**: original brand mark rendered on landing (5), login (3) and register (3) with 0 `<img>` elements and 0 broken images; no image or font file requested; footer shows "© 2025-2026 Hamed Dawoudzai · MIT License"; all trading, portfolio, chart and history checks unchanged |
| Docker Compose | – | **NOT EXECUTED** (optional; would pull images from the network) |

## 6. Remaining technical blockers / concerns

1. **Dependency provisioning.** Offline builds need pre-populated Maven and npm caches; first-time
   installation needs registry access. Who provisions the target workspace must be confirmed.
2. **Target toolchain unknown.** JDK 17+, Maven 3.8+, Node 20.9+ (Next.js 16 minimum) are required. PostgreSQL is
   optional thanks to the `h2` profile, and Redis is optional.
3. **No automated frontend tests in the repo.** The browser run above was a one-off harness.
4. **18 lint warnings** (React Compiler readiness) remain.

None of these block running the application.

## 7. Items requiring the owner's or reviewers' confirmation

| Item | Who | Status |
|:--|:--|:--|
| The project is the owner's own personal project | Owner | To confirm |
| Rights to share all code and assets. Code: all commits authored by the owner. Former ChatGPT logo removed from the current tree | Owner | Code: to confirm |
| MIT license for the code (added at the evaluator's request) | Owner | Added; owner confirms ownership |
| No employer- or client-owned code | Owner | To confirm |
| Relevant financial-simulation domain knowledge | Owner | To confirm |
| Genuine interest in continuing the project | Owner | To confirm |
| Availability of required desktop tools (JDK, Maven, Node, optional PostgreSQL) and provisioning of dependency caches | Owner / workspace provider | To confirm |
| Personal e-mail removed from footer (still in history) | Owner | Done in current tree |
| Domain knowledge: the guidelines say simulations are not permitted unless the contributor has the relevant domain knowledge to guide and evaluate the work (here: trading, order execution, market microstructure) | Owner | To confirm |
| Acceptance of the preserved history that contains AI and external-API functionality | **Reviewers** | Not yet requested |
| Whether a previously AI-enabled project is eligible at all. The guidelines say: *"If an existing project contains any of the above, you must discontinue work on that project and begin a different, approved project in a new workspace."* The current tree no longer contains AI functionality, but the repository history does | **Reviewers** | Not yet requested — **must be answered before any session** |
| Official project approval | **Reviewers** | Submitted via Meridian; evaluator feedback received; **final approval not confirmed** |
