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

internal const val MAX_COVER_CHROMA = 48.0

@SuppressLint("RestrictedApi")
internal fun coverSeed(pixels: IntArray): Int {
    if (isColorless(pixels)) return 0xFF808080.toInt()

    val seed = Score.score(QuantizerCelebi.quantize(pixels, 128))[0]
    val color = Hct.fromInt(seed)
    return if (color.chroma > MAX_COVER_CHROMA) {
        Hct.from(color.hue, MAX_COVER_CHROMA, color.tone).toInt()
    } else {
        seed
    }
}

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
