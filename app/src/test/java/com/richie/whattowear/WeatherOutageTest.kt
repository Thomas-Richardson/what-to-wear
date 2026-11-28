package com.richie.whattowear

import com.richie.whattowear.data.WeatherClient
import com.richie.whattowear.model.Place
import com.richie.whattowear.model.SavedForecast
import com.richie.whattowear.model.WeatherServiceError
import com.richie.whattowear.model.WeatherTrouble
import com.richie.whattowear.model.WeatherUnavailable
import com.richie.whattowear.model.retrying
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * When the weather service stops answering (it did on 14 November 2026, on and off for an hour):
 * the app tries again by itself, falls back on the last forecast it saved, and says what really
 * went wrong. Nothing here goes online.
 */
class WeatherOutageTest {
    private val noWait = listOf(0L, 0L)

    // Trying again

    @Test
    fun triesAgainAfterAStallAndSucceeds() = runBlocking {
        var tries = 0
        val answer = retrying(noWait, WeatherTrouble::worthRetrying) {
            tries++
            if (tries < 3) throw SocketTimeoutException("Read timed out") else "forecast"
        }
        assertEquals("forecast", answer)
        assertEquals(3, tries)
    }

    @Test
    fun givesUpAfterThreeTriesWithTheLastError() = runBlocking {
        var tries = 0
        try {
            retrying(noWait, WeatherTrouble::worthRetrying) { tries++; throw SocketTimeoutException("try $tries") }
            fail("should have given up")
        } catch (e: SocketTimeoutException) {
            assertEquals("try 3", e.message)
        }
        assertEquals(WeatherTrouble.TRIES, tries)
    }

    @Test
    fun doesNotRetryWhenTheServiceTurnsTheRequestDown() = runBlocking {
        var tries = 0
        try {
            retrying(noWait, WeatherTrouble::worthRetrying) { tries++; throw WeatherServiceError(400, "bad request") }
            fail("should have thrown")
        } catch (e: WeatherServiceError) {
            assertEquals(400, e.code)
        }
        assertEquals(1, tries) // asking the same wrong question again gets the same answer
    }

    @Test
    fun retriesWhenTheServiceItselfIsStruggling() {
        assertTrue(WeatherTrouble.worthRetrying(WeatherServiceError(503, "")))
        assertTrue(WeatherTrouble.worthRetrying(SocketTimeoutException()))
        assertTrue(WeatherTrouble.worthRetrying(UnknownHostException()))
        assertFalse(WeatherTrouble.worthRetrying(WeatherServiceError(404, "")))
        assertFalse(WeatherTrouble.worthRetrying(IllegalArgumentException("not a forecast")))
    }

    // Saying what really went wrong

    @Test
    fun saysWhatActuallyHappened() {
        assertTrue(WeatherTrouble.messageOrNull(WeatherServiceError(503, ""))!!.contains("having problems"))
        assertTrue(WeatherTrouble.messageOrNull(WeatherServiceError(400, ""))!!.contains("turned down"))
        assertTrue(WeatherTrouble.messageOrNull(WeatherUnavailable(UnknownHostException()))!!.contains("online"))
        assertTrue(WeatherTrouble.messageOrNull(WeatherUnavailable(SocketTimeoutException()))!!.contains("didn't answer"))
    }

    @Test
    fun aNoteProblemIsNotBlamedOnTheWeather() {
        // Before 0.13 every IOException, including "the note didn't save", read "Couldn't reach the weather service".
        assertNull(WeatherTrouble.messageOrNull(IOException("The note didn't save properly, so it was put back as it was.")))
    }

    // The last forecast

    private val manchester = Place("Manchester", 53.48, -2.24)
    private val reply = javaClass.classLoader!!.getResource("forecast-manchester-clock-change.json")!!.readText()
    private val fetched = Instant.parse("2026-10-24T09:42:00Z") // 10:42 in Manchester (summer time)
    private val saved = SavedForecast(manchester.latitude, manchester.longitude, manchester.name, fetched.epochSecond, reply)

    @Test
    fun savedForecastSurvivesBeingWrittenDown() {
        val back = SavedForecast.fromJson(saved.toJson())
        assertEquals(saved, back)
        assertTrue(WeatherClient.parseForecast(back!!.reply).hours.isNotEmpty())
        assertNull(SavedForecast.fromJson("not json"))
    }

    @Test
    fun usedOnlyForTheSamePlaceWhileItStillCoversToday() {
        val soon = fetched.plus(Duration.ofHours(3))
        assertTrue(saved.usableFor(manchester, soon))
        assertTrue(saved.usableFor(Place("Manchester city centre", 53.481, -2.242), soon))
        assertFalse(saved.usableFor(Place("San Francisco", 37.77, -122.42), soon))
        assertFalse(saved.usableFor(null, soon))
        assertFalse(saved.usableFor(manchester, fetched.plus(Duration.ofHours(37)))) // the forecast has run out
    }

    @Test
    fun saysHowOldTheForecastIs() {
        val zone = ZoneId.of("Europe/London")
        val sameDay = saved.note(fetched.plus(Duration.ofHours(2)), zone)
        assertTrue(sameDay, sameDay.contains("from 10:42"))
        val nextDay = saved.note(fetched.plus(Duration.ofHours(20)), zone)
        assertTrue(nextDay, nextDay.contains("from Sat 10:42"))
        assertTrue(sameDay.contains("weather service isn't answering"))
        val offline = saved.note(fetched.plus(Duration.ofHours(2)), zone, offline = true)
        assertTrue(offline, offline.startsWith("Your phone is offline") && offline.contains("from 10:42"))
        assertNotNull(nextDay)
    }
}
