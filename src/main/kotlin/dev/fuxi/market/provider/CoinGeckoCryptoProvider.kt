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

class CoinGeckoCryptoProvider(
    private val client: HttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val endpoint: String =
        "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd,brl&include_24hr_change=true",
) : MarketProvider {
    override val name: String = "CoinGecko-Crypto"

    override suspend fun fetchQuotes(): FetchResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                val raw = retryWithBackoff(maxAttempts = 2) { client.get(endpoint).bodyAsText() }
                val root = json.parseToJsonElement(raw).jsonObject
                val nowIso = Instant.now().toString()
                val quotes =
                    buildList {
                        addCoinQuote(root, "bitcoin", "usd", "BTC/USD", "usd_24h_change", nowIso)
                        addCoinQuote(root, "bitcoin", "brl", "BTC/BRL", "brl_24h_change", nowIso)
                        addCoinQuote(root, "ethereum", "usd", "ETH/USD", "usd_24h_change", nowIso)
                    }
                val latency = System.currentTimeMillis() - start
                if (quotes.isEmpty()) {
                    FetchResult.Failure("No crypto quotes parsed from CoinGecko.", latency)
                } else {
                    FetchResult.Success(quotes, latency)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                FetchResult.Failure(e.message ?: "Crypto fetch error", System.currentTimeMillis() - start)
            }
        }

    private fun MutableList<Quote>.addCoinQuote(
        root: kotlinx.serialization.json.JsonObject,
        coinId: String,
        currencyKey: String,
        symbol: String,
        changeKey: String,
        nowIso: String,
    ) {
        val coin = root[coinId]?.jsonObject ?: return
        val price = coin[currencyKey]?.jsonPrimitive?.content ?: return
        val change = coin[changeKey]?.jsonPrimitive?.content
        add(
            Quote(
                symbol = symbol,
                kind = AssetKind.CRYPTO,
                price = price,
                changePercent = change,
                provider = name,
                updatedAtIso = nowIso,
                status = FreshnessStatus.LIVE,
            ),
        )
    }
}
