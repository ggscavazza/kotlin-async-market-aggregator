package dev.fuxi.market.aggregator

import dev.fuxi.market.domain.FreshnessStatus
import dev.fuxi.market.domain.MarketSnapshot
import dev.fuxi.market.domain.ProviderHealth
import dev.fuxi.market.domain.Quote
import dev.fuxi.market.provider.FetchResult
import dev.fuxi.market.provider.MarketProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

/**
 * Fans out to all [MarketProvider] instances concurrently inside a [coroutineScope],
 * preserving the last valid quote in [StateFlow] whenever a provider fails or times out.
 */
class MarketAggregator(
    private val providers: List<MarketProvider>,
    private val providerTimeoutMs: Long = 3_000,
) {
    private val _snapshot =
        MutableStateFlow(
            MarketSnapshot(
                generatedAtIso = Instant.now().toString(),
                overallStatus = FreshnessStatus.UNAVAILABLE,
                quotes = emptyList(),
                providers = providers.map { ProviderHealth(it.name, FreshnessStatus.UNAVAILABLE) },
            ),
        )

    val snapshot: StateFlow<MarketSnapshot> = _snapshot.asStateFlow()

    suspend fun refresh(): MarketSnapshot {
        val previousByProvider = _snapshot.value.quotes.groupBy { it.provider }

        val outcomes =
            coroutineScope {
                providers
                    .map { provider ->
                        async {
                            val fetch =
                                try {
                                    withTimeoutOrNull(providerTimeoutMs) { provider.fetchQuotes() }
                                        ?: FetchResult.Failure("Timed out after ${providerTimeoutMs}ms", providerTimeoutMs)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: Exception) {
                                    FetchResult.Failure(e.message ?: "Unexpected provider error", 0)
                                }
                            provider.name to fetch
                        }
                    }.awaitAll()
            }

        val mergedQuotes = mutableListOf<Quote>()
        val healthList = mutableListOf<ProviderHealth>()

        outcomes.forEach { (providerName, result) ->
            when (result) {
                is FetchResult.Success -> {
                    mergedQuotes.addAll(result.quotes)
                    healthList.add(ProviderHealth(providerName, FreshnessStatus.LIVE, result.latencyMs))
                }
                is FetchResult.Failure -> {
                    val cached = previousByProvider[providerName].orEmpty()
                    if (cached.isNotEmpty()) {
                        mergedQuotes.addAll(cached.map { it.copy(status = FreshnessStatus.STALE) })
                        healthList.add(ProviderHealth(providerName, FreshnessStatus.STALE, result.latencyMs, result.reason))
                    } else {
                        healthList.add(ProviderHealth(providerName, FreshnessStatus.UNAVAILABLE, result.latencyMs, result.reason))
                    }
                }
            }
        }

        val overall =
            when {
                healthList.isNotEmpty() && healthList.all { it.status == FreshnessStatus.LIVE } -> FreshnessStatus.LIVE
                mergedQuotes.isNotEmpty() -> FreshnessStatus.STALE
                else -> FreshnessStatus.UNAVAILABLE
            }

        val nextSnapshot =
            MarketSnapshot(
                generatedAtIso = Instant.now().toString(),
                overallStatus = overall,
                quotes = mergedQuotes,
                providers = healthList,
            )
        _snapshot.value = nextSnapshot
        return nextSnapshot
    }
}
