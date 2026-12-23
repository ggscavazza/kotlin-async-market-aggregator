package dev.fuxi.market

import dev.fuxi.market.aggregator.MarketAggregator
import dev.fuxi.market.domain.AssetKind
import dev.fuxi.market.domain.FreshnessStatus
import dev.fuxi.market.domain.Quote
import dev.fuxi.market.provider.FetchResult
import dev.fuxi.market.provider.MarketProvider
import dev.fuxi.market.provider.retryWithBackoff
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class MarketAggregatorTest {
    private fun quote(
        symbol: String,
        price: String,
        provider: String,
    ) = Quote(
        symbol = symbol,
        kind = AssetKind.FX,
        price = price,
        provider = provider,
        updatedAtIso = "2026-12-23T00:00:00Z",
        status = FreshnessStatus.LIVE,
    )

    @Test
    fun `fetches providers in parallel within virtual time`() =
        runTest {
            val p1 =
                object : MarketProvider {
                    override val name = "P1"

                    override suspend fun fetchQuotes(): FetchResult {
                        delay(500)
                        return FetchResult.Success(listOf(quote("USD/BRL", "5.50", "P1")), 500)
                    }
                }
            val p2 =
                object : MarketProvider {
                    override val name = "P2"

                    override suspend fun fetchQuotes(): FetchResult {
                        delay(500)
                        return FetchResult.Success(listOf(quote("EUR/BRL", "6.00", "P2")), 500)
                    }
                }

            val snapshot = MarketAggregator(listOf(p1, p2), providerTimeoutMs = 2_000).refresh()

            assertEquals(500L, currentTime)
            assertEquals(FreshnessStatus.LIVE, snapshot.overallStatus)
            assertEquals(2, snapshot.quotes.size)
        }

    @Test
    fun `preserves last valid cached quote as STALE when provider fails or times out`() =
        runTest {
            var shouldFail = false
            val flaky =
                object : MarketProvider {
                    override val name = "FlakyFX"

                    override suspend fun fetchQuotes(): FetchResult {
                        if (shouldFail) {
                            delay(5_000)
                            return FetchResult.Success(emptyList(), 5_000)
                        }
                        return FetchResult.Success(listOf(quote("USD/BRL", "5.45", "FlakyFX")), 50)
                    }
                }
            val aggregator = MarketAggregator(listOf(flaky), providerTimeoutMs = 1_000)

            val first = aggregator.refresh()
            assertEquals(FreshnessStatus.LIVE, first.overallStatus)
            assertEquals("5.45", first.quotes.single().price)

            shouldFail = true
            val second = aggregator.refresh()
            assertEquals(FreshnessStatus.STALE, second.overallStatus)
            assertEquals("5.45", second.quotes.single().price)
            assertEquals(FreshnessStatus.STALE, second.quotes.single().status)
            assertEquals(FreshnessStatus.STALE, second.providers.single().status)
        }

    @Test
    fun `retryWithBackoff retries transient errors and preserves CancellationException`() =
        runTest {
            var attempts = 0
            val value =
                retryWithBackoff(maxAttempts = 3, initialDelayMs = 100, factor = 2.0) {
                    attempts += 1
                    if (attempts < 3) throw IOException("transient")
                    "ok"
                }
            assertEquals("ok", value)
            assertEquals(3, attempts)
            assertEquals(300L, currentTime)

            assertThrows(CancellationException::class.java) {
                kotlinx.coroutines.runBlocking {
                    var calls = 0
                    retryWithBackoff(maxAttempts = 5) {
                        calls += 1
                        throw CancellationException("cancelled")
                    }
                    assertTrue(calls == 1)
                }
            }
        }
}
