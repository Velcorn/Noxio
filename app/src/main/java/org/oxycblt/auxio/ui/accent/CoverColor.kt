/*
 * Copyright (c) 2026 Auxio Project
 * CoverColor.kt is part of Auxio.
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
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.QuantizerCelebi
import com.google.android.material.color.utilities.Score
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

internal const val MAX_COVER_CHROMA = 48.0
private const val MAX_DARK_COVER_TONE = 60.0

@SuppressLint("RestrictedApi")
internal fun coverSeed(pixels: IntArray, dark: Boolean): Int {
    if (isColorless(pixels)) return 0xFF808080.toInt()

    val seed = Score.score(QuantizerCelebi.quantize(pixels, 128))[0]
    val color = Hct.fromInt(seed)
    val h = if (color.hue > 330.0) color.hue - 360.0 else color.hue
    val vivid = ramp(color.chroma, 30.0, 48.0)

    // Secondary containers get about half the seed chroma, so reds turn brown at 48.
    val boost =
        vivid * if (dark) band(h, -5.0, 12.0, 114.0, 124.0) else band(h, -5.0, 12.0, 35.0, 55.0)
    val maxChroma = MAX_COVER_CHROMA + boost * (if (dark) 40.0 else 16.0)
    val newChroma = min(color.chroma, maxChroma)

    // Dark yellow looks olive, so shift it toward gold.
    val gold = if (dark) vivid * band(h, 80.0, 95.0, 114.0, 124.0) else 0.0
    // A very light seed makes Material's dark primary almost white.
    val newTone = if (dark) min(color.tone, MAX_DARK_COVER_TONE) else color.tone
    if (gold == 0.0 && newChroma == color.chroma && newTone == color.tone) return seed

    val newHue = (h + (88.0 - h) * gold + 360.0) % 360.0
    return Hct.from(newHue, newChroma, newTone).toInt()
}

private fun ramp(x: Double, a: Double, b: Double) = ((x - a) / (b - a)).coerceIn(0.0, 1.0)

private fun band(h: Double, a: Double, b: Double, c: Double, d: Double) =
    min(ramp(h, a, b), 1.0 - ramp(h, c, d))

/**
 * Material drops hues representing 1% or less of the image and falls back to blue if none survive.
 * Use grey instead when no 30-degree hue window clears that threshold.
 */
internal fun isColorless(pixels: IntArray): Boolean {
    if (pixels.isEmpty()) return true
    val hues = IntArray(360)
    val lab = DoubleArray(3)
    for (pixel in pixels) {
        ColorUtils.colorToLAB(pixel, lab)
        if (hypot(lab[1], lab[2]) < 8.0) continue
        val hue = Math.toDegrees(atan2(lab[2], lab[1]))
        hues[(hue + 360).toInt() % 360]++
    }

    val threshold = pixels.size / 100
    var count = 0
    for (i in 0 until 30) count += hues[i]
    for (start in hues.indices) {
        if (count > threshold) return false
        count += hues[(start + 30) % hues.size] - hues[start]
    }
    return true
}
