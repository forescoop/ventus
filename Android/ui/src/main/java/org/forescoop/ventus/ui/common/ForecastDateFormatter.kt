//
//  ForecastDateFormatter.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-23.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.common

import android.content.Context
import android.text.format.DateFormat
import org.forescoop.ventus.data.model.SpotForecast
import java.text.SimpleDateFormat
import java.util.*

object ForecastDateFormatter {
    fun formatHour(context: Context, date: Date?, timeZone: String? = null): String =
        formatHour(date, timeZone, DateFormat.is24HourFormat(context))

    fun formatHour(date: Date?, timeZone: String?, use24Hour: Boolean): String {
        if (date == null) return "--"
        return ClockFormat.formatHour(date, zone(timeZone), use24Hour)
    }

    fun formatTime(date: Date?, timeZone: String?, use24Hour: Boolean): String {
        if (date == null) return "--"
        return ClockFormat.format(date, zone(timeZone), use24Hour, minutes = true)
    }

    fun zoneLabel(timeZone: String?, at: Date = Date()): String? {
        val id = timeZone?.takeIf { it.isNotBlank() } ?: return null
        val minutes = TimeZone.getTimeZone(id).getOffset(at.time) / 60_000
        if (minutes == 0) return "GMT"
        val sign = if (minutes < 0) "-" else "+"
        val hours = kotlin.math.abs(minutes) / 60
        val rest = kotlin.math.abs(minutes) % 60
        return "GMT$sign$hours" + if (rest > 0) String.format(Locale.US, ":%02d", rest) else ""
    }

    private fun zone(timeZone: String?): TimeZone =
        if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()

    fun formatDay(date: Date?, timeZone: String? = null): String {
        if (date == null) return ""
        val tz = if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()
        val sdf = SimpleDateFormat("EEE d", Locale.getDefault())
        sdf.timeZone = tz
        return sdf.format(date)
    }

    fun formatDayTitle(date: Date?, timeZone: String? = null, compact: Boolean = false): String {
        if (date == null) return ""
        val tz = if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()
        val locale = Locale.getDefault()
        val skeleton = if (compact) "EEEMMMd" else "EEEEMMMMd"
        val sdf = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        sdf.timeZone = tz
        return sdf.format(date)
    }

    fun dayKey(date: Date?, timeZone: String? = null): String {
        if (date == null) return ""
        val tz = if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        sdf.timeZone = tz
        return sdf.format(date)
    }

    fun isToday(date: Date?, timeZone: String? = null): Boolean {
        if (date == null) return false
        val tz = if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()
        
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        sdf.timeZone = tz
        
        val now = sdf.format(Date())
        val target = sdf.format(date)
        
        val match = now == target
        return match
    }

    fun shouldShowDay(date: Date?, timeZone: String? = null): Boolean {
        return !isToday(date, timeZone)
    }
}
