package dev.fuxi.market.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Retries a suspending operation with exponential backoff while strictly
 * rethrowing [CancellationException] to preserve cooperative cancellation.
 */
suspend fun <T> retryWithBackoff(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 150,
    factor: Double = 2.0,
    block: suspend () -> T,
): T {
    var currentDelay = initialDelayMs
    var attempt = 1
    while (true) {
        try {
            return block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (attempt >= maxAttempts) {
                throw e
            }
            delay(currentDelay)
            currentDelay = (currentDelay * factor).toLong()
            attempt += 1
        }
    }
}
