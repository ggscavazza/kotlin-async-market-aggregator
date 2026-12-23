package dev.fuxi.market.provider

import dev.fuxi.market.domain.Quote

sealed interface FetchResult {
    data class Success(
        val quotes: List<Quote>,
        val latencyMs: Long,
    ) : FetchResult

    data class Failure(
        val reason: String,
        val latencyMs: Long,
    ) : FetchResult
}

interface MarketProvider {
    val name: String

    suspend fun fetchQuotes(): FetchResult
}
