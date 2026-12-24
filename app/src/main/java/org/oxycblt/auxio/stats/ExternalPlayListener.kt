/*
 * Copyright (c) 2026 Auxio Project
 * ExternalPlayListener.kt is part of Auxio.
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

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.preference.PreferenceManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.oxycblt.auxio.R
import org.oxycblt.auxio.music.MusicRepository
import org.oxycblt.auxio.music.resolve
import org.oxycblt.musikr.Library
import org.oxycblt.musikr.Song
import timber.log.Timber as L

/** Notification access allows reading media sessions. Notification contents are unused. */
@AndroidEntryPoint
class ExternalPlayListener : NotificationListenerService(), MusicRepository.UpdateListener {
    @Inject lateinit var music: MusicRepository
    @Inject lateinit var stats: StatsRepository

    private val manager by lazy { checkNotNull(getSystemService(MediaSessionManager::class.java)) }
    private val component by lazy { ComponentName(this, ExternalPlayListener::class.java) }
    private val prefs by lazy { PreferenceManager.getDefaultSharedPreferences(this) }
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val sessions = mutableMapOf<MediaSession.Token, Session>()
    private var connected = false
    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        if (connected) sync(controllers.orEmpty())
    }
    private val preferencesChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (connected && (key == null || key == getString(R.string.set_key_external_apps))) {
            refresh()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (connected) return
        connected = true
        music.addUpdateListener(this)
        prefs.registerOnSharedPreferenceChangeListener(preferencesChanged)
        try {
            manager.addOnActiveSessionsChangedListener(changed, component)
            refresh()
        } catch (_: SecurityException) {
            disconnect()
        }
    }

    private fun refresh() {
        try {
            sync(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            // Access can be revoked before Android delivers onListenerDisconnected.
            disconnect()
        }
    }

    private fun sync(controllers: List<MediaController>) {
        val enabled = enabledExternalApps()
        val active =
            controllers
                .filter { it.packageName != packageName && it.packageName in enabled }
                .associateBy { it.sessionToken }
        for (token in sessions.keys - active.keys) sessions.remove(token)?.release()
        for ((token, controller) in active) {
            if (token !in sessions) {
                val session = Session(controller)
                sessions[token] = session
                session.attach()
            }
        }
    }

    override fun onListenerDisconnected() {
        disconnect()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        if (!connected) return
        connected = false
        music.removeUpdateListener(this)
        prefs.unregisterOnSharedPreferenceChangeListener(preferencesChanged)
        manager.removeOnActiveSessionsChangedListener(changed)
        sessions.values.forEach { it.release() }
        sessions.clear()
    }

    override fun onMusicChanges(changes: MusicRepository.Changes) {
        if (!changes.deviceLibrary) return
        val library = music.library ?: return
        writeScope.launch {
            try {
                stats.mergeExternal(libraryLookup(library))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                L.e(e, "Could not merge external plays")
            }
        }
    }

    private inner class Candidate(val song: Song) {
        val title by lazy { song.name.resolve(this@ExternalPlayListener) }
        val artists by lazy { song.artists.map { it.name.resolve(this@ExternalPlayListener) } }
        val album by lazy { song.album.name.resolve(this@ExternalPlayListener) }
    }

    private fun libraryLookup(library: Library): (ExternalTrack, Long) -> PlayEvent? {
        // Skip the library walk entirely when there are no external plays.
        val candidates by lazy { library.songs.map { Candidate(it) } }
        return { track, startedAt ->
            matchLibrarySong(
                    track,
                    candidates,
                    Candidate::title,
                    Candidate::artists,
                    Candidate::album,
                )
                ?.let { playEventFor(this, it.song, startedAt) }
        }
    }

    private fun eventFor(pkg: String, track: ExternalTrack, startedAt: Long): PlayEvent =
        music.library?.let { libraryLookup(it)(track, startedAt) }
            ?: externalPlayEvent(pkg, track, startedAt)

    private inner class Session(private val controller: MediaController) :
        MediaController.Callback() {
        private val recorder =
            ExternalPlayRecorder(
                controller.packageName,
                stats,
                { track, start -> eventFor(controller.packageName, track, start) },
                mainScope,
                writeScope,
                SystemClock::elapsedRealtime,
                System::currentTimeMillis,
            )

        fun attach() {
            controller.registerCallback(this)
            update(controller.metadata, controller.playbackState)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            // A metadata refresh can carry an old playback position, not a new loop.
            update(metadata, controller.playbackState, PlaybackState.PLAYBACK_POSITION_UNKNOWN)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            update(controller.metadata, state)
        }

        private fun update(
            metadata: MediaMetadata?,
            state: PlaybackState?,
            position: Long = state?.position ?: PlaybackState.PLAYBACK_POSITION_UNKNOWN,
        ) {
            if (sessions[controller.sessionToken] !== this) return
            val track = metadata?.let {
                ExternalTrack(
                    it.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                    it.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty().ifBlank {
                        it.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
                    },
                    it.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                    it.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
                )
            }
            recorder.onUpdate(track, state?.state == PlaybackState.STATE_PLAYING, position)
        }

        override fun onSessionDestroyed() {
            if (sessions.remove(controller.sessionToken, this)) release()
        }

        fun release() {
            controller.unregisterCallback(this)
            recorder.release()
        }
    }
}

internal fun Context.enabledExternalApps(): Set<String> =
    PreferenceManager.getDefaultSharedPreferences(this)
        .getStringSet(getString(R.string.set_key_external_apps), null)
        ?.intersect(KNOWN_STREAMING_APPS) ?: KNOWN_STREAMING_APPS.toSet()
