package org.forescoop.ventus.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ClockFormatTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val english = Locale.US
    private val german = Locale.GERMANY
    private val spanish = Locale("es", "ES")
    private val french = Locale.FRANCE
    private val brazilian = Locale("pt", "BR")

    private fun date(hour: Int, minute: Int, zone: TimeZone = utc): Date =
        Calendar.getInstance(zone).apply {
            clear()
            set(2026, Calendar.DECEMBER, 13, hour, minute)
        }.time

    private fun plain(text: String) = text.replace(' ', ' ').replace(' ', ' ')

    private fun time(hour: Int, minute: Int, locale: Locale, use24Hour: Boolean) =
        plain(ClockFormat.format(date(hour, minute), utc, use24Hour, minutes = true, locale = locale))

    private fun compact(hour: Int, locale: Locale, use24Hour: Boolean) =
        plain(ClockFormat.format(date(hour, 0), utc, use24Hour, minutes = false, locale = locale))

    @Test
    fun englishTimes() {
        assertEquals("14:05", time(14, 5, english, true))
        assertEquals("09:00", time(9, 0, english, true))
        assertEquals("2:05 PM", time(14, 5, english, false))
        assertEquals("9:00 AM", time(9, 0, english, false))
    }

    @Test
    fun germanTimes() {
        assertEquals("14:05", time(14, 5, german, true))
        assertEquals("09:00", time(9, 0, german, true))
        assertEquals("2:05 PM", time(14, 5, german, false))
        assertEquals("9:00 AM", time(9, 0, german, false))
    }

    @Test
    fun spanishTimes() {
        assertEquals("14:05", time(14, 5, spanish, true))
        assertEquals("9:00", time(9, 0, spanish, true))
        assertEquals("2:05 p. m.", time(14, 5, spanish, false))
        assertEquals("9:00 a. m.", time(9, 0, spanish, false))
    }

    @Test
    fun frenchTimes() {
        assertEquals("14:05", time(14, 5, french, true))
        assertEquals("09:00", time(9, 0, french, true))
        assertEquals("2:05 PM", time(14, 5, french, false))
        assertEquals("9:00 AM", time(9, 0, french, false))
    }

    @Test
    fun brazilianTimes() {
        assertEquals("14:05", time(14, 5, brazilian, true))
        assertEquals("09:00", time(9, 0, brazilian, true))
        assertEquals("2:05 PM", time(14, 5, brazilian, false))
        assertEquals("9:00 AM", time(9, 0, brazilian, false))
    }

    @Test
    fun compactHoursIn24HourClock() {
        listOf(english, german, spanish, french, brazilian).forEach { locale ->
            assertEquals(locale.toString(), "14", compact(14, locale, true))
            assertEquals(locale.toString(), "0", compact(0, locale, true))
            assertEquals(locale.toString(), "9", compact(9, locale, true))
        }
    }

    @Test
    fun compactHoursIn12HourClock() {
        listOf(english, german, french, brazilian).forEach { locale ->
            assertEquals(locale.toString(), "2 PM", compact(14, locale, false))
            assertEquals(locale.toString(), "12 AM", compact(0, locale, false))
        }
        assertEquals("2 p. m.", compact(14, spanish, false))
        assertEquals("12 a. m.", compact(0, spanish, false))
    }

    @Test
    fun formatHourAddsMinutesOnlyWhenNeeded() {
        assertEquals("14h", plain(ClockFormat.formatHour(date(14, 0), utc, true, german)))
        assertEquals("14:30", plain(ClockFormat.formatHour(date(14, 30), utc, true, german)))
        assertEquals("2 PM", plain(ClockFormat.formatHour(date(14, 0), utc, false, english)))
        assertEquals("2:30 PM", plain(ClockFormat.formatHour(date(14, 30), utc, false, english)))
    }

    @Test
    fun formatUsesTheForecastTimeZone() {
        val tokyo = TimeZone.getTimeZone("Asia/Tokyo")
        val instant = date(14, 0, tokyo)
        assertEquals("14", plain(ClockFormat.format(instant, tokyo, true, minutes = false, locale = german)))
        assertEquals("5", plain(ClockFormat.format(instant, utc, true, minutes = false, locale = german)))
    }

    @Test
    fun clockTextFollowsTheSetting() {
        assertEquals("06:10", plain(ClockFormat.formatClockText("06:10", true, english)))
        assertEquals("6:10 AM", plain(ClockFormat.formatClockText("06:10", false, english)))
        assertEquals("20:58", plain(ClockFormat.formatClockText("20:58", true, german)))
        assertEquals("8:58 PM", plain(ClockFormat.formatClockText("20:58", false, german)))
        assertEquals("8:58 p. m.", plain(ClockFormat.formatClockText("20:58", false, spanish)))
        assertEquals("20:58", plain(ClockFormat.formatClockText("20:58", true, french)))
        assertEquals("8:58 PM", plain(ClockFormat.formatClockText("20:58", false, brazilian)))
        assertEquals("--", ClockFormat.formatClockText("--", true, english))
    }

    @Test
    fun patternsNeverMixClocks() {
        listOf(english, german, spanish, french, brazilian, Locale.CANADA_FRENCH, Locale.KOREA, Locale.JAPAN).forEach { locale ->
            val twentyFour = ClockFormat.pattern(locale, use24Hour = true, minutes = true).replace(Regex("'[^']*'"), "")
            val twelve = ClockFormat.pattern(locale, use24Hour = false, minutes = true).replace(Regex("'[^']*'"), "")
            assertEquals(locale.toString(), false, twentyFour.contains('a') || twentyFour.contains('h'))
            assertEquals(locale.toString(), true, twelve.contains('a') && twelve.contains('h') && !twelve.contains('H'))
            assertEquals(locale.toString(), "H", ClockFormat.pattern(locale, use24Hour = true, minutes = false))
        }
    }

    @Test
    fun zoneLabelIsShortOffset() {
        val winter = Date(1_765_000_000_000)
        assertEquals("GMT-3", ForecastDateFormatter.zoneLabel("America/Argentina/Ushuaia", winter))
        assertEquals("GMT+5:30", ForecastDateFormatter.zoneLabel("Asia/Kolkata", winter))
        assertEquals("GMT", ForecastDateFormatter.zoneLabel("UTC", winter))
        assertEquals(null, ForecastDateFormatter.zoneLabel(null, winter))
    }
}
