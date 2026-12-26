/*
 * Copyright (c) 2026 Auxio Project
 * CoverThemeControllerTest.kt is part of Auxio.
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
import android.graphics.Bitmap
import android.util.TypedValue
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.list.adapter.UpdateInstructions
import org.oxycblt.auxio.playback.state.PlaybackStateManager
import org.oxycblt.auxio.playback.state.Progression
import org.oxycblt.auxio.playback.state.QueueChange
import org.oxycblt.auxio.ui.UISettings
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.covers.Cover
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CoverThemeControllerTest {
    private val dispatcher = StandardTestDispatcher()
    private val a = song(mockk<Cover>())
    private val b = song(mockk<Cover>())
    private val c = song(mockk<Cover>())
    private val bitmapA = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    private val bitmapB = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private var progression = Progression.from(true, true, 0)
    private val manager = mockk<PlaybackStateManager>(relaxed = true)
    private var enabled = true
    private val settings = mockk<UISettings> { every { coverColors } answers { enabled } }
    private val loads = mutableListOf<Song>()
    private val writes = mutableListOf<Bitmap?>()
    private var saved: Bitmap? = null
    private val store =
        object : CoverStore {
            override fun read() = saved

            override fun write(bitmap: Bitmap?) {
                writes.add(bitmap)
                saved = bitmap
            }
        }

    private fun song(art: Cover?) = mockk<Song> { every { cover } returns art }

    private fun controller(
        fetch: suspend (Song) -> Bitmap? = { if (it === a) bitmapA else bitmapB },
    ): CoverThemeController {
        every { manager.progression } answers { progression }
        val source =
            object : CoverBitmaps {
                override suspend fun load(song: Song): Bitmap? {
                    loads.add(song)
                    return fetch(song)
                }
            }
        return CoverThemeController(manager, settings, source, store, CoroutineScope(dispatcher))
    }

    private fun advance(ms: Long) {
        dispatcher.scheduler.advanceTimeBy(ms)
        dispatcher.scheduler.runCurrent()
    }

    private fun CoverThemeController.progress(playing: Boolean, positionMs: Long = 0) {
        progression = Progression.from(playing, playing, positionMs)
        onProgressionChanged(progression)
    }

    @Test
    fun pausingClearsCoverAfterOneSecondAndResumingRestoresIt() {
        every { manager.currentSong } returns a
        val controller = controller()
        controller.progress(true)
        advance(1000)
        controller.progress(false)
        advance(999)
        assertSame(bitmapA, controller.bitmap)
        advance(1)
        assertNull(controller.bitmap)
        controller.progress(true)
        advance(1000)
        assertSame(bitmapA, controller.bitmap)
        assertEquals(listOf(bitmapA, null, bitmapA), writes)
    }

    @Test
    fun briefPauseKeepsCoverWithoutReloading() {
        every { manager.currentSong } returns a
        val controller = controller()
        controller.progress(true)
        advance(1000)
        controller.progress(false)
        advance(999)
        controller.progress(true)
        advance(1000)
        assertSame(bitmapA, controller.bitmap)
        assertEquals(listOf(a), loads)
        assertEquals(1, controller.version.value)
        assertSame(bitmapA, writes.single())
    }

    @Test
    fun seekDoesNotRestartSettleDelay() {
        every { manager.currentSong } returns a
        val controller = controller()
        controller.progress(true)
        advance(500)
        controller.progress(true, positionMs = 30000)
        advance(500)
        assertSame(bitmapA, controller.bitmap)
    }

    @Test
    fun newPlaybackAndIndexMoveWhilePausedLoadNothing() {
        progression = Progression.from(false, false, 0)
        val controller = controller()
        every { manager.currentSong } returns a
        controller.onNewPlayback(null, listOf(a, b), 0, false)
        advance(1000)
        every { manager.currentSong } returns b
        controller.onIndexMoved(1)
        advance(1000)
        assertTrue(loads.isEmpty())
        assertNull(controller.bitmap)
    }

    @Test
    fun waitsOneSecond() {
        val controller = controller()
        controller.onSong(a)
        advance(999)
        assertEquals(0, controller.version.value)
        assertEquals(0, loads.size)
        advance(1)
        assertEquals(1, controller.version.value)
        assertSame(bitmapA, writes.single())
    }

    @Test
    fun fastSkippingRebuildsOnce() {
        val controller = controller()
        controller.onSong(a)
        advance(500)
        controller.onSong(b)
        advance(500)
        controller.onSong(c)
        advance(1000)
        assertEquals(1, controller.version.value)
        assertEquals(listOf(c), loads)
    }

    @Test
    fun sameCoverNoChange() {
        val controller = controller()
        controller.onSong(a)
        advance(1000)
        controller.onSong(song(a.cover))
        advance(2000)
        assertEquals(1, controller.version.value)
        assertEquals(listOf(a), loads)
    }

    @Test
    fun noCoverFallsBack() {
        val controller = controller()
        controller.onSong(a)
        advance(1000)
        assertTrue(controller.isActive)
        controller.onSong(song(null))
        advance(1000)
        assertFalse(controller.isActive)
        assertNull(controller.bitmap)
        assertEquals(listOf(bitmapA, null), writes)
        assertEquals(2, controller.version.value)
    }

    @Test
    fun failedLoadFallsBack() {
        val controller = controller { if (it === a) bitmapA else error("Failed to load") }
        controller.onSong(a)
        advance(1000)
        controller.onSong(b)
        advance(1000)
        assertFalse(controller.isActive)
        assertNull(controller.bitmap)
        assertEquals(listOf(bitmapA, null), writes)
        assertEquals(2, controller.version.value)
    }

    @Test
    fun settleNowSkipsDelay() {
        val controller = controller()
        controller.onSong(a)
        controller.settleNow()
        dispatcher.scheduler.runCurrent()
        assertEquals(1, controller.version.value)
        advance(1000)
        assertEquals(1, writes.size)
    }

    @Test
    fun disabledCoverColorsDoNothing() {
        enabled = false
        val controller = controller()
        controller.onSong(a)
        advance(2000)
        assertEquals(0, controller.version.value)
        assertEquals(0, loads.size)
        assertEquals(0, writes.size)
    }

    @Test
    fun readsStoreOnStart() {
        saved = bitmapA
        val controller = controller()
        assertSame(bitmapA, controller.bitmap)
        controller.onSong(null)
        advance(1000)
        assertFalse(controller.isActive)
        assertNull(controller.bitmap)
        assertNull(writes.single())
    }

    @Test
    fun switchingCoverColorsDuringPlaybackCancelsAndResyncs() {
        every { manager.currentSong } returns a
        val controller = controller()
        controller.onSong(a)
        advance(500)
        enabled = false
        controller.onCoverColorsChanged()
        advance(1000)
        assertEquals(0, loads.size)
        enabled = true
        controller.onCoverColorsChanged()
        controller.settleNow()
        dispatcher.scheduler.runCurrent()
        assertSame(bitmapA, writes.single())
    }

    @Test
    fun skippedLoadCannotReplaceCurrentCover() {
        val delayed = CompletableDeferred<Bitmap>()
        val controller = controller { if (it === a) delayed.await() else bitmapB }
        controller.onSong(a)
        advance(1000)
        controller.onSong(b)
        delayed.complete(bitmapA)
        advance(1000)
        assertSame(bitmapB, writes.single())
    }

    @Test
    fun playbackCallbacksFollowTheManagersCurrentSong() {
        val controller = controller()
        val queue = listOf(b, c, a)
        every { manager.currentSong } returns a
        controller.onNewPlayback(null, queue, 0, false)
        advance(1000)
        assertEquals(listOf(a), loads)
        every { manager.currentSong } returns b
        controller.onIndexMoved(1)
        advance(1000)
        assertEquals(listOf(a, b), loads)
        every { manager.currentSong } returns c
        controller.onQueueChanged(
            queue,
            2,
            QueueChange(QueueChange.Type.MAPPING, UpdateInstructions.Diff),
        )
        advance(1000)
        assertEquals(listOf(a, b), loads)
        controller.onQueueChanged(
            queue,
            2,
            QueueChange(QueueChange.Type.SONG, UpdateInstructions.Diff),
        )
        advance(1000)
        assertEquals(listOf(a, b, c), loads)
    }

    @Test
    fun applyingWithoutCoverColorsOrBitmapLeavesThemeAlone() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.theme.setTo(activity.resources.newTheme())
        val surface = com.google.android.material.R.attr.colorSurface
        assertFalse(activity.theme.resolveAttribute(surface, TypedValue(), true))

        val empty = controller()
        assertFalse(empty.isActive)
        activity.applyCoverTheme(empty, settings)
        assertFalse(activity.theme.resolveAttribute(surface, TypedValue(), true))

        saved = bitmapA
        val withCover = controller()
        enabled = false
        assertFalse(withCover.isActive)
        activity.applyCoverTheme(withCover, settings)
        assertFalse(activity.theme.resolveAttribute(surface, TypedValue(), true))
        activity.finish()
    }
}
