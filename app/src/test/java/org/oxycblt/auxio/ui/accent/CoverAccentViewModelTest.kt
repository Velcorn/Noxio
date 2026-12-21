/*
 * Copyright (c) 2026 Auxio Project
 * CoverAccentViewModelTest.kt is part of Auxio.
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

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.playback.state.PlaybackStateManager
import org.oxycblt.auxio.ui.UISettings
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.covers.Cover
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CoverAccentViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val a = song(mockk<Cover>())
    private val b = song(mockk<Cover>())
    private val colorsA = CoverColors(1, 2, 3, 4, 5, 6, 7)
    private val colorsB = colorsA.copy(primary = 8)
    private val manager = mockk<PlaybackStateManager>(relaxed = true)
    private var calls = 0

    private fun song(art: Cover?) = mockk<Song> { every { cover } returns art }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun model(
        index: Int = Accent.COVER_INDEX,
        load: suspend (Song) -> CoverColors? = { if (it === a) colorsA else colorsB },
    ): CoverAccentViewModel {
        val settings = mockk<UISettings> { every { accent } returns Accent.from(index) }
        val source =
            object : CoverSchemeSource {
                override suspend fun colorsFor(song: Song): CoverColors? {
                    calls++
                    return load(song)
                }
            }
        return CoverAccentViewModel(manager, settings, source)
    }

    private fun CoverAccentViewModel.play(song: Song?) {
        onSong(song)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun notCoverAccentNeverLoads() {
        val model = model(16)
        model.play(a)
        assertNull(model.colors.value)
        assertEquals(0, calls)
    }

    @Test
    fun loadsColorsForSong() {
        val model = model()
        model.play(a)
        assertEquals(colorsA, model.colors.value)
    }

    @Test
    fun nullSongClears() {
        val model = model()
        model.play(a)
        model.play(null)
        assertNull(model.colors.value)
    }

    @Test
    fun missingCoverClears() {
        val model = model { if (it === a) colorsA else null }
        model.play(a)
        model.play(b)
        assertNull(model.colors.value)
        model.play(a)
        model.play(song(null))
        assertNull(model.colors.value)
        assertEquals(2, calls)
    }

    @Test
    fun sameCoverNoReload() {
        val model = model()
        model.play(a)
        model.play(song(a.cover))
        assertEquals(1, calls)
    }

    @Test
    fun latestSongWins() {
        val delayed = CompletableDeferred<CoverColors>()
        val model = model { if (it === a) delayed.await() else colorsB }
        model.play(a)
        model.play(b)
        delayed.complete(colorsA)
        dispatcher.scheduler.runCurrent()
        assertEquals(2, calls)
        assertEquals(colorsB, model.colors.value)
    }

    @Test
    fun onlyNightModeChangeInvalidatesAlbumColors() {
        every { manager.currentSong } returns a
        val model = model { if (calls == 1) colorsA else colorsB }
        model.onThemeChanged(false)
        dispatcher.scheduler.runCurrent()
        model.onThemeChanged(false)
        dispatcher.scheduler.runCurrent()
        assertEquals(1, calls)
        model.onThemeChanged(true)
        dispatcher.scheduler.runCurrent()
        assertEquals(2, calls)
        assertEquals(colorsB, model.colors.value)
    }

    @Test
    fun cachedAlbumSkipsSource() {
        val model = model()
        model.play(a)
        model.play(b)
        model.play(a)
        assertEquals(2, calls)
        assertEquals(colorsA, model.colors.value)
    }
}
