package org.forescoop.ventus.ui.common

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ClockFormat {
    private data class Token(val text: String, val field: Char?)

    fun pattern(locale: Locale, use24Hour: Boolean, minutes: Boolean): String {
        val base = runCatching {
            DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale)
        }.getOrNull() ?: "HH:mm"
        var tokens = tokenize(base).filterNot { it.field == 's' || it.field == 'S' }
        val baseIs12Hour = tokens.any { it.field == 'h' || it.field == 'K' }
        tokens = when {
            use24Hour -> trimSpaces(tokens.filterNot { it.field in PERIODS }).map { token ->
                when {
                    token.field !in HOURS -> token
                    !minutes -> Token("H", 'H')
                    baseIs12Hour -> Token("HH", 'H')
                    else -> Token(token.text.replace('k', 'H'), 'H')
                }
            }
            baseIs12Hour -> tokens.map { token ->
                when {
                    token.field == 'b' || token.field == 'B' -> Token("a", 'a')
                    token.field in HOURS -> Token("h", 'h')
                    else -> token
                }
            }
            else -> tokens.map { if (it.field in HOURS) Token("h", 'h') else it } + Token(" ", null) + Token("a", 'a')
        }
        if (!minutes) tokens = trimSpaces(withoutMinutes(tokens))
        return tokens.joinToString("") { it.text }
    }

    fun format(
        date: Date,
        timeZone: TimeZone,
        use24Hour: Boolean,
        minutes: Boolean,
        locale: Locale = Locale.getDefault()
    ): String = SimpleDateFormat(pattern(locale, use24Hour, minutes), locale)
        .apply { this.timeZone = timeZone }
        .format(date)

    fun formatHour(date: Date, timeZone: TimeZone, use24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val calendar = Calendar.getInstance(timeZone).apply { time = date }
        val text = format(date, timeZone, use24Hour, calendar.get(Calendar.MINUTE) != 0, locale)
        return if (use24Hour && text.all { it.isDigit() }) text + "h" else text
    }

    fun formatClockText(text: String, use24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        if (parts.size < 2 || parts[0] !in 0..23 || parts[1] !in 0..59) return text
        val utc = TimeZone.getTimeZone("UTC")
        val calendar = Calendar.getInstance(utc).apply {
            clear()
            set(2000, Calendar.JANUARY, 1, parts[0], parts[1])
        }
        return format(calendar.time, utc, use24Hour, minutes = true, locale = locale)
    }

    private val HOURS = setOf('h', 'H', 'k', 'K')
    private val PERIODS = setOf('a', 'b', 'B')

    private fun tokenize(pattern: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < pattern.length) {
            val char = pattern[index]
            when {
                char == '\'' -> {
                    var end = index + 1
                    while (end < pattern.length) {
                        if (pattern[end] == '\'') {
                            if (end + 1 < pattern.length && pattern[end + 1] == '\'') end += 2 else break
                        } else end++
                    }
                    end = minOf(end + 1, pattern.length)
                    tokens += Token(pattern.substring(index, end), null)
                    index = end
                }
                char.isLetter() && char.code < 128 -> {
                    var end = index
                    while (end < pattern.length && pattern[end] == char) end++
                    tokens += Token(pattern.substring(index, end), char)
                    index = end
                }
                else -> {
                    var end = index
                    while (end < pattern.length && pattern[end] != '\'' && !(pattern[end].isLetter() && pattern[end].code < 128)) end++
                    tokens += Token(pattern.substring(index, end), null)
                    index = end
                }
            }
        }
        return tokens
    }

    private fun withoutMinutes(tokens: List<Token>): List<Token> {
        val minute = tokens.indexOfFirst { it.field == 'm' }
        if (minute < 0) return tokens
        var from = minute
        while (from > 0 && tokens[from - 1].field == null) from--
        var to = minute + 1
        if (from == 0) while (to < tokens.size && tokens[to].field == null) to++
        return tokens.subList(0, from) + tokens.subList(to, tokens.size)
    }

    private fun isSpace(token: Token) = token.field == null && token.text.all { it.isWhitespace() || Character.isSpaceChar(it) }

    private fun trimSpaces(tokens: List<Token>): List<Token> =
        tokens.dropWhile(::isSpace).dropLastWhile(::isSpace)
}

val LocalUse24Hour = compositionLocalOf<Boolean?> { null }

@Composable
fun use24HourClock(): Boolean = LocalUse24Hour.current ?: DateFormat.is24HourFormat(LocalContext.current)

@Composable
fun ProvideClockFormat(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var use24Hour by remember(context) { mutableStateOf(DateFormat.is24HourFormat(context)) }
    DisposableEffect(context) {
        use24Hour = DateFormat.is24HourFormat(context)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                use24Hour = DateFormat.is24HourFormat(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    CompositionLocalProvider(LocalUse24Hour provides use24Hour, content = content)
}
