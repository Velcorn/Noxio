/*
 * Copyright (c) 2026 Auxio Project
 * BedtimeSettingsTest.kt is part of Auxio.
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
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BedtimeSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val settings = BedtimeSettings(context)
    private val today = LocalDate.of(2026, 12, 16)
    private val yesterday = today.minusDays(1)

    @Before fun clear() = preferences.edit(commit = true) { clear() }

    private fun at(hour: Int, minute: Int): LocalDateTime = today.atTime(hour, minute)

    @Test
    fun itIsOffFromElevenToFiveUntilChanged() {
        assertFalse(settings.enabled)
        assertEquals(23 * 60, settings.startMinute)
        assertEquals(5 * 60, settings.endMinute)
    }

    @Test
    fun aNightPastMidnightBelongsToTheDayItStarted() {
        assertNull(settings.nightOf(at(22, 59)))
        assertEquals(today, settings.nightOf(at(23, 0)))
        assertEquals(today, settings.nightOf(at(23, 59)))
        assertEquals(yesterday, settings.nightOf(at(0, 0)))
        assertEquals(yesterday, settings.nightOf(at(4, 59)))
        assertNull(settings.nightOf(at(5, 0)))
    }

    @Test
    fun aBedtimeAfterMidnightStaysWithinOneDay() {
        val bedtime = Bedtime(60, 6 * 60)
        assertNull(bedtime.nightOf(at(0, 59)))
        assertEquals(today, bedtime.nightOf(at(1, 0)))
        assertEquals(today, bedtime.nightOf(at(5, 59)))
        assertNull(bedtime.nightOf(at(6, 0)))
        assertNull(bedtime.nightOf(at(23, 0)))
    }

    @Test
    fun theSameTimeTwiceIsAroundTheClock() {
        val bedtime = Bedtime(12 * 60, 12 * 60)
        assertEquals(yesterday, bedtime.nightOf(at(11, 59)))
        assertEquals(today, bedtime.nightOf(at(12, 0)))
    }

    @Test
    fun changedTimesAreKeptWithinTheDay() {
        settings.startMinute = 22 * 60 + 30
        settings.endMinute = 5_000
        assertEquals(22 * 60 + 30, BedtimeSettings(context).startMinute)
        assertEquals(24 * 60 - 1, BedtimeSettings(context).endMinute)

        val key = context.getString(org.oxycblt.auxio.R.string.set_key_sleep_auto_start)
        preferences.edit(commit = true) { putInt(key, -5) }
        assertEquals(0, settings.startMinute)
    }

    @Test
    fun onlyTheSkippedNightIsSkipped() {
        assertFalse(settings.isSkipped(today))
        settings.skip(today)
        assertTrue(settings.isSkipped(today))
        assertFalse(settings.isSkipped(yesterday))
        assertFalse(settings.isSkipped(today.plusDays(1)))
        settings.clearSkip()
        assertFalse(settings.isSkipped(today))
    }
}
