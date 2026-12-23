package dev.fuxi.market

import dev.fuxi.market.aggregator.MarketAggregator
import dev.fuxi.market.provider.AwesomeApiFxProvider
import dev.fuxi.market.provider.CoinGeckoCryptoProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.server.sse.sse
import io.ktor.sse.ServerSentEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val apiJson =
    Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8081
    val refreshSeconds = System.getenv("REFRESH_INTERVAL_SECONDS")?.toLongOrNull() ?: 30L
    val httpClient = HttpClient(CIO)
    val aggregator =
        MarketAggregator(
            providers =
                listOf(
                    AwesomeApiFxProvider(httpClient),
                    CoinGeckoCryptoProvider(httpClient),
                ),
            providerTimeoutMs = 4_000,
        )

    embeddedServer(Netty, port = port) {
        marketModule(aggregator, startPolling = true, refreshSeconds = refreshSeconds)
    }.start(wait = true)
}

fun Application.marketModule(
    aggregator: MarketAggregator,
    startPolling: Boolean = false,
    refreshSeconds: Long = 30L,
) {
    install(ContentNegotiation) {
        json(apiJson)
    }
    install(CORS) {
        anyHost()
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowHeader(HttpHeaders.ContentType)
    }
    install(SSE)

    if (startPolling) {
        launch {
            while (isActive) {
                aggregator.refresh()
                delay(refreshSeconds * 1_000L)
            }
        }
    }

    routing {
        get("/health") {
            call.respond(mapOf("status" to "UP", "overallMarketStatus" to aggregator.snapshot.value.overallStatus.name))
        }

        get("/api/v1/quotes") {
            call.respond(aggregator.snapshot.value)
        }

        post("/api/v1/quotes/refresh") {
            val updated = aggregator.refresh()
            call.respond(updated)
        }

        sse("/api/v1/stream") {
            aggregator.snapshot.collect { snap ->
                send(ServerSentEvent(data = apiJson.encodeToString(snap), event = "market-snapshot"))
            }
        }
    }
}
