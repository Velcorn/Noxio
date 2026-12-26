/*
 * Copyright (c) 2026 Auxio Project
 * CoverTheme.kt is part of Auxio.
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

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.oxycblt.auxio.R
import org.oxycblt.auxio.image.BitmapProvider
import org.oxycblt.auxio.playback.state.PlaybackStateManager
import org.oxycblt.auxio.playback.state.Progression
import org.oxycblt.auxio.playback.state.QueueChange
import org.oxycblt.auxio.ui.UISettings
import org.oxycblt.auxio.util.isNight
import org.oxycblt.musikr.MusicParent
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.covers.Cover

interface CoverBitmaps {
    suspend fun load(song: Song): Bitmap?
}

class BitmapProviderCoverBitmaps @Inject constructor(private val bitmapProvider: BitmapProvider) :
    CoverBitmaps {
    override suspend fun load(song: Song): Bitmap? = suspendCancellableCoroutine { continuation ->
        bitmapProvider.load(
            song,
            object : BitmapProvider.Target {
                override fun onConfigRequest(builder: ImageRequest.Builder) =
                    builder.size(128).allowHardware(false)

                override fun onCompleted(bitmap: Bitmap?) {
                    continuation.resume(bitmap)
                }
            },
        )
        continuation.invokeOnCancellation { bitmapProvider.release() }
    }
}

interface CoverStore {
    fun read(): Bitmap?

    fun write(bitmap: Bitmap?)
}

class FileCoverStore @Inject constructor(@ApplicationContext context: Context) : CoverStore {
    private val file = File(context.filesDir, "cover_theme.png")
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    override fun read(): Bitmap? = if (file.exists()) BitmapFactory.decodeFile(file.path) else null

    override fun write(bitmap: Bitmap?) {
        writes.launch {
            if (bitmap == null) {
                file.delete()
                return@launch
            }
            try {
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } catch (_: IOException) {
                // A failed cache write must not interrupt playback.
                file.delete()
            }
        }
    }
}

@Singleton
class CoverThemeController
internal constructor(
    private val playbackManager: PlaybackStateManager,
    private val uiSettings: UISettings,
    private val bitmaps: CoverBitmaps,
    private val store: CoverStore,
    private val scope: CoroutineScope,
) : PlaybackStateManager.Listener {
    @Inject
    constructor(
        playbackManager: PlaybackStateManager,
        uiSettings: UISettings,
        bitmaps: CoverBitmaps,
        store: CoverStore,
    ) : this(
        playbackManager,
        uiSettings,
        bitmaps,
        store,
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    private var restored = false
    var bitmap: Bitmap? = null
        private set
        get() {
            if (!restored) {
                field = store.read()
                restored = true
            }
            return field
        }

    val isActive: Boolean
        get() = uiSettings.coverColors && bitmap != null

    private val changes = MutableStateFlow(0)
    val version: StateFlow<Int> = changes
    private var playing = false
    private var cover: Cover? = null
    private var pending: Job? = null
    private var settle: CompletableDeferred<Unit>? = null

    init {
        playbackManager.addListener(this)
    }

    override fun onNewPlayback(
        parent: MusicParent?,
        queue: List<Song>,
        index: Int,
        isShuffled: Boolean,
    ) = sync()

    override fun onIndexMoved(index: Int) = sync()

    override fun onQueueChanged(queue: List<Song>, index: Int, change: QueueChange) {
        if (change.type == QueueChange.Type.SONG) sync()
    }

    override fun onProgressionChanged(progression: Progression) {
        // Seeks and buffering must not restart the settle delay.
        if (progression.isPlaying == playing) return
        playing = progression.isPlaying
        sync()
    }

    // Enabling cover colors during playback does not itself trigger a playback callback.
    fun onCoverColorsChanged() {
        pending?.cancel()
        sync()
    }

    private fun sync() {
        onSong(playbackManager.currentSong.takeIf { playbackManager.progression.isPlaying })
    }

    internal fun onSong(song: Song?) {
        if (!uiSettings.coverColors) return
        pending?.cancel()
        val key = song?.cover
        // A restored PNG has no known cover key until playback is restored.
        if (key == cover && (key != null || bitmap == null)) return
        val signal = CompletableDeferred<Unit>()
        settle = signal
        pending = scope.launch {
            withTimeoutOrNull(1000) { signal.await() }
            val result =
                if (song == null || key == null) null
                else
                    try {
                        bitmaps.load(song)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
            ensureActive()
            if (!uiSettings.coverColors) return@launch
            cover = key
            if (bitmap === result) return@launch
            store.write(result)
            bitmap = result
            changes.value++
        }
    }

    fun settleNow() {
        settle?.complete(Unit)
    }
}

fun Activity.applyCoverTheme(controller: CoverThemeController, uiSettings: UISettings) {
    if (!uiSettings.coverColors) return
    val bitmap = controller.bitmap ?: return
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val options = DynamicColorsOptions.Builder().setThemeOverlay(R.style.ThemeOverlay_Auxio_Cover)
    options.setContentBasedSource(coverSeed(pixels, isNight))
    DynamicColors.applyToActivityIfAvailable(this, options.build())
    // Material's colors replace the surfaces too; the black theme wants its own back.
    if (isNight && uiSettings.useBlackTheme) {
        theme.applyStyle(R.style.ThemeOverlay_Auxio_CoverBlack, true)
    }
}
