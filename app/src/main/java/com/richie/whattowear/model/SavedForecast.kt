package com.richie.whattowear.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * The last forecast the app got, kept so the Today tab still has something to show when the weather
 * service is down. It keeps the service's reply exactly as it came, so it's read the same way as a
 * fresh one.
 */
@Serializable
data class SavedForecast(
    val latitude: Double,
    val longitude: Double,
    val placeName: String,
    val fetchedAtEpochSecond: Long,
    val reply: String,
) {
    val fetchedAt: Instant get() = Instant.ofEpochSecond(fetchedAtEpochSecond)

    /**
     * Only for the same place (within about 5 km), and only while it still covers the rest of today:
     * each forecast runs for today and tomorrow, so after a day and a half it has run out.
     */
    fun usableFor(place: Place?, now: Instant): Boolean {
        if (place == null) return false
        val samePlace = abs(place.latitude - latitude) < 0.05 && abs(place.longitude - longitude) < 0.05
        val age = Duration.between(fetchedAt, now)
        return samePlace && !age.isNegative && age <= MAX_AGE
    }

    /** The line shown above the weather, saying it's an older forecast, why, and from when. */
    fun note(now: Instant, zone: ZoneId, offline: Boolean = false): String {
        val then = fetchedAt.atZone(zone)
        val time = then.format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
        val sameDay = then.toLocalDate() == LocalDate.ofInstant(now, zone)
        val `when` = if (sameDay) time else then.format(DateTimeFormatter.ofPattern("EEE", Locale.UK)) + " " + time
        return if (offline) "Your phone is offline, so this is the forecast from $`when`. It updates when you're back online."
        else "The weather service isn't answering, so this is the forecast from $`when`. It updates when the service is back."
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        val MAX_AGE: Duration = Duration.ofHours(36)
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(text: String): SavedForecast? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
    }
}
