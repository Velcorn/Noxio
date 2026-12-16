/*
 * Copyright (c) 2026 Auxio Project
 * SleepTimerController.kt is part of Auxio.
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
 
package org.oxycblt.auxio.playback.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.oxycblt.auxio.playback.state.PlaybackStateManager
import org.oxycblt.auxio.playback.timer.BedtimeTimer
import org.oxycblt.auxio.playback.timer.ShakeDetector
import org.oxycblt.auxio.playback.timer.SleepFade
import org.oxycblt.auxio.playback.timer.SleepTimer
import org.oxycblt.auxio.playback.timer.SleepTimerMode
import org.oxycblt.auxio.playback.timer.SleepTimerNotification
import org.oxycblt.auxio.playback.timer.SleepTimerState
import timber.log.Timber as L

/**
 * Runs the [SleepTimer] inside the playback service: counts down, fades the volume, stops playback
 * and listens for shakes. Lives next to the player since it needs to control its volume and
 * pause-at-end behavior.
 *
 * @param scope Where the countdown runs.
 * @param onPauseAtEndChanged Called when the timer needs the player to pause at the end of the
 *   current track (or no longer needs that).
 */
@OptIn(UnstableApi::class)
class SleepTimerController(
    private val context: Context,
    private val player: ExoPlayer,
    private val playbackManager: PlaybackStateManager,
    private val sleepTimer: SleepTimer,
    private val bedtimeTimer: BedtimeTimer,
    private val scope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val onPauseAtEndChanged: (Boolean) -> Unit,
) : SensorEventListener {
    private var job: Job? = null
    private var bedtimeJob: Job? = null
    private val notification = SleepTimerNotification(context)

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private var listeningForShake = false
    private val shakeDetector = ShakeDetector()

    private val playbackListener =
        object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlaying(isPlaying)
            }
        }

    fun attach() {
        player.addListener(playbackListener)
        onPlaying(player.isPlaying)
        scope.launch { sleepTimer.state.collect(::onState) }
    }

    private fun onPlaying(isPlaying: Boolean) {
        sleepTimer.setPlaying(isPlaying)
        bedtimeJob?.cancel()
        if (isPlaying) {
            // Checked again and again, since bedtime can come while the music is playing.
            bedtimeJob = scope.launch {
                while (true) {
                    bedtimeTimer.startIfDue()
                    delay(BEDTIME_CHECK_MS)
                }
            }
        }
    }

    fun release() {
        player.removeListener(playbackListener)
        scope.cancel()
        stopListeningForShake()
        notification.release()
        // The service is going away, don't leave a timer armed for the next one.
        sleepTimer.cancel()
        onPauseAtEndChanged(false)
        player.volume = 1f
    }

    /** Called by the player holder when playback paused because a track finished. */
    fun onTrackEnded() {
        val state = sleepTimer.state.value
        if (state is SleepTimerState.Active && state.mode == SleepTimerMode.EndOfTrack) {
            L.d("Track ended, sleep timer done")
            sleepTimer.cancel()
        }
    }

    private fun onState(state: SleepTimerState) {
        job?.cancel()
        // Any state change (cancel, reset, new timer) puts the volume back, so a reset during a
        // fade-out brings the music back.
        player.volume = 1f
        notification.show(state)
        when (state) {
            SleepTimerState.Off -> {
                onPauseAtEndChanged(false)
                stopListeningForShake()
            }
            is SleepTimerState.Active ->
                when (state.mode) {
                    is SleepTimerMode.Minutes -> {
                        onPauseAtEndChanged(false)
                        startListeningForShake()
                        if (state.pausedRemainingMs == null) {
                            job = scope.launch { countdown(state) }
                        }
                    }
                    SleepTimerMode.EndOfTrack -> {
                        onPauseAtEndChanged(true)
                        stopListeningForShake()
                        job = scope.launch { fadeBeforeTrackEnd(state) }
                    }
                }
        }
    }

    private suspend fun countdown(state: SleepTimerState.Active) {
        // When the last song is allowed to finish, the fade happens at the end of that song
        // instead, so playback carries on at full volume when the time is up.
        val fadeMs = if (state.fade && !state.finishSong) FADE_MS else 0L
        delay((state.endsAt - fadeMs - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        while (true) {
            val remaining = state.endsAt - SystemClock.elapsedRealtime()
            if (remaining <= 0) {
                break
            }
            if (fadeMs > 0) {
                player.volume = SleepFade.volume(remaining, fadeMs)
            }
            delay(STEP_MS)
        }
        if (state.finishSong && player.isPlaying) {
            // The state change starts waiting for the end of the track, see onState.
            L.d("Sleep timer expired, letting the song finish")
            sleepTimer.finishTrack()
            return
        }
        L.d("Sleep timer expired, pausing")
        playbackManager.playing(false)
        // Cancelling restores the volume for the next time playback is started.
        sleepTimer.cancel()
    }

    private suspend fun fadeBeforeTrackEnd(state: SleepTimerState.Active) {
        // Pausing at the end of the track is done by the player (see onPauseAtEndChanged), all
        // we do here is the fade. Recomputing from the player every step means seeking and
        // skipping around the end of a track behave sensibly.
        while (state.fade) {
            val duration = player.duration
            val volume =
                if (player.isPlaying && duration != C.TIME_UNSET) {
                    SleepFade.volume(duration - player.currentPosition, FADE_MS)
                } else {
                    1f
                }
            player.volume = volume
            delay(STEP_MS)
        }
    }

    // --- SHAKE TO RESET ---

    private fun startListeningForShake() {
        if (listeningForShake || !sleepTimer.shakeToReset) {
            return
        }
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        shakeDetector.clear()
        listeningForShake =
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
    }

    private fun stopListeningForShake() {
        if (listeningForShake) {
            sensorManager?.unregisterListener(this)
            listeningForShake = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (shakeDetector.onSample(g, SystemClock.elapsedRealtime())) {
            L.d("Shake detected, resetting sleep timer")
            sleepTimer.reset()
            vibrate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun vibrate() {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(VIBRATE_MS, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        } else {
            @Suppress("DEPRECATION") vibrator.vibrate(VIBRATE_MS)
        }
    }

    private companion object {
        const val FADE_MS = 8_000L
        const val STEP_MS = 100L
        const val VIBRATE_MS = 80L
        const val BEDTIME_CHECK_MS = 30_000L
    }
}
