/*
 * Copyright (c) 2026 Auxio Project
 * CoverColorTest.kt is part of Auxio.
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

import android.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoverColorTest {
    @Test
    fun greyscaleIsColorless() {
        assertTrue(isColorless(intArrayOf(Color.BLACK, Color.WHITE, Color.GRAY)))
    }

    @Test
    fun emptyIsColorless() {
        assertTrue(isColorless(intArrayOf()))
    }

    @Test
    fun twoPercentRedOnBlackIsEnough() {
        assertFalse(isColorless(IntArray(100) { if (it < 2) Color.RED else Color.BLACK }))
    }

    @Test
    fun exactlyOnePercentRedOnWhiteIsColorless() {
        assertTrue(isColorless(IntArray(100) { if (it == 0) Color.RED else Color.WHITE }))
    }

    @Test
    fun hueWindowWrapsAcrossZero() {
        val pixels = IntArray(1000) { Color.BLACK }
        pixels.fill(0xFFFF0082.toInt(), 0, 6) // Lab hue 2 degrees
        pixels.fill(0xFFFF008C.toInt(), 6, 12) // Lab hue 358 degrees
        assertFalse(isColorless(pixels))
    }

    @Test
    fun tinyChromaIsIgnored() {
        assertTrue(isColorless(IntArray(100) { 0xFF808082.toInt() }))
    }
}
