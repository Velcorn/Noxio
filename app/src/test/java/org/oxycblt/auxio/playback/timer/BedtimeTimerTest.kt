/*
 * Copyright (c) 2026 Auxio Project
 * BedtimeTimerTest.kt is part of Auxio.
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
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.R
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BedtimeTimerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val presets = SleepTimerPresets(context)
    private val sleepTimer = SleepTimerImpl(context)
    private val bedtimeTimer = BedtimeTimer(BedtimeSettings(context), presets, sleepTimer)
    private val evening = LocalDateTime.of(2026, 12, 16, 22, 0)
    private val night = LocalDateTime.of(2026, 12, 16, 23, 30)

    @Before
    fun setUp() {
        preferences.edit(commit = true) { clear() }
        enable(true)
    }

    private fun enable(enabled: Boolean) =
        preferences.edit(commit = true) {
            putBoolean(context.getString(R.string.set_key_sleep_auto), enabled)
        }

    private fun mode() = (sleepTimer.state.value as SleepTimerState.Active).mode

    @Test
    fun theLongestDurationStartsAtNight() {
        presets.save(listOf(90, 20, 40))
        assertTrue(bedtimeTimer.startIfDue(night))
        assertEquals(SleepTimerMode.Minutes(90), mode())
    }

    @Test
    fun nothingStartsWhenSwitchedOffOrDuringTheDay() {
        assertFalse(bedtimeTimer.startIfDue(evening))
        enable(false)
        assertFalse(bedtimeTimer.startIfDue(night))
        assertEquals(SleepTimerState.Off, sleepTimer.state.value)
    }

    @Test
    fun aRunningOrPausedTimerIsNotReplaced() {
        sleepTimer.start(SleepTimerMode.Minutes(10))
        assertFalse(bedtimeTimer.startIfDue(night))
        sleepTimer.setPlaying(false)
        assertFalse(bedtimeTimer.startIfDue(night))
        assertEquals(SleepTimerMode.Minutes(10), mode())
    }

    @Test
    fun aTimerThatRanOutStartsAgain() {
        assertTrue(bedtimeTimer.startIfDue(night))
        sleepTimer.cancel()
        assertTrue(bedtimeTimer.startIfDue(night.plusHours(1)))
    }

    @Test
    fun stoppingItKeepsItOffUntilTheNextNight() {
        assertTrue(bedtimeTimer.startIfDue(night))
        bedtimeTimer.stop(night)
        assertEquals(SleepTimerState.Off, sleepTimer.state.value)
        assertFalse(bedtimeTimer.startIfDue(night.plusMinutes(1)))
        assertFalse(bedtimeTimer.startIfDue(night.plusHours(3)))
        assertTrue(bedtimeTimer.startIfDue(night.plusDays(1)))
    }

    @Test
    fun stoppingATimerBeforeBedtimeDoesNotSkipTheNight() {
        sleepTimer.start(SleepTimerMode.Minutes(10))
        bedtimeTimer.stop(evening)
        assertTrue(bedtimeTimer.startIfDue(night))
    }
}
