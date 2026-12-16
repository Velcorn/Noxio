/*
 * Copyright (c) 2026 Auxio Project
 * BedtimeSettings.kt is part of Auxio.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package org.oxycblt.auxio.playback.timer

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import org.oxycblt.auxio.R

/**
 * The time of the day in which the sleep timer starts by itself, in minutes since midnight.
 *
 * @param startMinute The bedtime, the first minute that counts.
 * @param endMinute The first minute that no longer counts. Earlier than [startMinute] when the
 *   night goes past midnight; the same means around the clock.
 */
data class Bedtime(val startMinute: Int, val endMinute: Int) {
    /** The date on which the night that [now] is in started, or null when it is not night. */
    fun nightOf(now: LocalDateTime): LocalDate? {
        val minute = now.hour * 60 + now.minute
        val today = now.toLocalDate()
        return if (startMinute < endMinute) {
            today.takeIf { minute in startMinute until endMinute }
        } else {
            when {
                minute >= startMinute -> today
                minute < endMinute -> today.minusDays(1)
                else -> null
            }
        }
    }
}

/** Whether and when the sleep timer starts by itself. */
class BedtimeSettings @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val enabledKey = context.getString(R.string.set_key_sleep_auto)
    private val startKey = context.getString(R.string.set_key_sleep_auto_start)
    private val endKey = context.getString(R.string.set_key_sleep_auto_end)

    val enabled: Boolean
        get() = preferences.getBoolean(enabledKey, false)

    /** The bedtime, in minutes since midnight. */
    var startMinute: Int
        get() = preferences.getInt(startKey, DEFAULT_START).coerceIn(0, LAST_MINUTE)
        set(value) = preferences.edit { putInt(startKey, value.coerceIn(0, LAST_MINUTE)) }

    /** When the night is over, in minutes since midnight. */
    var endMinute: Int
        get() = preferences.getInt(endKey, DEFAULT_END).coerceIn(0, LAST_MINUTE)
        set(value) = preferences.edit { putInt(endKey, value.coerceIn(0, LAST_MINUTE)) }

    /** See [Bedtime.nightOf]. */
    fun nightOf(now: LocalDateTime) = Bedtime(startMinute, endMinute).nightOf(now)

    /** Do not start a timer by itself anymore in [night]. */
    fun skip(night: LocalDate) = preferences.edit { putLong(KEY_SKIPPED, night.toEpochDay()) }

    fun isSkipped(night: LocalDate) =
        preferences.getLong(KEY_SKIPPED, Long.MIN_VALUE) == night.toEpochDay()

    /** Forget a skipped night, for when the user switches the setting on again. */
    fun clearSkip() = preferences.edit { remove(KEY_SKIPPED) }

    companion object {
        const val DEFAULT_START = 23 * 60
        const val DEFAULT_END = 5 * 60
        private const val KEY_SKIPPED = "noxio_sleep_auto_skipped_night"
        private const val LAST_MINUTE = 24 * 60 - 1
    }
}
