package com.richie.whattowear.data

import android.content.Context
import com.richie.whattowear.model.Place
import com.richie.whattowear.model.SavedForecast
import java.io.File
import java.time.Instant

/** Keeps the last forecast in the app's private storage, for when the weather service is down. */
class ForecastStore(context: Context) {
    private val file = File(context.filesDir, "last_forecast.json")

    fun save(place: Place, reply: String, at: Instant = Instant.now()) {
        val saved = SavedForecast(place.latitude, place.longitude, place.name, at.epochSecond, reply)
        // Write to a spare file first, so a half-written file never replaces a good one.
        val spare = File(file.parentFile, file.name + ".new")
        spare.writeText(saved.toJson())
        spare.renameTo(file)
    }

    fun load(): SavedForecast? = if (file.exists()) SavedForecast.fromJson(file.readText()) else null
}
