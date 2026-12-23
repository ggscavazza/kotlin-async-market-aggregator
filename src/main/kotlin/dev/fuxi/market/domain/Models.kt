package dev.fuxi.market.domain

import kotlinx.serialization.Serializable

@Serializable
enum class AssetKind {
    FX,
    CRYPTO,
}

@Serializable
enum class FreshnessStatus {
    LIVE,
    STALE,
    UNAVAILABLE,
}

@Serializable
data class Quote(
    val symbol: String,
    val kind: AssetKind,
    val price: String,
    val changePercent: String? = null,
    val provider: String,
    val updatedAtIso: String,
    val status: FreshnessStatus,
)

@Serializable
data class ProviderHealth(
    val name: String,
    val status: FreshnessStatus,
    val latencyMs: Long? = null,
    val lastError: String? = null,
)

@Serializable
data class MarketSnapshot(
    val generatedAtIso: String,
    val overallStatus: FreshnessStatus,
    val quotes: List<Quote>,
    val providers: List<ProviderHealth>,
)
