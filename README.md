<div align="center">

# `kotlin-async-market-aggregator` — Real-Time Market Aggregator + SSE PWA

**Concurrent FX & Crypto market aggregator using Ktor (Client & Server), Structured Concurrency, `StateFlow`, SSE Streaming & Installable PWA**

[![CI](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)](./.github/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10%20(Ktor%203.0)-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://ktor.io/)
[![PWA](https://img.shields.io/badge/Frontend-React%20%2B%20SSE%20PWA-61DAFB?style=flat-square&logo=react&logoColor=black)](./web/)
[![English](https://img.shields.io/badge/Docs-English-blue?style=flat-square)](#english)
[![Português](https://img.shields.io/badge/Docs-Português-green?style=flat-square)](#português)

</div>

---

## <a id="english"></a>🇺🇸 English

### Objective
Project 3 of the **Kotlin Portfolio Track (Junior → Senior)** — demonstrating practical mastery of **Kotlin Coroutines**, **Structured Concurrency** (`coroutineScope`, `async`/`awaitAll`, `withTimeoutOrNull`), **cooperative cancellation** (preserving `CancellationException`), **`StateFlow` caching**, **Ktor Client/Server**, and **SSE streaming**.

### Architecture
```mermaid
flowchart LR
    PWA["React + Vite PWA (:3001)"] <-- "SSE /api/v1/stream" --> NGINX["Nginx (proxy_buffering off)"]
    NGINX --> KTOR["Ktor Netty Server (:8081)"]
    KTOR --> AGG["MarketAggregator (StateFlow)"]
    AGG -- "async / withTimeoutOrNull" --> FX["AwesomeAPI (FX)"]
    AGG -- "async / withTimeoutOrNull" --> CR["CoinGecko (Crypto)"]
```

### Quick Start & Testing
```bash
# 1. Start Ktor API + Installable SSE PWA
docker compose up --build
```
- **Live PWA Dashboard:** `http://localhost:3001`
- **Quotes Snapshot API:** `http://localhost:8081/api/v1/quotes`
- **SSE Stream:** `http://localhost:8081/api/v1/stream`
- **Health Check:** `http://localhost:8081/health`

```bash
# 2. Run ktlint, coroutine virtual-time tests, and build
./gradlew ktlintCheck test build

# 3. Frontend PWA typecheck & production build
cd web && npm install && npm run typecheck && npm run build
```

**Windows PowerShell:**
```powershell
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot'
$env:GRADLE_OPTS = '-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT'
.\gradlew.bat ktlintCheck test build --no-daemon '-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT'
```

---

## <a id="português"></a>🇵🇹/🇧🇷 Português

### Objetivo
Projeto 3 da **Trilha de Portfólio Kotlin (Júnior → Sênior)** — comprovando domínio prático de **Coroutines**, **Concorrência Estruturada** (`coroutineScope`, `async`/`awaitAll`, `withTimeoutOrNull`), **cancelamento cooperativo** (preservando `CancellationException`), cache resiliente em **`StateFlow`**, **Ktor Client/Server** e **streaming SSE** para um dashboard PWA instalável.

### Como Subir e Testar
```bash
# 1. Subir API Ktor + PWA SSE instalável
docker compose up --build
```
- **Dashboard PWA ao vivo:** `http://localhost:3001`
- **API consolidada:** `http://localhost:8081/api/v1/quotes`
- **Stream SSE:** `http://localhost:8081/api/v1/stream`
- **Health Check:** `http://localhost:8081/health`

```bash
# 2. Rodar ktlint, testes com kotlinx-coroutines-test e build
./gradlew ktlintCheck test build

# 3. Typecheck e build do frontend PWA
cd web && npm install && npm run typecheck && npm run build
```
> No Windows PowerShell, use `.\gradlew.bat` no lugar de `./gradlew`.
