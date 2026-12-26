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

import android.annotation.SuppressLint
import android.graphics.Color
import com.google.android.material.color.utilities.Hct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@SuppressLint("RestrictedApi")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoverColorTest {
    private fun seed(color: Int, dark: Boolean) = coverSeed(IntArray(100) { color }, dark)

    @Test
    fun greyCoverUsesNeutralSeed() {
        assertEquals(0xFF808080.toInt(), seed(Color.GRAY, dark = true))
        assertEquals(0xFF808080.toInt(), seed(Color.GRAY, dark = false))
    }

    // HCT round trips can clip to the sRGB gamut.
    @Test
    fun redCoverStaysMoreVividInDarkMode() {
        val original = Hct.fromInt(Color.RED)
        val dark = Hct.fromInt(seed(Color.RED, dark = true))
        val light = Hct.fromInt(seed(Color.RED, dark = false))
        assertTrue(dark.chroma > 70.0)
        assertEquals(original.hue, dark.hue, 5.0)
        assertEquals(original.tone, dark.tone, 1.0)
        assertTrue(light.chroma in 55.0..66.0)
    }

    @Test
    fun yellowCoverShiftsToGoldOnlyInDarkMode() {
        val dark = Hct.fromInt(seed(Color.YELLOW, dark = true))
        val light = Hct.fromInt(seed(Color.YELLOW, dark = false))
        assertTrue(dark.hue in 80.0..96.0)
        assertTrue(dark.tone <= 61.0)
        assertEquals(Hct.fromInt(Color.YELLOW).hue, light.hue, 5.0)
    }

    @Test
    fun blueCoverStillLimitsChromaInDarkMode() {
        val blue = 0xFF1565FF.toInt()
        val dark = Hct.fromInt(seed(blue, dark = true))
        assertTrue(dark.chroma <= 49.0)
        assertEquals(Hct.fromInt(blue).hue, dark.hue, 5.0)
    }

    @Test
    fun lightCyanCoverLimitsToneInDarkMode() {
        val dark = Hct.fromInt(seed(0xFF00E5FF.toInt(), dark = true))
        assertTrue(dark.tone <= 61.0)
    }

    @Test
    fun mutedCoverKeepsOriginalSeed() {
        val muted = 0xFF7A6A5A.toInt()
        assertEquals(muted, seed(muted, dark = true))
        assertEquals(muted, seed(muted, dark = false))
    }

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
