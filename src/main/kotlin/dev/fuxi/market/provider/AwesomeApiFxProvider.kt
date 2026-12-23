package dev.fuxi.market.provider

import dev.fuxi.market.domain.AssetKind
import dev.fuxi.market.domain.FreshnessStatus
import dev.fuxi.market.domain.Quote
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

class AwesomeApiFxProvider(
    private val client: HttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val endpoint: String = "https://economia.awesomeapi.com.br/last/USD-BRL,EUR-BRL,EUR-USD",
) : MarketProvider {
    override val name: String = "AwesomeAPI-FX"

    override suspend fun fetchQuotes(): FetchResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                val raw = retryWithBackoff(maxAttempts = 2) { client.get(endpoint).bodyAsText() }
                val root = json.parseToJsonElement(raw).jsonObject
                val nowIso = Instant.now().toString()
                val quotes =
                    listOf("USDBRL" to "USD/BRL", "EURBRL" to "EUR/BRL", "EURUSD" to "EUR/USD")
                        .mapNotNull { (key, label) ->
                            val node = root[key]?.jsonObject ?: return@mapNotNull null
                            val bid = node["bid"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            val pct = node["pctChange"]?.jsonPrimitive?.content
                            Quote(
                                symbol = label,
                                kind = AssetKind.FX,
                                price = bid,
                                changePercent = pct,
                                provider = name,
                                updatedAtIso = nowIso,
                                status = FreshnessStatus.LIVE,
                            )
                        }
                val latency = System.currentTimeMillis() - start
                if (quotes.isEmpty()) {
                    FetchResult.Failure("No FX quotes parsed from AwesomeAPI.", latency)
                } else {
                    FetchResult.Success(quotes, latency)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                FetchResult.Failure(e.message ?: "FX fetch error", System.currentTimeMillis() - start)
            }
        }
}
