/*
 * Copyright (c) 2026 Auxio Project
 * AccentTest.kt is part of Auxio.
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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.R
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AccentTest {
    @Test
    @Config(sdk = [31])
    fun coverIsLastAndUsesDynamicTheme() {
        assertEquals(18, Accent.MAX)
        assertEquals(16, Accent.DEFAULT)
        val cover = Accent.from(17)
        assertTrue(cover.isCover)
        assertEquals(R.style.Theme_Auxio_App, cover.theme)
        assertEquals(R.style.Theme_Auxio_Black, cover.blackTheme)
        assertEquals(R.string.clr_cover, cover.name)
        assertFalse(Accent.from(16).isCover)
    }

    @Test
    @Config(sdk = [30])
    fun coverAndDynamicHiddenBeforeS() {
        assertEquals(16, Accent.MAX)
        assertEquals(5, Accent.from(17).index)
        assertEquals(5, Accent.from(16).index)
    }
}
