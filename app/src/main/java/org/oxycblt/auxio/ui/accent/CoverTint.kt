/*
 * Copyright (c) 2026 Auxio Project
 * CoverTint.kt is part of Auxio.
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

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import androidx.core.graphics.ColorUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import org.oxycblt.auxio.playback.ui.StyledSeekBar

class CoverTint(
    private val playPause: MaterialButton,
    private val seekBar: StyledSeekBar? = null,
    toggles: List<MaterialButton> = emptyList(),
    private val progress: LinearProgressIndicator? = null,
    skips: List<MaterialButton> = emptyList(),
) {
    private val background = playPause.backgroundTintList
    private val icon = playPause.iconTint
    private val toggleIcons = toggles.associateWith { it.iconTint }
    private val skipTints = skips.associateWith { it.backgroundTintList to it.iconTint }
    private val indicators = progress?.indicatorColor
    private val track = progress?.trackColor
    private val checked = intArrayOf(android.R.attr.state_checked, android.R.attr.state_enabled)
    private val activated = intArrayOf(android.R.attr.state_activated)
    private val active = seekBar?.themeActive?.defaultColor ?: indicators?.first() ?: 0
    private val inactive = seekBar?.themeInactive?.defaultColor ?: track ?: 0
    private var currentActive = active
    private var currentInactive = inactive
    private var target: CoverColors? = null
    private var animator: ValueAnimator? = null

    fun apply(colors: CoverColors?) {
        if (colors == target) return
        target = colors
        animator?.cancel()

        val fromBackground = playPause.backgroundTintList.resolve()
        val toBackground = colors?.primaryContainer ?: background.resolve()
        val fromIcon = playPause.iconTint.resolve()
        val toIcon = colors?.onPrimaryContainer ?: icon.resolve()
        val skipFades = skipTints.map { (button, original) ->
            val (background, icon) = original
            SkipFade(
                button,
                button.backgroundTintList.resolve(button),
                colors?.secondaryContainer ?: background.resolve(button),
                button.iconTint.resolve(button),
                colors?.onSecondaryContainer ?: icon.resolve(button),
            )
        }
        val fromActive = currentActive
        val fromInactive = currentInactive
        animator =
            ValueAnimator.ofArgb(fromBackground, toBackground).also { fade ->
                fade.duration = 300L
                fade.addUpdateListener {
                    val fraction = it.animatedFraction
                    if (colors == null && fraction >= 1f) {
                        restore()
                        return@addUpdateListener
                    }
                    fun blend(start: Int, end: Int) = ColorUtils.blendARGB(start, end, fraction)
                    playPause.backgroundTintList = ColorStateList.valueOf(it.animatedValue as Int)
                    playPause.iconTint = ColorStateList.valueOf(blend(fromIcon, toIcon))
                    for (skip in skipFades) {
                        skip.button.backgroundTintList =
                            ColorStateList.valueOf(blend(skip.fromBackground, skip.toBackground))
                        skip.button.iconTint =
                            ColorStateList.valueOf(blend(skip.fromIcon, skip.toIcon))
                    }
                    currentActive = blend(fromActive, colors?.primary ?: active)
                    currentInactive = blend(fromInactive, colors?.secondaryContainer ?: inactive)
                    seekBar?.setTint(
                        ColorStateList.valueOf(currentActive),
                        ColorStateList.valueOf(currentInactive),
                    )
                    for ((button, original) in toggleIcons) {
                        button.iconTint =
                            ColorStateList(
                                arrayOf(checked, activated, intArrayOf()),
                                intArrayOf(
                                    currentActive,
                                    currentActive,
                                    original?.defaultColor ?: 0,
                                ),
                            )
                    }
                    progress?.setIndicatorColor(currentActive)
                    progress?.trackColor = currentInactive
                }
                fade.start()
            }
    }

    private class SkipFade(
        val button: MaterialButton,
        val fromBackground: Int,
        val toBackground: Int,
        val fromIcon: Int,
        val toIcon: Int,
    )

    private fun ColorStateList?.resolve(button: MaterialButton = playPause) =
        this?.let { it.getColorForState(button.drawableState, it.defaultColor) } ?: 0

    private fun restore() {
        currentActive = active
        currentInactive = inactive
        playPause.backgroundTintList = background
        playPause.iconTint = icon
        for ((button, original) in skipTints) {
            button.backgroundTintList = original.first
            button.iconTint = original.second
        }
        seekBar?.setTint(null, null)
        for ((button, original) in toggleIcons) button.iconTint = original
        if (progress != null && indicators != null && track != null) {
            progress.setIndicatorColor(*indicators)
            progress.trackColor = track
        }
    }
}
