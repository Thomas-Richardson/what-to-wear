package com.richie.whattowear.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import java.net.UnknownHostException

/** The weather service answered, but with an error: it got the request and said no (or that it's broken). */
class WeatherServiceError(val code: Int, detail: String) : IOException("Weather service said $code: $detail")

/** The weather service didn't answer at all, even after trying again. [cause] says how it failed. */
class WeatherUnavailable(cause: IOException) : IOException("The weather service didn't answer: ${cause.message}", cause)

/**
 * What to do when the weather service misbehaves. On 14 November 2026 Open-Meteo's forecast server
 * stopped finishing secure connections, on and off for about an hour, and the app gave up after one
 * try with a message that didn't say much.
 */
object WeatherTrouble {
    /** Waits between tries: one second, then three. So three tries in all. */
    val RETRY_DELAYS_MS = listOf(1_000L, 3_000L)
    val TRIES = RETRY_DELAYS_MS.size + 1

    /**
     * Whether trying again could help. Yes for a stall, a dropped connection or the service having
     * problems (errors 500 and up). No when it turned the request down (errors 400 to 499): the same
     * request gets the same answer. No for anything that isn't a network problem.
     */
    fun worthRetrying(e: Exception): Boolean = when (e) {
        is WeatherServiceError -> e.code !in 400..499
        is IOException -> true
        else -> false
    }

    /** Words for Richie about a weather problem, or null if [e] isn't one (a note problem, say). */
    fun messageOrNull(e: Exception): String? = when (e) {
        is WeatherServiceError ->
            if (e.code >= 500) "The weather service is having problems (error ${e.code}). Try again in a few minutes."
            else "The weather service turned down the app's request (error ${e.code}). That's a fault in the app, so tell Claude."
        is WeatherUnavailable ->
            if (e.cause is UnknownHostException) "Can't find the weather service. Check your phone is online, on Wi-Fi or mobile data."
            else "The weather service didn't answer, even after $TRIES tries. It may be down for a while: try again in a few minutes."
        else -> null
    }
}

/**
 * Runs [block], and if it fails in a way [shouldRetry] says is worth it, waits and tries again,
 * once per entry in [delaysMs]. The last failure is passed on if every try fails.
 */
suspend fun <T> retrying(delaysMs: List<Long>, shouldRetry: (Exception) -> Boolean, block: suspend () -> T): T {
    var attempt = 0
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (attempt >= delaysMs.size || !shouldRetry(e)) throw e
            delay(delaysMs[attempt])
            attempt++
        }
    }
}
