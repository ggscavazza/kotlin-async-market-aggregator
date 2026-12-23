# Ktor, Structured Concurrency, and SSE Over WebSocket

**Status**: accepted

We decided to build `kotlin-async-market-aggregator` using Ktor (both server and client) with `coroutineScope` + `async`/`awaitAll` for parallel fan-out, `StateFlow<MarketSnapshot>` for in-memory resilient caching, and **Server-Sent Events (SSE)** for real-time updates to the PWA. Because market feeds are unidirectional (server → browser), SSE gives native browser reconnection (`EventSource`), simpler HTTP/Nginx deployment, and lower complexity than WebSocket.
