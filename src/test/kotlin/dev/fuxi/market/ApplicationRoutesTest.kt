package dev.fuxi.market

import dev.fuxi.market.aggregator.MarketAggregator
import dev.fuxi.market.domain.AssetKind
import dev.fuxi.market.domain.FreshnessStatus
import dev.fuxi.market.domain.Quote
import dev.fuxi.market.provider.FetchResult
import dev.fuxi.market.provider.MarketProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ApplicationRoutesTest {
    @Test
    fun `health and quotes endpoints return consolidated market snapshot`() =
        testApplication {
            val fakeProvider =
                object : MarketProvider {
                    override val name = "FakeFX"

                    override suspend fun fetchQuotes(): FetchResult =
                        FetchResult.Success(
                            listOf(
                                Quote(
                                    symbol = "USD/BRL",
                                    kind = AssetKind.FX,
                                    price = "5.55",
                                    provider = "FakeFX",
                                    updatedAtIso = "2026-12-23T00:00:00Z",
                                    status = FreshnessStatus.LIVE,
                                ),
                            ),
                            latencyMs = 10,
                        )
                }
            val aggregator = MarketAggregator(listOf(fakeProvider))

            application {
                marketModule(aggregator, startPolling = false)
            }

            val health = client.get("/health")
            assertEquals(HttpStatusCode.OK, health.status)
            assertTrue(health.bodyAsText().contains("UP"))

            val refreshed = client.post("/api/v1/quotes/refresh")
            assertEquals(HttpStatusCode.OK, refreshed.status)
            assertTrue(refreshed.bodyAsText().contains("USD/BRL"))
            assertTrue(refreshed.bodyAsText().contains("5.55"))

            val quotes = client.get("/api/v1/quotes")
            assertEquals(HttpStatusCode.OK, quotes.status)
            assertTrue(quotes.bodyAsText().contains("LIVE"))
        }
}
