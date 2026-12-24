/*
 * Copyright (c) 2026 Auxio Project
 * CoverStoreTest.kt is part of Auxio.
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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.image.BitmapProvider
import org.oxycblt.musikr.Song
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoverStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val bitmap = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888)
    private val provider = mockk<BitmapProvider>(relaxUnitFun = true)
    private val source = BitmapProviderCoverBitmaps(provider)
    private val song = mockk<Song>()

    private fun awaitWrite(complete: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!complete()) {
            check(System.nanoTime() < deadline) { "Cover write timed out" }
            Thread.sleep(10)
        }
    }

    @Test
    fun persistsPixelsAcrossStoresAndDeletesOnNull() {
        val store = FileCoverStore(context)
        val file = File(context.filesDir, "cover_theme.png")
        assertNull(store.read())
        bitmap.setPixel(2, 1, Color.RED)
        store.write(bitmap)
        val reader = FileCoverStore(context)
        awaitWrite { reader.read() != null }
        val restored = checkNotNull(reader.read())
        assertEquals(bitmap.width, restored.width)
        assertEquals(bitmap.height, restored.height)
        assertEquals(Color.RED, restored.getPixel(2, 1))
        store.write(null)
        awaitWrite { !file.exists() }
        assertNull(reader.read())
    }

    @Test
    fun returnsTargetBitmapOrNull() = runBlocking {
        every { provider.load(song, any()) } answers
            {
                secondArg<BitmapProvider.Target>().onCompleted(bitmap)
            }
        assertSame(bitmap, source.load(song))
        every { provider.load(song, any()) } answers
            {
                secondArg<BitmapProvider.Target>().onCompleted(null)
            }
        assertNull(source.load(song))
    }

    @Test
    fun cancellingPendingLoadReleasesProvider() = runBlocking {
        val job = launch(start = CoroutineStart.UNDISPATCHED) { source.load(song) }
        verify { provider.load(song, any()) }
        job.cancelAndJoin()
        verify(exactly = 1) { provider.release() }
    }
}
