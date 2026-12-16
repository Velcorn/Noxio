/*
 * Copyright (c) 2026 Auxio Project
 * ExternalPlayRecorder.kt is part of Auxio.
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
 
package org.oxycblt.auxio.stats

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Tracks one media session. Updates and checkpoints run on the main thread. */
class ExternalPlayRecorder(
    private val pkg: String,
    private val repository: StatsRepository,
    private val eventFor: (ExternalTrack, startedAt: Long) -> PlayEvent,
    private val mainScope: CoroutineScope,
    private val writeScope: CoroutineScope,
    private val now: () -> Long,
    private val wallNow: () -> Long,
) {
    private val tracker = PlayTracker()
    private var current: Recording? = null

    // A queued write must still see its own track after the session moves on.
    private inner class Recording(@Volatile var track: ExternalTrack, startedAt: Long) {
        val write = PlayWrite(repository) { eventFor(this.track, startedAt) }
    }

    private var checkpointJob: Job? = null

    fun onUpdate(track: ExternalTrack?, playing: Boolean, positionMs: Long) {
        if (track == null || track.title.isBlank()) {
            release()
            return
        }
        val time = now()
        val key = track.key(pkg)
        val recording = current?.takeIf { key == tracker.current }
        if (recording != null && track.durationMs > 0) {
            tracker.setDuration(track.durationMs)
            if (track.durationMs != recording.track.durationMs) {
                recording.track = track
                writeScope.launch { recording.write.updateExternalDuration(track.durationMs) }
            }
        }
        if (recording == null || (positionMs >= 0 && tracker.isLoop(positionMs, time))) {
            val latest = recording?.track ?: track
            release()
            val startedAt = wallNow()
            tracker.begin(key, latest.durationMs, startedAt, playing, time)
            current = Recording(latest, startedAt)
        } else {
            tracker.setPlaying(playing, time)
        }
        updateCheckpoints(playing)
    }

    fun release() {
        checkpointJob?.cancel()
        checkpointJob = null
        checkpoint()
        tracker.clear()
        current = null
    }

    private fun checkpoint() {
        val play = tracker.snapshot(now()) ?: return
        val pending = current?.write ?: return
        writeScope.launch { pending.write(play.listenedMs) }
    }

    private fun updateCheckpoints(playing: Boolean) {
        if (playing && checkpointJob == null) {
            checkpointJob = mainScope.launch {
                while (isActive) {
                    delay(CHECKPOINT_MS)
                    checkpoint()
                }
            }
        } else if (!playing && checkpointJob != null) {
            checkpointJob?.cancel()
            checkpointJob = null
            checkpoint()
        }
    }

    private companion object {
        const val CHECKPOINT_MS = 15_000L
    }
}
