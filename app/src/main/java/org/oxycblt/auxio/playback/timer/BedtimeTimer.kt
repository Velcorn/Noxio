/*
 * Copyright (c) 2026 Auxio Project
 * BedtimeTimer.kt is part of Auxio.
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

import java.time.LocalDateTime
import javax.inject.Inject
import timber.log.Timber as L

/**
 * Starts the [SleepTimer] by itself while music plays at night, so it cannot be forgotten, unless
 * the user stopped a timer in that night.
 */
class BedtimeTimer
@Inject
constructor(
    private val settings: BedtimeSettings,
    private val presets: SleepTimerPresets,
    private val sleepTimer: SleepTimer,
) {
    /**
     * Start the longest duration if it is night and no timer runs. Only call this while music
     * plays.
     *
     * @return Whether a timer was started.
     */
    fun startIfDue(now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (!settings.enabled || sleepTimer.state.value != SleepTimerState.Off) return false
        val night = settings.nightOf(now) ?: return false
        if (settings.isSkipped(night)) return false
        L.d("Playing after bedtime, starting the sleep timer")
        sleepTimer.startAutomatically(presets.load(sleepTimer).last())
        return true
    }

    /** The user stops the timer: none starts by itself for the rest of the night. */
    fun stop(now: LocalDateTime = LocalDateTime.now()) {
        settings.nightOf(now)?.let(settings::skip)
        sleepTimer.cancel()
    }
}
