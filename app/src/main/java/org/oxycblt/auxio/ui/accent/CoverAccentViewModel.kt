/*
 * Copyright (c) 2026 Auxio Project
 * CoverAccentViewModel.kt is part of Auxio.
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
 
package org.oxycblt.auxio.ui.accent

import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.oxycblt.auxio.playback.state.PlaybackStateManager
import org.oxycblt.auxio.playback.state.QueueChange
import org.oxycblt.auxio.ui.UISettings
import org.oxycblt.musikr.MusicParent
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.covers.Cover

@HiltViewModel
class CoverAccentViewModel
@Inject
constructor(
    private val playbackManager: PlaybackStateManager,
    private val uiSettings: UISettings,
    private val source: CoverSchemeSource,
) : ViewModel(), PlaybackStateManager.Listener {
    private val cache = LruCache<Cover, CoverColors>(16)
    private var nightMode: Boolean? = null
    private var cover: Cover? = null
    private var load: Job? = null
    private val current = MutableStateFlow<CoverColors?>(null)
    val colors: StateFlow<CoverColors?> = current

    init {
        playbackManager.addListener(this)
    }

    override fun onCleared() {
        playbackManager.removeListener(this)
    }

    override fun onNewPlayback(
        parent: MusicParent?,
        queue: List<Song>,
        index: Int,
        isShuffled: Boolean,
    ) = onSong(playbackManager.currentSong)

    override fun onIndexMoved(index: Int) = onSong(playbackManager.currentSong)

    override fun onQueueChanged(queue: List<Song>, index: Int, change: QueueChange) {
        if (change.type == QueueChange.Type.SONG) onSong(playbackManager.currentSong)
    }

    // The activity can be recreated in a different night mode while this model survives.
    fun onThemeChanged(isNight: Boolean) {
        if (nightMode != null && nightMode != isNight) {
            cache.evictAll()
            onSong(null)
        }
        nightMode = isNight
        onSong(playbackManager.currentSong)
    }

    internal fun onSong(song: Song?) {
        val key = if (uiSettings.accent.isCover) song?.cover else null
        if (key == cover) return
        load?.cancel()
        cover = key
        if (song == null || key == null) {
            current.value = null
            return
        }
        cache.get(key)?.let {
            current.value = it
            return
        }
        load = viewModelScope.launch {
            val result = source.colorsFor(song)
            ensureActive()
            if (result != null) cache.put(key, result)
            current.value = result
        }
    }
}
