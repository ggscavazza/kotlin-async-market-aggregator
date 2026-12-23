# Kotlin Async Market Aggregator

Real-time FX and crypto market aggregator built with Ktor, Structured Concurrency, `StateFlow`, SSE streaming, and an installable PWA dashboard.

## Language

**Quote**:
A normalized point-in-time exchange price for a symbol (e.g., `USD/BRL`, `BTC/USD`) with source provider, timestamp, and freshness status.
_Avoid_: Tick, price entry

**Provider**:
An external HTTP market data source (FX or Crypto) queried asynchronously with timeout and retry policies.
_Avoid_: Upstream, feed, scraper

**Freshness Status**:
Indicator of a quote or provider's health: `LIVE` (freshly fetched), `STALE` (served from last valid cache after failure/timeout), or `UNAVAILABLE` (never fetched yet).
_Avoid_: Active, broken

**Market Snapshot**:
An immutable consolidated view of all latest quotes, per-provider health/latency, and overall freshness emitted through `StateFlow` and SSE.
_Avoid_: Payload, dump
